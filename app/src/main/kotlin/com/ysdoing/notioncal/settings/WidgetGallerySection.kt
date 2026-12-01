package com.ysdoing.notioncal.settings

import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ysdoing.notioncal.R
import com.ysdoing.notioncal.widget.WidgetGallery

/**
 * AX-09 앱 안 위젯 갤러리(전체 > 위젯, 온보딩 ③). 미리보기를 옆으로 넘기며 고르고 '홈 화면에 놓기'로 런처에 놓는다.
 * 런처가 바로 놓기를 지원하지 않으면 버튼 대신 홈 화면을 길게 누르라고 안내한다.
 */
@Composable
internal fun WidgetGalleryRow(
    entries: List<WidgetGallery.Entry> = WidgetGallery.entries,
    canPin: Boolean = WidgetGallery.canPin(LocalContext.current),
    /** 좌우 여백. 설정 카드 안에서는 카드 안 줄과 맞추려고 16dp를 준다(온보딩은 0). */
    inset: Dp = 0.dp,
    onPin: (WidgetGallery.Entry) -> Unit,
) {
    Column(Modifier.padding(top = 4.dp, bottom = if (inset > 0.dp) 8.dp else 0.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (!canPin) {
            Text(
                stringResource(R.string.widget_gallery_no_pin),
                Modifier.padding(horizontal = inset),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        LazyRow(
            Modifier.fillMaxWidth().testTag("widgetGallery"),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(start = inset, end = 16.dp),
        ) {
            items(entries, key = { it.key }) { entry -> GalleryCard(entry, canPin) { onPin(entry) } }
        }
    }
}

@Composable
private fun GalleryCard(entry: WidgetGallery.Entry, canPin: Boolean, onPin: () -> Unit) {
    val label = stringResource(entry.label)
    OutlinedCard(Modifier.width(220.dp).testTag("gallery_${entry.key}")) {
        Box(Modifier.fillMaxWidth().height(132.dp).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(8.dp)) {
            // 미리보기는 꾸밈 그림이라 이름·설명이 대신 읽힌다.
            Image(painterResource(entry.preview), contentDescription = null, modifier = Modifier.fillMaxWidth().height(116.dp), contentScale = ContentScale.Fit)
        }
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(label, style = MaterialTheme.typography.titleSmall)
            Text(
                stringResource(entry.description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                minLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
            if (canPin) {
                val pinDescription = stringResource(R.string.widget_gallery_pin_description, label)
                FilledTonalButton(onClick = onPin, modifier = Modifier.fillMaxWidth().semantics { contentDescription = pinDescription }.testTag("pin_${entry.key}")) {
                    Text(stringResource(R.string.widget_gallery_pin))
                }
            }
        }
    }
}
