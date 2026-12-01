package com.ysdoing.notioncal.widget

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** AX-09 앱 안 위젯 갤러리: 모든 위젯이 한 번씩, 이름은 '노션 ○○'로 통일. */
@RunWith(RobolectricTestRunner::class)
class WidgetGalleryTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun everyWidgetIsInTheGalleryOnce() {
        assertEquals(AllWidgets.RECEIVERS.toSet(), WidgetGallery.entries.map { it.receiver }.toSet())
        assertEquals(WidgetGallery.entries.size, WidgetGallery.entries.map { it.key }.toSet().size)
        assertEquals(AllWidgets.RECEIVERS.size, WidgetGallery.entries.size)
    }

    @Test
    fun everyLabelStartsWithNotion() {
        WidgetGallery.entries.forEach { entry ->
            val label = context.getString(entry.label)
            assertTrue(label, label.startsWith("노션"))
            assertTrue(context.getString(entry.description).isNotBlank())
        }
    }
}
