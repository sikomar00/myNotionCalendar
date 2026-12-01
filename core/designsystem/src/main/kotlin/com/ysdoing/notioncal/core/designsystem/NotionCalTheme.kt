package com.ysdoing.notioncal.core.designsystem

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.ysdoing.notioncal.core.data.DesignTokens

/**
 * 앱과 퀵 시트가 함께 쓰는 테마(S25-10). 시스템 다크 모드를 따른다.
 * - 색: 기본은 노션 문서 색([DesignTokens]). 설정에서 '배경화면 색 쓰기'를 켜면 Material You 색. 일정 색(노션 색)은 테마와 무관하다.
 * - 글꼴: NotionCal Sans(Pretendard 한글 2,350자 부분집합, 가변 굵기). 숫자는 같은 폭(tnum)이라 날짜 열이 세로로 맞는다.
 * - 모양: 노션처럼 작은 둥근 모서리(칩 6dp, 카드 8dp, 대화상자·시트 16dp).
 * - 모션(AX-08): Material 3 Expressive 테마에 표준 모션(`MotionScheme.standard()`). 튀는 expressive 모션은 저장 완료·습관 체크·
 *   FAB 메뉴처럼 정한 곳에서만 따로 쓴다. 색은 Expressive로 늘리지 않는다(DESIGN.md 원칙 1·2).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NotionCalTheme(dynamicColor: Boolean = false, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && dark -> dynamicDarkColorScheme(context)
        dynamicColor -> dynamicLightColorScheme(context)
        else -> notionColorScheme(dark)
    }
    CompositionLocalProvider(LocalDarkTheme provides dark) {
        MaterialExpressiveTheme(
            colorScheme = scheme,
            motionScheme = MotionScheme.standard(),
            shapes = NotionShapes,
            typography = NotionTypography,
            content = content,
        )
    }
}

/** 테마가 정한 다크 여부. 테마 밖(미리보기·시험)에서는 null이라 시스템 값을 쓴다. */
private val LocalDarkTheme = staticCompositionLocalOf<Boolean?> { null }

/**
 * 지금 테마가 다크인지(AX-12). 배경 밝기로 짐작하지 않는다: Material You 배경색은 다크에서도 밝기가 들쭉날쭉하다.
 * 일정 색처럼 테마와 따로 정한 색의 밝은·어두운 판을 고를 때 쓴다.
 */
val isAppInDarkTheme: Boolean
    @Composable @ReadOnlyComposable
    get() = LocalDarkTheme.current ?: isSystemInDarkTheme()

/** 노션 문서 색 구성(Material You를 끈 기본 색). 위젯 설정 화면도 같은 값을 쓴다. */
fun notionColorScheme(dark: Boolean): ColorScheme = if (dark) NotionDark else NotionLight

private fun c(argb: Long) = Color(argb)

private val NotionLight: ColorScheme = with(DesignTokens.Light) {
    lightColorScheme(
        primary = c(ACCENT), onPrimary = c(ON_ACCENT),
        primaryContainer = c(SELECTED), onPrimaryContainer = c(INK),
        secondary = c(GRAPHITE), onSecondary = c(PAPER),
        secondaryContainer = c(SELECTED), onSecondaryContainer = c(INK),
        tertiary = c(ACCENT), onTertiary = c(ON_ACCENT),
        tertiaryContainer = c(SELECTED), onTertiaryContainer = c(INK),
        background = c(PAPER), onBackground = c(INK),
        surface = c(PAPER), onSurface = c(INK),
        surfaceVariant = c(SURFACE_HIGH), onSurfaceVariant = c(GRAPHITE),
        surfaceTint = c(PAPER),
        inverseSurface = c(INK), inverseOnSurface = c(PAPER), inversePrimary = c(DesignTokens.Dark.ACCENT),
        error = c(ERROR), onError = c(PAPER),
        outline = c(OUTLINE), outlineVariant = c(RULE),
        surfaceBright = c(PAPER), surfaceDim = c(SURFACE_HIGHEST),
        surfaceContainerLowest = c(PAPER), surfaceContainerLow = c(SURFACE_LOW),
        surfaceContainer = c(SURFACE), surfaceContainerHigh = c(SURFACE_HIGH),
        surfaceContainerHighest = c(SURFACE_HIGHEST),
    )
}

private val NotionDark: ColorScheme = with(DesignTokens.Dark) {
    darkColorScheme(
        primary = c(ACCENT), onPrimary = c(ON_ACCENT),
        primaryContainer = c(SELECTED), onPrimaryContainer = c(INK),
        secondary = c(GRAPHITE), onSecondary = c(PAPER),
        secondaryContainer = c(SELECTED), onSecondaryContainer = c(INK),
        tertiary = c(ACCENT), onTertiary = c(ON_ACCENT),
        tertiaryContainer = c(SELECTED), onTertiaryContainer = c(INK),
        background = c(PAPER), onBackground = c(INK),
        surface = c(PAPER), onSurface = c(INK),
        surfaceVariant = c(SURFACE_HIGHEST), onSurfaceVariant = c(GRAPHITE),
        surfaceTint = c(PAPER),
        inverseSurface = c(INK), inverseOnSurface = c(PAPER), inversePrimary = c(DesignTokens.Light.ACCENT),
        error = c(ERROR), onError = c(PAPER),
        outline = c(OUTLINE), outlineVariant = c(RULE),
        surfaceBright = c(SURFACE_HIGHEST), surfaceDim = c(PAPER),
        surfaceContainerLowest = c(0xFF141414), surfaceContainerLow = c(SURFACE_LOW),
        surfaceContainer = c(SURFACE), surfaceContainerHigh = c(SURFACE_HIGH),
        surfaceContainerHighest = c(SURFACE_HIGHEST),
    )
}

/** NotionCal Sans 한 파일(가변 굵기)에서 쓰는 굵기들. 굵기마다 wght 축 값을 맞춘다. */
@OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)
val NotionCalSans: FontFamily = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold, FontWeight.ExtraBold).map { weight ->
        Font(
            R.font.app_sans,
            weight = weight,
            variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
        )
    },
)

/**
 * 모든 글자에 NotionCal Sans와 같은 폭 숫자(tnum). 한글은 Material 기본 자간(라틴 기준 0.1~0.5sp)이 헐거워 보여
 * 본문은 0, 제목은 살짝 좁힌다.
 */
val NotionTypography: Typography = Typography().let { base ->
    fun TextStyle.notion(tracking: Float = 0f) = copy(fontFamily = NotionCalSans, fontFeatureSettings = "tnum", letterSpacing = tracking.sp)
    Typography(
        displayLarge = base.displayLarge.notion(-0.5f),
        displayMedium = base.displayMedium.notion(-0.4f),
        displaySmall = base.displaySmall.notion(-0.3f),
        headlineLarge = base.headlineLarge.notion(-0.3f),
        headlineMedium = base.headlineMedium.notion(-0.2f),
        headlineSmall = base.headlineSmall.notion(-0.2f),
        titleLarge = base.titleLarge.notion(-0.2f),
        titleMedium = base.titleMedium.notion(),
        titleSmall = base.titleSmall.notion(),
        bodyLarge = base.bodyLarge.notion(),
        bodyMedium = base.bodyMedium.notion(),
        bodySmall = base.bodySmall.notion(),
        labelLarge = base.labelLarge.notion(),
        labelMedium = base.labelMedium.notion(),
        labelSmall = base.labelSmall.notion(),
    )
}

/** 노션처럼 작은 둥근 모서리. 알약 모양(완전 둥근)은 Material 버튼 기본값으로만 남는다. */
val NotionShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)
