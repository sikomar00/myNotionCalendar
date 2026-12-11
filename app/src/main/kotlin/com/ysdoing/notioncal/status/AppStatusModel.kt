package com.ysdoing.notioncal.status

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.ysdoing.notioncal.core.data.APP_ZONE
import com.ysdoing.notioncal.core.data.AppHealth
import com.ysdoing.notioncal.core.data.ConflictRepository
import com.ysdoing.notioncal.core.data.DataSourceRepository
import com.ysdoing.notioncal.core.data.SchemaIssue
import com.ysdoing.notioncal.core.data.SettingsRepository
import com.ysdoing.notioncal.core.data.SyncRequester
import com.ysdoing.notioncal.core.data.SyncStatusRepository
import com.ysdoing.notioncal.core.data.SyncTrigger
import com.ysdoing.notioncal.core.data.db.ConflictEntity
import com.ysdoing.notioncal.settings.SyncProblem
import com.ysdoing.notioncal.settings.syncProblemOf
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import javax.inject.Inject

/** AX-04 모든 탭 위쪽 상태 줄과 동기화 시트가 보는 값. 화면은 Room만 읽는다. */
data class AppStatusState(
    val syncing: Boolean = false,
    val lastSuccessAt: Long? = null,
    /** 가장 최근 동기화가 실패한 이유. 성공이면 null. */
    val problem: SyncProblem? = null,
    val hasSources: Boolean = true,
    /** 아직 노션에 보내지 않은 쓰기 수(NS-04). */
    val pendingWrites: Int = 0,
    /** 확인하지 않은 충돌·반영 실패(NS-05). */
    val writeIssues: List<ConflictEntity> = emptyList(),
    /** NS-09 확인하지 않은 속성 변경(데이터베이스별). */
    val schemaAlerts: List<SchemaAlert> = emptyList(),
    /** 동기화 시트의 데이터베이스별 마지막으로 맞춘 시각. */
    val sources: List<SourceSyncTime> = emptyList(),
    /** 주기 동기화 간격(분). 배터리 안내는 동기화가 이보다 많이 늦을 때만 띄운다(AX-05). */
    val syncIntervalMinutes: Int = 60,
)

/**
 * AX-05: 동기화가 실제로 늦었는지. 마지막 성공이 주기의 두 배에 여유 15분을 더한 것보다 오래됐다.
 * 한 번도 성공하지 않았으면(처음 연결 중이거나 실패) 배터리 탓이 아니므로 늦은 것으로 보지 않는다.
 */
fun syncLate(state: AppStatusState, now: Long): Boolean {
    val last = state.lastSuccessAt ?: return false
    if (state.syncing) return false
    return now - last > (state.syncIntervalMinutes * 2L + 15) * 60_000
}

/** NS-09 한 데이터베이스의 속성 변경 알림. [databaseId]·[dataSourceId]로 '속성 연결' 화면을 연다. */
data class SchemaAlert(val dataSourceId: String, val databaseId: String, val name: String, val issues: List<SchemaIssue>)

data class SourceSyncTime(val name: String, val lastSyncAt: Long?)

/** 위쪽에 한 번에 하나만 띄우는 안내(AX-04). 순서가 우선순위다: 인증 > 반영 실패 > 속성 변경 > 그 밖. */
enum class StatusBanner { AUTH, NOT_SHARED, WRITE_ISSUES, SCHEMA, ONBOARDING, BATTERY }

/** 지금 띄울 안내 하나. [batteryGuide]는 배터리 최적화 안내를 띄울 조건(S25-03, 최적화 중이고 동기화가 늦음 — AX-05)이 맞는지. */
fun pickBanner(state: AppStatusState, batteryGuide: Boolean): StatusBanner? = when {
    state.problem == SyncProblem.AUTH -> StatusBanner.AUTH
    state.problem == SyncProblem.NOT_SHARED -> StatusBanner.NOT_SHARED
    state.writeIssues.isNotEmpty() -> StatusBanner.WRITE_ISSUES
    state.schemaAlerts.isNotEmpty() -> StatusBanner.SCHEMA
    !state.hasSources -> StatusBanner.ONBOARDING
    batteryGuide -> StatusBanner.BATTERY
    else -> null
}

/** 상태 줄 문구의 종류. 문구는 화면이 고른다. */
enum class StatusKind { SYNCING, CONNECTION_PROBLEM, FAILED, PENDING, SYNCED, NEVER }

fun statusKind(state: AppStatusState): StatusKind = when {
    state.syncing -> StatusKind.SYNCING
    state.problem == SyncProblem.AUTH || state.problem == SyncProblem.NOT_SHARED -> StatusKind.CONNECTION_PROBLEM
    state.problem == SyncProblem.OTHER -> StatusKind.FAILED
    state.pendingWrites > 0 -> StatusKind.PENDING
    state.lastSuccessAt != null -> StatusKind.SYNCED
    else -> StatusKind.NEVER
}

private val timeOnly = DateTimeFormatter.ofPattern("HH:mm")
private val dateTime = DateTimeFormatter.ofPattern("M/d HH:mm")

/** 오늘이면 시각만, 아니면 날짜와 시각. */
fun syncTimeText(at: Long, today: LocalDate): String {
    val time = Instant.ofEpochMilli(at).atZone(APP_ZONE)
    return time.format(if (time.toLocalDate() == today) timeOnly else dateTime)
}

@HiltViewModel
class StatusViewModel @Inject constructor(
    private val syncRequester: SyncRequester,
    syncStatus: SyncStatusRepository,
    private val dataSources: DataSourceRepository,
    private val conflicts: ConflictRepository,
    settings: SettingsRepository,
    health: AppHealth,
) : ViewModel() {
    private val writes = combine(conflicts.pendingCount, conflicts.unseen) { pending, issues -> pending to issues }

    val state: StateFlow<AppStatusState> = combine(
        syncRequester.isSyncing,
        syncStatus.latest,
        syncStatus.latestSuccess,
        dataSources.observeAll(),
        combine(writes, settings.settings) { w, s -> w to s.syncIntervalMinutes },
    ) { syncing, latest, success, sources, (w, interval) ->
        val (pending, issues) = w
        AppStatusState(
            syncing = syncing,
            lastSuccessAt = success?.at,
            problem = syncProblemOf(latest?.let { it.result to it.error }),
            hasSources = sources.isNotEmpty(),
            pendingWrites = pending,
            writeIssues = issues,
            schemaAlerts = sources.mapNotNull { source ->
                SchemaIssue.parse(source.schemaIssues).filterNot { it.acknowledged }.takeIf { it.isNotEmpty() }
                    ?.let { SchemaAlert(source.dataSourceId, source.databaseId, source.name, it) }
            },
            sources = sources.filter { it.enabled }.map { SourceSyncTime(it.name, it.lastSyncAt) },
            syncIntervalMinutes = interval,
        )
    }.flowOn(Dispatchers.Default).catch { error ->
        // DB를 열지 못하면 앱이 죽는 대신 진단 화면으로 간다(PF-10).
        health.report(error)
        emit(AppStatusState())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppStatusState())

    /** 동기화 시트의 '지금 맞추기'. 요청만 하고 노션 호출은 sync 모듈이 한다. */
    fun syncNow() = syncRequester.request(SyncTrigger.PULL_TO_REFRESH)

    fun acknowledgeSchema(dataSourceId: String) {
        viewModelScope.launch { dataSources.acknowledgeSchemaIssues(dataSourceId) }
    }

    fun acknowledgeIssues() {
        viewModelScope.launch { conflicts.markAllSeen() }
    }

    fun resolveUncertainCreate(issue: ConflictEntity, retry: Boolean) {
        viewModelScope.launch {
            conflicts.resolveUncertainCreate(issue, retry)
            syncRequester.request(SyncTrigger.PULL_TO_REFRESH)
        }
    }
}
