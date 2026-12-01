package com.ysdoing.notioncal.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.ysdoing.notioncal.DEFAULT_TABS
import com.ysdoing.notioncal.HomeTab
import com.ysdoing.notioncal.R
import com.ysdoing.notioncal.canHide
import com.ysdoing.notioncal.icon
import com.ysdoing.notioncal.label
import com.ysdoing.notioncal.moveTab
import com.ysdoing.notioncal.required
import com.ysdoing.notioncal.toggleTab

/**
 * 하단 탭 고치기: 보이는 탭은 순서대로 위에(↑·↓로 옮김), 숨긴 탭은 아래에. 맨 위 탭이 시작 화면이다.
 * '전체'는 설정으로 가는 유일한 길이라 끌 수 없고, '전체' 말고 하나는 남아야 한다. 끌기 대신 버튼으로 옮겨 화면 읽기로도 쓸 수 있다.
 */
@Composable
internal fun HomeTabsEditor(tabs: List<HomeTab>, onChange: (List<HomeTab>) -> Unit, onReset: () -> Unit) {
    Section(stringResource(R.string.settings_home_tabs))
    Text(stringResource(R.string.settings_home_tabs_note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Column {
        tabs.forEachIndexed { index, tab ->
            TabRow(
                tab = tab,
                shown = true,
                start = index == 0,
                canUp = index > 0,
                canDown = index < tabs.lastIndex,
                canToggle = canHide(tabs, tab),
                onMove = { onChange(moveTab(tabs, tab, it)) },
                onToggle = { onChange(toggleTab(tabs, tab, it)) },
            )
        }
        HomeTab.entries.filter { it !in tabs }.forEach { tab ->
            TabRow(tab, shown = false, start = false, canUp = false, canDown = false, canToggle = true, onMove = {}, onToggle = { onChange(toggleTab(tabs, tab, it)) })
        }
    }
    if (tabs != DEFAULT_TABS) TextButton(onClick = onReset, modifier = Modifier.testTag("homeTabsReset")) { Text(stringResource(R.string.settings_home_tabs_reset)) }
}

@Composable
private fun TabRow(
    tab: HomeTab,
    shown: Boolean,
    start: Boolean,
    canUp: Boolean,
    canDown: Boolean,
    canToggle: Boolean,
    onMove: (Int) -> Unit,
    onToggle: (Boolean) -> Unit,
) {
    val name = stringResource(tab.label)
    val state = when {
        start -> stringResource(R.string.settings_home_tabs_start)
        tab.required -> stringResource(R.string.settings_home_tabs_required)
        else -> null
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).testTag("homeTab_${tab.name}"), verticalAlignment = Alignment.CenterVertically) {
        Icon(tab.icon, contentDescription = null, tint = if (shown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f).padding(start = 16.dp)) {
            Text(name, color = if (shown) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
            if (state != null) Text(state, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        }
        if (shown) {
            val up = stringResource(R.string.settings_home_tabs_up, name)
            val down = stringResource(R.string.settings_home_tabs_down, name)
            IconButton(onClick = { onMove(-1) }, enabled = canUp, modifier = Modifier.testTag("up_${tab.name}")) {
                Icon(Icons.Outlined.KeyboardArrowUp, contentDescription = up)
            }
            IconButton(onClick = { onMove(1) }, enabled = canDown, modifier = Modifier.testTag("down_${tab.name}")) {
                Icon(Icons.Outlined.KeyboardArrowDown, contentDescription = down)
            }
        }
        val toggleLabel = stringResource(R.string.settings_home_tabs_show, name)
        val onOff = stringResource(if (shown) R.string.settings_home_tabs_on else R.string.settings_home_tabs_off)
        Switch(
            checked = shown,
            onCheckedChange = onToggle,
            enabled = canToggle,
            modifier = Modifier.padding(start = 4.dp).testTag("show_${tab.name}").semantics {
                contentDescription = toggleLabel
                stateDescription = onOff
            },
        )
    }
}
