package com.ysdoing.notioncal.feature.quicksheet

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.ysdoing.notioncal.core.data.view.NotionPeople
import com.ysdoing.notioncal.core.data.view.NotionPerson
import com.ysdoing.notioncal.core.data.view.NotionPlace
import com.ysdoing.notioncal.core.data.view.ViewColumn
import kotlinx.serialization.json.JsonElement

// PR 3단계(Phase 13) 사람·장소 편집기. 노션 쓰기는 저장할 때 시트를 연 쪽이 보기 쓰기 큐(view_writes)로 보낸다.

/**
 * 사람: 지금 들어 있는 사람은 이름 칩으로 보이고, '나' 칩 하나로 넣고 뺀다. '나'는 설정 › 노션 연결에서 고른 사람이다([me]).
 * 고르기 전이면 칩 대신 어디서 고르는지 알린다. 다른 사람을 넣는 일은 노션에서 한다(PRD §5.8).
 */
@Composable
internal fun PeopleProp(column: ViewColumn, value: JsonElement?, me: NotionPerson?, onChange: (JsonElement?) -> Unit) {
    val people = NotionPeople.of(value)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PropLabelText(column.name)
        val others = people.filter { it.id != me?.id }
        if (others.isNotEmpty() || me != null) {
            ChipFlow {
                others.forEach { person ->
                    // 다른 사람은 보기만 한다(누르면 아무 일 없음 — 칩 모양을 맞추려고 AssistChip을 쓴다).
                    AssistChip(onClick = {}, enabled = false, label = { Text(person.name.ifBlank { stringResource(R.string.vre_person_unnamed) }) })
                }
                if (me != null) {
                    val included = people.any { it.id == me.id }
                    FilterChip(
                        selected = included,
                        onClick = { onChange(NotionPeople.toggle(value, me)) },
                        label = { Text(stringResource(R.string.vre_people_me, me.name)) },
                        leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                        modifier = Modifier.testTag("peopleMe_${column.id}"),
                    )
                }
            }
        } else {
            Text(stringResource(R.string.vre_empty_value), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (me == null) {
            Text(stringResource(R.string.vre_people_pick_me), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * 장소: 지금 값(이름·주소·위도경도)과 '현재 위치 넣기'. 노션은 주소 검색을 하지 않아 위도·경도만 넣는다(이름 없이, 노션 화면에는 좌표로 보인다).
 * 값이 있으면 지도 앱으로 열고 지울 수 있다. 위치 권한은 누를 때만 묻는다(정확한 위치·대략 위치 중 고른 대로).
 */
@Composable
internal fun PlaceProp(column: ViewColumn, value: JsonElement?, onChange: (JsonElement?) -> Unit) {
    val context = LocalContext.current
    val place = NotionPlace.of(value)
    var locating by rememberSaveable(column.id) { mutableStateOf(false) }
    var problem by rememberSaveable(column.id) { mutableIntStateOf(0) }
    val locate = {
        locating = true
        problem = 0
        readCurrentLocation(
            context,
            onFailure = {
                locating = false
                problem = R.string.vre_place_failed
            },
        ) { lat, lon ->
            locating = false
            onChange(NotionPlace(lat, lon).toJson())
        }
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) locate() else problem = R.string.vre_place_denied
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        PropLabelText(column.name)
        Text(
            place?.label() ?: stringResource(R.string.vre_empty_value),
            style = MaterialTheme.typography.bodyLarge,
            color = if (place == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        )
        ChipFlow {
            OutlinedButton(
                onClick = { if (hasLocation(context)) locate() else launcher.launch(LOCATION_PERMISSIONS) },
                enabled = !locating,
                modifier = Modifier.testTag("placeHere_${column.id}"),
            ) {
                Icon(Icons.Outlined.LocationOn, contentDescription = null)
                Text(stringResource(if (locating) R.string.vre_place_locating else R.string.vre_place_here), Modifier.padding(start = 4.dp))
            }
            if (place != null) {
                TextButton(onClick = { if (!openMap(context, place)) problem = R.string.vre_place_no_map }) { Text(stringResource(R.string.vre_place_map)) }
                TextButton(onClick = { onChange(null) }) { Text(stringResource(R.string.vre_place_clear)) }
            }
        }
        if (problem != 0) Text(stringResource(problem), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun PropLabelText(name: String) {
    Text(name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private val LOCATION_PERMISSIONS = arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

private fun hasLocation(context: Context): Boolean = LOCATION_PERMISSIONS.any { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

/**
 * 지금 위치 한 번. 정확한 위치를 허용했으면 GPS·통합 제공자를 먼저 쓴다. 콜백은 메인 스레드로 온다(시스템이 위치를 구하고 부른다).
 * 장소 값이라 날씨처럼 좌표를 줄이지 않는다.
 */
private fun readCurrentLocation(context: Context, onFailure: () -> Unit, onResult: (Double, Double) -> Unit) {
    val manager = context.getSystemService(LocationManager::class.java)
    if (!hasLocation(context) || manager == null) return onFailure()
    val providers = listOf(LocationManager.FUSED_PROVIDER, LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
    val provider = providers.firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) } ?: return onFailure()
    try {
        manager.getCurrentLocation(provider, null, ContextCompat.getMainExecutor(context)) { location ->
            if (location != null) onResult(location.latitude, location.longitude) else onFailure()
        }
    } catch (_: SecurityException) {
        onFailure()
    }
}

/** 지도 앱으로 연다(`geo:` 링크). 받을 앱이 없으면 false. */
private fun openMap(context: Context, place: NotionPlace): Boolean {
    val label = Uri.encode(place.label())
    val uri = "geo:${place.lat},${place.lon}?q=${place.lat},${place.lon}($label)".toUri()
    return try {
        context.startActivity(Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }
}
