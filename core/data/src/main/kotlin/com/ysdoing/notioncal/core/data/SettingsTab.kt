package com.ysdoing.notioncal.core.data

/**
 * Phase 11f ST-01 설정 카테고리. [id]는 바로가기 인자(`settings?tab=<id>`)와 마지막으로 본 카테고리 저장에 쓴다.
 * 월 화면 같은 기능 모듈이 :app의 설정 화면을 몰라도 어느 카테고리로 열지 말할 수 있게 여기 둔다.
 */
enum class SettingsTab(val id: String) {
    CONNECTION("connection"),
    DATABASE("database"),
    DISPLAY("display"),
    /** 알림·동기화(동기화 주기는 한 줄뿐이라 알림과 한 페이지에 둔다). */
    NOTIFICATIONS("notifications"),
    ABOUT("about"),
    WIDGETS("widgets"),
    ;

    companion object {
        /** 예전 'sync' 페이지(바로가기·마지막으로 본 카테고리)는 합친 알림·동기화 페이지로 연다. */
        fun fromId(id: String?): SettingsTab? = if (id == LEGACY_SYNC) NOTIFICATIONS else entries.firstOrNull { it.id == id }

        private const val LEGACY_SYNC = "sync"
    }
}
