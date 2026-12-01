package com.ysdoing.notioncal.widget

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.ysdoing.notioncal.core.data.WidgetConfig
import com.ysdoing.notioncal.core.data.WidgetTheme
import com.ysdoing.notioncal.core.data.db.DataSourceEntity
import com.ysdoing.notioncal.core.designsystem.CheckboxRow
import com.ysdoing.notioncal.core.designsystem.SettingsInset
import com.ysdoing.notioncal.core.designsystem.isAppInDarkTheme
import com.ysdoing.notioncal.core.designsystem.settingsCard
import kotlin.math.roundToInt

// 위젯 설정 화면의 공통 조각. WidgetConfigActivity.kt가 500줄을 넘지 않게 나눴다.
// 모양(2026-12-01, 앱 설정 화면과 같은 토스·카카오 참고): 회색 바탕 위 둥근 흰 카드, 카드 안 굵은 제목과 회색 설명, 고르기는 알약 모양 구간 선택.

/**
 * '초기화': 모양 설정(테마·투명도·글자 크기·줄 수·줄 간격·날씨·완료 숨김·금액 숨김·표시할 DB)만 기본값으로 되돌린다.
 * 위젯이 가리키는 대상(보기·디데이)과 보고 있는 달·탭·보드 위치, 사용자가 만든 프리셋·배치·입력 양식은 모양이 아니라 고른 것이라 남긴다.
 */
internal fun WidgetConfig.resetLook(): WidgetConfig = WidgetConfig(
    appWidgetId = appWidgetId, monthOffset = monthOffset, timelineOffset = timelineOffset, selectedTab = selectedTab, ddayPageId = ddayPageId, viewId = viewId,
    viewPage = viewPage, presetsJson = presetsJson, // 보드 위치와 사용자가 만든 프리셋은 모양이 아니다
    layoutJson = layoutJson, lastTab = lastTab, // 배치(보기 목록)와 보고 있는 탭도 모양이 아니다
    formJson = formJson, actionsJson = actionsJson, // 입력 양식·액션 버튼도 사용자가 정한 동작이지 모양이 아니다
)

/**
 * 미리보기를 화면 폭에 맞춘 배율. 높이는 줄이지 않고 [maxHeight]에서 자른다(위젯 위쪽만 보임):
 * 세로로 긴 위젯(4×7)을 높이에 맞추면 글자가 읽히지 않을 만큼 작아지기 때문이다.
 */
internal fun previewScale(size: DpSize, availableWidth: Dp): Float = minOf(1f, availableWidth / size.width)

internal fun previewHeight(size: DpSize, scale: Float, maxHeight: Dp): Dp = minOf(size.height * scale, maxHeight)

/**
 * 설정 카드 하나: 굵은 제목(화면 읽기 머리글)과 그 아래 회색 설명, 그리고 내용. 내용은 좌우 [SettingsInset]만큼 들어간다.
 * 제목이 없으면 내용만 담는다(스위치 몇 줄 같은 묶음).
 */
@Composable
internal fun ConfigCard(title: String? = null, note: String? = null, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(MaterialTheme.shapes.extraLarge).background(settingsCard)
            .padding(horizontal = SettingsInset, vertical = if (title != null) 16.dp else 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (title != null) {
            Text(
                title,
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        if (note != null) ConfigNote(note)
        if (title != null || note != null) Box(Modifier.padding(top = 2.dp))
        content()
    }
}

/** 카드 묶음 위의 작은 이름표(통합 위젯의 '일정 탭'·'가계부 탭'처럼 여러 카드에 걸치는 범위). */
@Composable
internal fun ConfigGroupLabel(title: String) {
    Text(
        title,
        Modifier.padding(start = 4.dp, top = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** 카드 안 작은 머리(액션 양식의 '변경 1' 같은 하위 구역). 구역 제목은 먹색 굵은 글자(화면 틀에 강조색을 쓰지 않음, DESIGN.md). */
@Composable
internal fun ConfigSection(title: String) {
    Text(title, Modifier.padding(top = 4.dp), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
}

@Composable
internal fun ConfigNote(text: String) {
    Text(text, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
internal fun SourcePicker(sources: List<DataSourceEntity>, selected: Set<String>, onChange: (Set<String>) -> Unit) {
    CheckboxRow(stringResource(R.string.widget_config_sources_all), selected.isEmpty()) { if (it) onChange(emptySet()) }
    sources.forEach { source ->
        CheckboxRow(source.name, source.dataSourceId in selected) { on -> onChange(if (on) selected + source.dataSourceId else selected - source.dataSourceId) }
    }
}

/**
 * 고르기 한 줄. [segmented]면 회색 길 위에 고른 칸만 흰 알약으로 뜨는 구간 선택(토스식, 짧은 선택지 2~7개),
 * 아니면 칩이 화면 폭을 넘을 때 다음 줄로 넘어간다(속성·옵션 이름처럼 길이를 모르는 선택지).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun <T> ChoiceChips(options: List<Pair<T, Int?>>, selected: T, segmented: Boolean = false, onSelect: (T) -> Unit) {
    val items = options.map { (value, label) -> value to (label?.let { stringResource(it) } ?: value.toString()) }
    if (segmented) {
        SegmentedChoice(items, selected, role = Role.RadioButton, onSelect = onSelect)
        return
    }
    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items.forEach { (value, label) ->
            FilterChip(selected = value == selected, onClick = { onSelect(value) }, label = { Text(label) }, modifier = Modifier.padding(bottom = 4.dp))
        }
    }
}

/** 알약 모양 구간 선택. 설정 탭 줄(내용·모양·동작)도 이 모양을 쓴다([role] = 탭). 칸은 48dp 높이라 누르기 쉽다. */
@Composable
internal fun <T> SegmentedChoice(items: List<Pair<T, String>>, selected: T, role: Role, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val dark = isAppInDarkTheme
    val track = if (dark) MaterialTheme.colorScheme.surfaceContainerHighest else MaterialTheme.colorScheme.surfaceContainerHigh
    // 다크에서는 면 색끼리 차이가 작아 고른 칸이 묻힌다: 길 위에 글자색을 옅게 얹어 한 단계 밝게 띄운다.
    val pill = if (dark) MaterialTheme.colorScheme.onSurface.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface
    val shape = RoundedCornerShape(12.dp)
    Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 48.dp).clip(shape).background(track).padding(4.dp).selectableGroup()) {
        items.forEach { (value, label) ->
            val on = value == selected
            Box(
                Modifier.weight(1f).heightIn(min = 40.dp).fillMaxHeight()
                    .then(if (on) Modifier.shadow(if (dark) 0.dp else 1.dp, RoundedCornerShape(9.dp)) else Modifier)
                    .clip(RoundedCornerShape(9.dp)).background(if (on) pill else Color.Transparent)
                    .selectable(selected = on, role = role, onClick = { onSelect(value) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label,
                    Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                    color = if (on) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * 이름은 왼쪽, 지금 값은 오른쪽 굵은 글자, 아래에 슬라이더. 10 단위로 멈추되 눈금 점은 그리지 않는다(점이 길을 어지럽힌다).
 * [name]은 슬라이더 이름이다(이름 없는 슬라이더는 낭독이 '슬라이더'뿐이다, 부록 A-8).
 */
@Composable
private fun SliderRow(name: String, value: Int, range: IntRange, onChange: (Int) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            Text("$value%", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
        }
        Slider(
            modifier = Modifier.semantics { contentDescription = name },
            value = value.toFloat(),
            onValueChange = { onChange((it / 10).roundToInt() * 10) },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = (range.last - range.first) / 10 - 1,
            colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
        )
    }
}

/** 모든 위젯이 쓰는 모양 설정: 테마 카드, 배경 불투명도·글자 크기 카드. */
@Composable
internal fun AppearanceSettings(config: WidgetConfig, onChange: (WidgetConfig) -> Unit) {
    ConfigCard(stringResource(R.string.widget_config_theme)) {
        ChoiceChips(
            listOf(
                WidgetTheme.SYSTEM to R.string.widget_config_theme_system,
                WidgetTheme.LIGHT to R.string.widget_config_theme_light,
                WidgetTheme.DARK to R.string.widget_config_theme_dark,
                WidgetTheme.MATERIAL_YOU to R.string.widget_config_theme_material_you,
            ),
            config.theme,
            segmented = true,
        ) { onChange(config.copy(theme = it)) }
    }
    ConfigCard(modifier = Modifier) {
        Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SliderRow(stringResource(R.string.widget_config_opacity_name), config.opacity, 0..100) { onChange(config.copy(opacity = it)) }
            SliderRow(stringResource(R.string.widget_config_font_name), config.fontScale, WidgetConfig.FONT_SCALE_RANGE) { onChange(config.copy(fontScale = it)) }
        }
    }
}
