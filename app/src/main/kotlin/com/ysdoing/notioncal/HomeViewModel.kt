package com.ysdoing.notioncal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ysdoing.notioncal.core.data.DataSourceRepository
import com.ysdoing.notioncal.core.data.RecordSection
import com.ysdoing.notioncal.core.data.SettingsRepository
import com.ysdoing.notioncal.core.data.view.ViewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/** + 버튼 메뉴의 '노션 항목'이 고를 수 있는 등록한 보기. */
data class AddableView(val viewId: String, val name: String)

/** 하단 탭 틀의 기억할 값: 기록 탭의 마지막 칸(AX-01)과 + 메뉴의 노션 보기 목록(AX-07). 화면은 Room·DataStore만 읽는다. */
@HiltViewModel
class HomeViewModel @Inject constructor(
    private val settings: SettingsRepository,
    views: ViewRepository,
    private val dataSources: DataSourceRepository,
) : ViewModel() {
    /** AX-06 처음 설정을 띄울지: 끝내지(또는 넘기지) 않았고 등록한 데이터베이스가 없다. 이미 쓰던 사람에게는 띄우지 않는다. */
    suspend fun shouldOnboard(): Boolean =
        !settings.settings.first().onboardingDone && dataSources.observeAll().first().isEmpty()

    val recordSection: StateFlow<RecordSection> = settings.settings.map { it.recordSection }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, RecordSection.HABIT)

    val views: StateFlow<List<AddableView>> = views.observeRegistered()
        .map { list -> list.map { AddableView(it.viewId, it.name) } }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** 하단 탭(보이는 것 순서대로). null이면 아직 읽는 중. */
    val tabs: StateFlow<List<HomeTab>?> = settings.settings.map { visibleTabs(it.homeTabs) }.distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun setRecordSection(section: RecordSection) {
        viewModelScope.launch { settings.setRecordSection(section) }
    }
}
