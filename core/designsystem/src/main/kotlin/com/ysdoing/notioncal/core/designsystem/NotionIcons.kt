package com.ysdoing.notioncal.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

/**
 * material-icons-core에 없는 선(Outlined) 아이콘(UX-06). Material Symbols Outlined 24dp와 같은 모양을 벡터로 둔다
 * (extended 라이브러리는 크다). 의미를 맞춘다: 가계부 = 지갑, 화면 = 팔레트, 위젯 = 위젯, 연결 = 링크.
 */
object NotionIcons {
    val Wallet: ImageVector by lazy {
        icon(
            "Wallet",
            "M21,7.28V5c0,-1.1 -0.9,-2 -2,-2H5c-1.11,0 -2,0.9 -2,2v14c0,1.1 0.89,2 2,2h14c1.1,0 2,-0.9 2,-2v-2.28" +
                "c0.59,-0.35 1,-0.98 1,-1.72V9c0,-0.74 -0.41,-1.37 -1,-1.72zM20,9v6h-7V9h7zM5,19V5h14v2h-6c-1.1,0 -2,0.9 -2,2v6" +
                "c0,1.1 0.9,2 2,2h6v2H5z",
            circle(16f, 12f, 1.5f),
        )
    }

    val Palette: ImageVector by lazy {
        icon(
            "Palette",
            "M12,22C6.49,22 2,17.51 2,12S6.49,2 12,2s10,4.04 10,9c0,3.31 -2.69,6 -6,6h-1.77c-0.28,0 -0.5,0.22 -0.5,0.5" +
                "c0,0.12 0.05,0.23 0.13,0.33c0.41,0.47 0.64,1.06 0.64,1.67C14.5,20.88 13.38,22 12,22zM12,4c-4.41,0 -8,3.59 -8,8" +
                "s3.59,8 8,8c0.28,0 0.5,-0.22 0.5,-0.5c0,-0.16 -0.08,-0.28 -0.14,-0.35c-0.41,-0.46 -0.63,-1.05 -0.63,-1.65" +
                "c0,-1.38 1.12,-2.5 2.5,-2.5H16c2.21,0 4,-1.79 4,-4C20,7.14 16.41,4 12,4z",
            circle(6.5f, 11.5f, 1.5f),
            circle(9.5f, 7.5f, 1.5f),
            circle(14.5f, 7.5f, 1.5f),
            circle(17.5f, 11.5f, 1.5f),
        )
    }

    val Widgets: ImageVector by lazy {
        icon(
            "Widgets",
            "M16.66,4.52l2.83,2.83l-2.83,2.83l-2.83,-2.83L16.66,4.52M9,5v4H5V5H9M19,15v4h-4v-4H19M9,15v4H5v-4H9" +
                "M16.66,1.69L11,7.34L16.66,13l5.66,-5.66L16.66,1.69L16.66,1.69zM11,3H3v8h8V3L11,3zM21,13h-8v8h8V13L21,13z" +
                "M11,13H3v8h8V13L11,13z",
        )
    }

    val Link: ImageVector by lazy {
        icon(
            "Link",
            "M3.9,12c0,-1.71 1.39,-3.1 3.1,-3.1h4V7H7c-2.76,0 -5,2.24 -5,5s2.24,5 5,5h4v-1.9H7C5.29,15.1 3.9,13.71 3.9,12z" +
                "M8,13h8v-2H8V13zM17,7h-4v1.9h4c1.71,0 3.1,1.39 3.1,3.1s-1.39,3.1 -3.1,3.1h-4V17h4c2.76,0 5,-2.24 5,-5S19.76,7 17,7z",
        )
    }

    private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r},${cy}a$r,$r 0 1,0 ${2 * r},0a$r,$r 0 1,0 ${-2 * r},0z"

    private fun icon(name: String, vararg paths: String): ImageVector =
        ImageVector.Builder("Outlined.$name", 24.dp, 24.dp, 24f, 24f, autoMirror = false).apply {
            paths.forEach { addPath(addPathNodes(it), fill = SolidColor(Color.Black)) }
        }.build()
}
