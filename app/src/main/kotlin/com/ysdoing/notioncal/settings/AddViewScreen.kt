package com.ysdoing.notioncal.settings

import androidx.compose.foundation.layout.Arrangement
import com.ysdoing.notioncal.core.sync.SharedDatabase
import com.ysdoing.notioncal.core.data.db.ViewSnapshotEntity
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.ysdoing.notioncal.R
import com.ysdoing.notioncal.core.sync.ViewListResult
import com.ysdoing.notioncal.core.sync.ViewOption

/**
 * VW-04 설정 › 노션 보기 추가: 공유된 DB 목록에서 고르기(또는 링크) → 보기 목록 → 등록.
 * 등록한 보기는 아래에서 지운다(노션에는 영향 없음).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddViewRoute(onBack: () -> Unit, viewModel: AddViewViewModel = hiltViewModel()) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    // 처음 값이 오기 전에는 null이다. 빈 목록으로 시작하면 '아직 등록한 보기가 없습니다'가 잠깐 깜빡여 데이터가 사라진 것처럼 보인다.
    val registered by viewModel.registered.collectAsStateWithLifecycle(initialValue = null)
    LaunchedEffect(Unit) { if (ui.shared.databases == null) viewModel.loadShared() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_view_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.settings_back))
                    }
                },
            )
        },
    ) { padding ->
        AddViewContent(
            ui = ui,
            registered = registered,
            actions = AddViewActions(
                onPick = { database -> viewModel.load(database.databaseId) },
                onRetryShared = viewModel::loadShared,
                onLoadLink = viewModel::load,
                onClear = viewModel::clear,
                onRegister = viewModel::register,
                onRemove = viewModel::remove,
            ),
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
        )
    }
}

internal class AddViewActions(
    val onPick: (SharedDatabase) -> Unit = {},
    val onRetryShared: () -> Unit = {},
    val onLoadLink: (String) -> Unit = {},
    val onClear: () -> Unit = {},
    val onRegister: (dataSourceId: String, ViewOption) -> Unit = { _, _ -> },
    val onRemove: (ViewSnapshotEntity) -> Unit = {},
)

/** 목록에서 고르기가 먼저, 링크는 '또는'. DB를 고르면 목록을 접고 그 DB의 보기를 바로 보여 준다. */
@Composable
internal fun AddViewContent(ui: AddViewUi, registered: List<ViewSnapshotEntity>?, actions: AddViewActions, modifier: Modifier = Modifier) {
    var link by rememberSaveable { mutableStateOf("") }
    Column(
        modifier.fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(R.string.add_view_limits), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val result = ui.result
        if (result == null) {
            SharedDatabaseList(ui.shared, onPick = actions.onPick, onRetry = actions.onRetryShared, enabled = !ui.loading, lockRegistered = false)
            if (ui.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
            SubSection(stringResource(R.string.add_db_or_link))
            OutlinedTextField(
                value = link,
                onValueChange = { link = it },
                label = { Text(stringResource(R.string.add_view_link)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedButton(onClick = { actions.onLoadLink(link) }, enabled = link.isNotBlank() && !ui.loading) {
                Text(stringResource(R.string.add_view_load))
            }
        } else {
            when (result) {
                ViewListResult.InvalidLink -> Text(stringResource(R.string.add_view_invalid_link), color = MaterialTheme.colorScheme.error)
                is ViewListResult.Failed -> Text(result.error.text(), color = MaterialTheme.colorScheme.error)
                is ViewListResult.Ok -> ViewList(result, ui.busyId) { actions.onRegister(result.dataSourceId, it) }
            }
            TextButton(onClick = actions.onClear, modifier = Modifier.testTag("addViewOther")) { Text(stringResource(R.string.add_view_other)) }
        }
        HorizontalDivider()
        SubSection(stringResource(R.string.add_view_my_views))
        if (registered?.isEmpty() == true) Text(stringResource(R.string.add_view_none_registered), color = MaterialTheme.colorScheme.onSurfaceVariant)
        registered.orEmpty().forEach { view ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(view.name.ifBlank { stringResource(R.string.add_view_untitled) }, Modifier.weight(1f))
                TextButton(onClick = { actions.onRemove(view) }) { Text(stringResource(R.string.add_view_remove)) }
            }
        }
    }
}

@Composable
internal fun ViewList(result: ViewListResult.Ok, busyId: String?, onRegister: (ViewOption) -> Unit) {
    Text(stringResource(R.string.add_view_database, result.databaseName), style = MaterialTheme.typography.titleSmall)
    if (result.views.isEmpty()) Text(stringResource(R.string.add_view_none), color = MaterialTheme.colorScheme.onSurfaceVariant)
    result.views.forEach { view ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(view.name.ifBlank { stringResource(R.string.add_view_untitled) })
                val note = if (view.supported) view.type.orEmpty() else stringResource(R.string.add_view_unsupported)
                Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when {
                view.registered -> Text(stringResource(R.string.add_view_registered), color = MaterialTheme.colorScheme.primary)
                view.supported -> OutlinedButton(onClick = { onRegister(view) }, enabled = busyId == null) { Text(stringResource(R.string.add_view_register)) }
            }
        }
    }
}
