package com.ysdoing.notioncal.feature.month

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDropDown
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ToggleButton
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.platform.testTag
import com.ysdoing.notioncal.core.data.calendar.CalendarView
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate

/**
 * 상단바(AX-01·02): 제목▾(월 보기에서 연·월 선택), 필터, 검색, 오늘 아이콘. 서랍은 없앴고(설정은 '전체' 탭),
 * 보기 전환은 바로 아래 [CalendarViewSwitcher]에서 한 번에 누른다.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MonthTopBar(
    title: String,
    pickable: Boolean,
    filterActive: Boolean,
    today: LocalDate,
    onPickMonth: () -> Unit,
    onFilter: () -> Unit,
    onSearch: () -> Unit,
    onToday: () -> Unit,
) {
    TopAppBar(
        title = {
            // 제목은 먹색(색은 일정에만, 파랑은 '오늘'·보기 같은 동작에만).
            TextButton(
                onClick = { if (pickable) onPickMonth() },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurface),
            ) {
                Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold, maxLines = 1)
                if (pickable) Icon(Icons.Outlined.ArrowDropDown, contentDescription = null)
            }
        },
        actions = {
            // 필터가 켜져 있으면 점을 달아 일정이 숨겨진 이유를 알린다.
            val filter = stringResource(if (filterActive) R.string.filter_active else R.string.filter_title)
            IconButton(onClick = onFilter) {
                BadgedBox(badge = { if (filterActive) Badge(containerColor = MaterialTheme.colorScheme.primary) }) {
                    Icon(FilterIcon, contentDescription = filter)
                }
            }
            IconButton(onClick = onSearch) {
                Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.search_title))
            }
            TodayButton(today, onToday)
        },
    )
}

/**
 * AX-02 보기 전환(월·주·3일·목록)을 한 번에: 연결형 버튼 묶음(M3 Expressive). 고른 보기는 채운 모양, 나머지는 테두리 없는 면.
 * 고른 보기는 화면 읽기 프로그램에 켜짐 상태로 읽힌다(ToggleButton).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun CalendarViewSwitcher(view: CalendarView, onSelect: (CalendarView) -> Unit, modifier: Modifier = Modifier) {
    val views = CalendarView.entries
    Row(
        modifier.padding(horizontal = 16.dp).testTag("viewSwitcher"),
        horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
    ) {
        views.forEachIndexed { i, option ->
            ToggleButton(
                checked = option == view,
                onCheckedChange = { onSelect(option) },
                modifier = Modifier.weight(1f),
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    views.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
                contentPadding = PaddingValues(horizontal = 8.dp),
            ) {
                Text(stringResource(viewLabel(option)), maxLines = 1)
            }
        }
    }
}

/** 오늘 날짜 숫자가 든 네모 아이콘(구글 캘린더의 '오늘'). 글꼴이 커지면 네모도 같이 커진다. */
@Composable
private fun TodayButton(today: LocalDate, onClick: () -> Unit) {
    val description = stringResource(R.string.month_today)
    IconButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = description }) {
        Box(
            Modifier.sizeIn(minWidth = 24.dp, minHeight = 24.dp).border(2.dp, LocalContentColor.current, TodayShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(today.dayOfMonth.toString(), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
