plugins {
    alias(libs.plugins.notioncal.android.library)
    alias(libs.plugins.notioncal.android.compose)
    alias(libs.plugins.notioncal.hilt)
}

android {
    namespace = "com.ysdoing.notioncal.feature.today"
}

dependencies {
    // AX-11 오늘 탭도 :core:data(Room)만 읽고, 쓰기(일정 완료·습관 체크)는 저장소의 아웃박스로 보낸다(PRD §7).
    // 일정 줄은 퀵 시트의 DayList를 같이 쓴다(화면 간 공유는 :feature:quicksheet).
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:quicksheet"))
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.compose.material.icons.core)

    testImplementation(libs.junit4)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.compose.ui.test.junit4)
    debugImplementation(libs.compose.ui.test.manifest)
}
