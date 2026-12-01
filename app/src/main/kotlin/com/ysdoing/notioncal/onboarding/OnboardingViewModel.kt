package com.ysdoing.notioncal.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ysdoing.notioncal.core.data.DataSourceRepository
import com.ysdoing.notioncal.core.data.SettingsRepository
import com.ysdoing.notioncal.core.data.view.ViewRepository
import com.ysdoing.notioncal.core.sync.ConnectionResult
import com.ysdoing.notioncal.core.sync.ConnectionService
import com.ysdoing.notioncal.core.sync.SharedDatabasesResult
import com.ysdoing.notioncal.settings.ConnectionUi
import com.ysdoing.notioncal.settings.SharedListUi
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * AX-06 복사한 글이 노션 키처럼 보이는지(앞머리·공백 없음·길이). 아니면 저장하지 않고 다시 복사해 달라고 한다.
 * 키 값은 어디에도 남기지 않는다(로그·저장 상태 없음).
 */
fun looksLikeNotionKey(text: String?): Boolean {
    val key = text?.trim() ?: return false
    return (key.startsWith("ntn_") || key.startsWith("secret_")) && key.length >= 20 && key.none { it.isWhitespace() }
}

/** 온보딩 ②에서 지금까지 더한 것(이름). */
data class AddedSoFar(val databases: List<String> = emptyList(), val views: List<String> = emptyList()) {
    val any: Boolean get() = databases.isNotEmpty() || views.isNotEmpty()
}

/** AX-06 처음 설정 3단계(노션 연결 → 데이터베이스 고르기 → 위젯 놓기). 노션 호출은 sync 모듈의 [ConnectionService]가 한다. */
@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val connection: ConnectionService,
    private val settings: SettingsRepository,
    dataSources: DataSourceRepository,
    views: ViewRepository,
) : ViewModel() {
    private val _tokenSaved = MutableStateFlow<Boolean?>(null)
    val tokenSaved: StateFlow<Boolean?> = _tokenSaved.asStateFlow()

    private val _connection = MutableStateFlow<ConnectionUi>(ConnectionUi.Idle)
    val connectionState: StateFlow<ConnectionUi> = _connection.asStateFlow()

    private val _shared = MutableStateFlow(SharedListUi())
    val shared: StateFlow<SharedListUi> = _shared.asStateFlow()

    val added: StateFlow<AddedSoFar> = combine(dataSources.observeAll(), views.observeRegistered()) { sources, registered ->
        AddedSoFar(sources.map { it.name }, registered.map { it.name })
    }.catch { emit(AddedSoFar()) }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AddedSoFar())

    init {
        viewModelScope.launch { _tokenSaved.value = connection.hasToken() }
    }

    /** 키를 저장하고 바로 연결을 확인한다. 노션 키처럼 보이지 않으면 false(저장하지 않음). */
    fun connect(key: String): Boolean {
        if (!looksLikeNotionKey(key)) return false
        viewModelScope.launch {
            _connection.value = ConnectionUi.Testing
            val result = connection.saveAndTest(key.trim())
            _tokenSaved.value = true
            _connection.value = ConnectionUi.Done(result)
            // 연결되면 다음 단계 목록을 미리 받아 둔다.
            if (result is ConnectionResult.Connected) loadShared()
        }
        return true
    }

    /** ② 이 연결에 공유된 데이터베이스 목록. 돌아올 때마다 다시 받아 '등록됨'을 맞춘다. */
    fun loadShared() {
        if (_shared.value.loading) return
        _shared.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            _shared.value = when (val result = connection.sharedDatabases()) {
                is SharedDatabasesResult.Ok -> SharedListUi(databases = result.databases, truncated = result.truncated)
                is SharedDatabasesResult.Failed -> SharedListUi(error = result.error)
            }
        }
    }

    /** 끝냈거나 '나중에'로 넘겼다. 다시 자동으로 띄우지 않는다(데이터베이스가 없으면 상태 줄 안내가 다시 열 수 있다). */
    fun finish() {
        viewModelScope.launch { settings.setOnboardingDone() }
    }
}
