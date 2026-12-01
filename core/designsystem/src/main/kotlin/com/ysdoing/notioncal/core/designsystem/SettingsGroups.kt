package com.ysdoing.notioncal.core.designsystem

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

// 설정 화면(토스·카카오 설정 참고, 2026-12-01): 옅은 회색 바탕 위에 둥근 흰 카드 묶음.
// 카드 안 제목은 먹색 굵은 글자, 설명은 카드 아래 회색 작은 글자. 카드 안 줄은 좌우 16dp로 맞춘다.

/** 카드 안 줄의 좌우 여백. 카드 안에 직접 놓는 글자·버튼도 이 값으로 맞춘다. */
val SettingsInset = 16.dp

/** 설정 화면 바탕: 라이트는 면(높음) 회색, 다크는 밤. 카드가 바탕보다 한 단계 밝게 떠 보인다. */
val settingsBackground: Color
    @Composable @ReadOnlyComposable
    get() = if (isAppInDarkTheme) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceContainerHigh

/** 설정 카드 색: 라이트는 종이(흰색), 다크는 면(높음). */
val settingsCard: Color
    @Composable @ReadOnlyComposable
    get() = if (isAppInDarkTheme) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surface

/**
 * 설정 묶음 카드 하나: 위에 굵은 제목(화면 읽기에서 머리글), 안에 줄들, 카드 아래 [footer] 설명.
 * 모양은 extraLarge(16dp). 제목이 없으면 줄만 담는다.
 */
@Composable
fun SettingsGroup(
    modifier: Modifier = Modifier,
    title: String? = null,
    footer: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(modifier.fillMaxWidth()) {
        Column(
            Modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(settingsCard)
                .padding(top = if (title != null) 4.dp else 8.dp, bottom = 8.dp),
        ) {
            if (title != null) {
                Text(
                    title,
                    Modifier.padding(start = SettingsInset, end = SettingsInset, top = 12.dp, bottom = 4.dp).semantics { heading() },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            content()
        }
        if (footer != null) {
            Text(
                footer,
                Modifier.padding(start = SettingsInset, end = SettingsInset, top = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** 카드 안 켜고 끄는 줄: 줄 전체가 눌림 영역(56dp 이상)이고 글자가 스위치 이름으로 읽힌다(UX-02). */
@Composable
fun ListSwitchRow(
    title: String,
    checked: Boolean,
    modifier: Modifier = Modifier,
    supporting: String? = null,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(
        modifier.fillMaxWidth().toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp).padding(horizontal = SettingsInset, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

/** 카드 안 하나만 고르는 줄: 글자가 왼쪽, 라디오가 오른쪽(줄 전체가 눌림 영역). */
@Composable
fun ListRadioRow(title: String, selected: Boolean, modifier: Modifier = Modifier, onSelect: () -> Unit) {
    Row(
        modifier.fillMaxWidth().selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .heightIn(min = 52.dp).padding(horizontal = SettingsInset, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        RadioButton(selected = selected, onClick = null)
    }
}
