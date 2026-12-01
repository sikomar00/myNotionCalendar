plugins {
    alias(libs.plugins.notioncal.android.library)
    alias(libs.plugins.notioncal.android.compose)
}

android {
    namespace = "com.ysdoing.notioncal.core.designsystem"
}

dependencies {
    // 화면 틀 색 값(DesignTokens)만 쓴다. 네트워크·DB는 쓰지 않는 UI 전용 모듈(CLAUDE.md 모듈 규칙).
    implementation(project(":core:data"))
    // 공용 시트의 더보기·목록 줄 화살표 아이콘(UX-06), 위젯 시트의 예측형 뒤로 가기(AX-12).
    implementation(libs.compose.material.icons.core)
    implementation(libs.androidx.activity.compose)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
