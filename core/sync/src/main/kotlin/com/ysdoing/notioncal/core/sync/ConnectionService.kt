package com.ysdoing.notioncal.core.sync

import com.ysdoing.notioncal.core.data.db.ViewDao
import com.ysdoing.notioncal.core.data.view.NotionPeople
import com.ysdoing.notioncal.core.data.view.NotionPerson
import com.ysdoing.notioncal.core.data.IoDispatcher
import com.ysdoing.notioncal.core.data.SecretStore
import com.ysdoing.notioncal.core.data.LedgerPropIds
import com.ysdoing.notioncal.core.data.SourceKind
import com.ysdoing.notioncal.core.data.sourceKind
import com.ysdoing.notioncal.core.data.SyncTrigger
import com.ysdoing.notioncal.core.data.db.DataSourceDao
import com.ysdoing.notioncal.core.data.db.DataSourceEntity
import com.ysdoing.notioncal.core.notion.NotionClient
import com.ysdoing.notioncal.core.notion.NotionError
import com.ysdoing.notioncal.core.notion.NotionException
import com.ysdoing.notioncal.core.notion.SharedDataSource
import com.ysdoing.notioncal.core.notion.dto.DataSourceDto
import com.ysdoing.notioncal.core.notion.dto.plainTitle
import com.ysdoing.notioncal.core.notion.mapping.NotionLinkParser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import com.ysdoing.notioncal.core.data.DataSourceRepository

/** 연결 테스트 결과(NS-01). */
sealed interface ConnectionResult {
    data class Connected(val botName: String?) : ConnectionResult
    data class Failed(val error: NotionError) : ConnectionResult
}

/** DB 링크를 조회한 결과. 여러 data source를 가진 DB면 [dataSources]에서 고른다. */
data class DatabaseInspection(
    val databaseId: String,
    val dataSources: List<Pair<String, String>>,
    val dataSourceId: String,
    val name: String,
    val schema: DataSourceDto,
    val candidates: MappingCandidates,
    val suggestion: MappingChoice?,
    /** 이미 등록한 DB면 그 색(다시 연결 때 색을 유지, NS-09). */
    val existingColorHex: String? = null,
    /** 이미 등록한 DB의 종류. ✅ 습관 기록이면 등록 화면이 '습관 기록'으로 연다. */
    val existingKind: SourceKind? = null,
    /** HB-01 '습관 기록'으로 쓸 때의 추천 매핑(제목·날짜·relation이 없으면 null). */
    val logSuggestion: HabitLogChoice? = null,
    /** 날짜 없이 relation만 있다: 🌱 습관 링크를 넣은 것으로 보고 ✅ 습관 기록 링크를 안내한다. */
    val looksLikeHabitDatabase: Boolean = false,
    /** LD-01 '가계부(거래내역)'로 쓸 때의 추천 매핑(금액·타입이 없으면 null). */
    val ledgerSuggestion: LedgerChoice? = null,
    /** LD-01 가계부로 쓸 수 없는 이유(금액이 number가 아님 등). 금액처럼 보이는 속성이 있을 때만 보인다. */
    val ledgerProblem: LedgerProblem? = null,
    /** 노션의 부모 페이지 ID(같은 페이지의 예산·카테고리 마스터 찾기). */
    val parentPageId: String? = null,
    /** 이미 거래내역으로 등록한 DB(다시 연결)면 사용자가 고른 지출 부호·예산 그룹. 등록 화면이 이 값으로 시작한다. */
    val existingSpendNegative: Boolean? = null,
    val existingBudgetGroup: String? = null,
)

/** LD-01 예산·카테고리 마스터 찾기 결과. 못 찾은 쪽은 null이고 등록 화면이 링크 칸을 보인다. */
data class LedgerCompanions(val budget: CompanionInspection?, val category: CompanionInspection?)

sealed interface CompanionResult {
    data class Ok(val inspection: CompanionInspection) : CompanionResult
    data object InvalidLink : CompanionResult

    /** 예산이면 기간유형·기간값, 카테고리면 제목이 없어 쓸 수 없다. */
    data object Unusable : CompanionResult
    data class Failed(val error: NotionError) : CompanionResult
}

/** NS-02 DB 추가 목록의 한 줄: 이 연결에 공유된 DB. [registered]면 이미 등록했다(짝으로 함께 등록한 것 포함). */
data class SharedDatabase(val databaseId: String, val dataSourceId: String, val name: String, val registered: Boolean)

sealed interface SharedDatabasesResult {
    /** [truncated]면 목록이 길어 앞쪽만 받았다(없으면 링크 붙여넣기). */
    data class Ok(val databases: List<SharedDatabase>, val truncated: Boolean = false) : SharedDatabasesResult
    data class Failed(val error: NotionError) : SharedDatabasesResult
}

/**
 * 등록 안 한 DB를 먼저, 그 안에서는 이름순(노션 검색은 최근 수정순이라 목록이 매번 흔들린다). 이름은 한국어 순서(대소문자 무시)로,
 * 제목이 없는 DB는 끝에 둔다.
 */
internal fun sharedDatabases(shared: List<SharedDataSource>, registeredIds: Set<String>): List<SharedDatabase> {
    val byName = Collator.getInstance(Locale.KOREAN).apply { strength = Collator.SECONDARY }
    return shared.map { SharedDatabase(it.databaseId, it.dataSourceId, it.name, it.dataSourceId in registeredIds) }
        .sortedWith(compareBy<SharedDatabase>({ it.registered }, { it.name.isBlank() }).thenComparing({ it.name }, byName))
}

sealed interface InspectResult {
    data class Ok(val inspection: DatabaseInspection) : InspectResult
    data object InvalidLink : InspectResult
    data class Failed(val error: NotionError) : InspectResult
}

/** 설정 화면의 토큰 저장·연결 테스트·DB 등록(NS-01, NS-02). */
@Singleton
class ConnectionService @Inject constructor(
    private val secretStore: SecretStore,
    private val client: NotionClient,
    private val dataSourceDao: DataSourceDao,
    private val scheduler: SyncScheduler,
    @IoDispatcher private val io: CoroutineDispatcher,
    private val dataSources: DataSourceRepository,
    private val viewDao: ViewDao,
) {
    suspend fun hasToken(): Boolean = withContext(io) { !secretStore.token().isNullOrBlank() }

    /** 토큰을 암호화 저장한 뒤 `users/me`로 확인한다. 실패해도 저장은 유지하고 원인을 돌려준다. */
    suspend fun saveAndTest(token: String): ConnectionResult = withContext(io) {
        secretStore.saveToken(token)
        test()
    }

    suspend fun test(): ConnectionResult = withContext(io) {
        try {
            ConnectionResult.Connected(client.me().name)
        } catch (e: NotionException) {
            ConnectionResult.Failed(e.error)
        }
    }

    /**
     * PR 3단계 '노션의 나' 후보: 받아 둔 보기 행의 사람 값과, 통합에 '사용자 정보 읽기' 권한이 있으면 워크스페이스 사람 목록.
     * 권한이 없거나(403) 연결이 안 되면 행에서 찾은 사람만 돌려준다. 이름순, 같은 사람은 한 번.
     */
    suspend fun peopleCandidates(): List<NotionPerson> = withContext(io) {
        val fromRows = NotionPeople.candidates(viewDao.allTyped())
        val fromWorkspace = try {
            client.people().map { NotionPerson(it.id, it.name.orEmpty()) }.filter { it.name.isNotBlank() }
        } catch (_: NotionException) {
            emptyList()
        }
        (fromWorkspace + fromRows).distinctBy { it.id }.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    /** NS-02: 링크를 붙여넣지 않고 고르도록, 이 연결에 공유된 DB 목록(읽기만). */
    suspend fun sharedDatabases(): SharedDatabasesResult = withContext(io) {
        try {
            val registered = dataSourceDao.observeAll().first().map { it.dataSourceId }.toSet()
            val shared = client.sharedDataSources()
            SharedDatabasesResult.Ok(sharedDatabases(shared.items, registered), shared.truncated)
        } catch (e: NotionException) {
            SharedDatabasesResult.Failed(e.error)
        }
    }

    suspend fun inspect(link: String, preferredDataSourceId: String? = null): InspectResult = withContext(io) {
        val parsedId = NotionLinkParser.databaseId(link) ?: return@withContext InspectResult.InvalidLink
        // 🌱 습관·예산·카테고리 마스터 다시 연결(NS-09): 짝인 ✅ 습관 기록·거래내역으로 연다(한 화면에서 함께 맞춘다).
        val preferredRow = preferredDataSourceId?.let { dataSourceDao.get(it) }
        val pairedLog = when (preferredRow?.sourceKind) {
            SourceKind.HABIT -> dataSourceDao.linkedTo(preferredRow.dataSourceId).firstOrNull()
            SourceKind.BUDGET, SourceKind.CATEGORY -> preferredRow.linkDataSourceId?.let { dataSourceDao.get(it) }
            else -> null
        }
        val databaseId = pairedLog?.databaseId ?: parsedId
        val preferred = pairedLog?.dataSourceId ?: preferredDataSourceId
        try {
            val database = client.database(databaseId)
            val refs = database.dataSources.map { it.id to it.name }
            val dataSourceId = preferred?.takeIf { id -> refs.any { it.first == id } }
                ?: refs.firstOrNull()?.first
                ?: return@withContext InspectResult.Failed(NotionError.NotShared)
            val schema = client.dataSource(dataSourceId)
            val name = database.title.plainTitle().ifBlank {
                schema.title.plainTitle()
            }
            val existing = dataSourceDao.get(dataSourceId)
            val suggested = MappingSuggester.suggest(schema)
            InspectResult.Ok(
                DatabaseInspection(
                    databaseId = database.id,
                    dataSources = refs,
                    dataSourceId = dataSourceId,
                    name = name,
                    schema = schema,
                    candidates = MappingSuggester.candidates(schema),
                    suggestion = existing?.takeIf { it.sourceKind == SourceKind.CALENDAR }?.let { keepValidMapping(it, schema, suggested) } ?: suggested,
                    existingColorHex = existing?.colorHex,
                    existingKind = existing?.sourceKind,
                    logSuggestion = existing?.takeIf { it.sourceKind == SourceKind.HABIT_LOG }?.let { keepValidLog(it, schema) }
                        ?: HabitSuggester.suggestLog(schema),
                    looksLikeHabitDatabase = HabitSuggester.looksLikeHabitDatabase(schema),
                    ledgerSuggestion = existing?.takeIf { it.sourceKind == SourceKind.LEDGER }?.let { keepValidLedger(it, schema) }
                        ?: LedgerSuggester.suggestLedger(schema),
                    ledgerProblem = LedgerSuggester.problem(schema)
                        ?.takeIf { schema.properties.values.any { p -> p.name.trim() in setOf("금액", "Amount") } },
                    parentPageId = database.parent?.pageId,
                    existingSpendNegative = existing?.takeIf { it.sourceKind == SourceKind.LEDGER }?.spendNegative,
                    existingBudgetGroup = existing?.takeIf { it.sourceKind == SourceKind.LEDGER }?.budgetGroup,
                ),
            )
        } catch (e: NotionException) {
            InspectResult.Failed(e.error)
        }
    }

    /** 매핑을 저장하고 해당 DB의 첫 범위 동기화를 요청한다. 같은 data source를 다시 등록하면 매핑만 바꾼다. */
    suspend fun register(inspection: DatabaseInspection, choice: MappingChoice, colorHex: String) = withContext(io) {
        val schemaById = inspection.schema.properties.values.associateBy { it.id }
        val doneProp = choice.donePropId?.let(schemaById::get)
        val (doneOption, undoneOption) = doneProp?.let(MappingSuggester::statusOptions) ?: (null to null)
        val existing = dataSourceDao.get(inspection.dataSourceId)
        val mappingChanged = existing != null &&
            (existing.titlePropId != choice.titlePropId || existing.datePropId != choice.datePropId || existing.donePropId != choice.donePropId ||
                existing.colorPropId != choice.colorPropId || existing.sortPropId != choice.sortPropId)
        dataSourceDao.upsert(
            DataSourceEntity(
                dataSourceId = inspection.dataSourceId,
                databaseId = inspection.databaseId,
                name = inspection.name,
                colorHex = colorHex,
                titlePropId = choice.titlePropId,
                datePropId = choice.datePropId,
                donePropId = choice.donePropId,
                doneType = MappingSuggester.doneType(doneProp)?.name,
                doneOption = doneOption,
                undoneOption = undoneOption,
                colorPropId = choice.colorPropId,
                sortPropId = choice.sortPropId,
                enabled = existing?.enabled ?: true,
                // 매핑이 바뀌면 처음부터 다시 받는다.
                lastSyncAt = existing?.lastSyncAt?.takeUnless { mappingChanged },
                lastFullSyncAt = existing?.lastFullSyncAt?.takeUnless { mappingChanged },
                position = existing?.position ?: dataSourceDao.nextPosition(),
                colorOptions = existing?.colorOptions,
                propCatalog = existing?.propCatalog,
                extraPropIds = existing?.extraPropIds,
                useOptionColors = existing?.useOptionColors ?: true,
                // 다시 연결(NS-09)하면 알림을 지우고, 이름은 다음 동기화에서 새 매핑으로 다시 적는다.
                mappedPropNames = existing?.mappedPropNames?.takeUnless { mappingChanged },
                schemaIssues = null,
                emphasisPropId = existing?.emphasisPropId,
                emphasisOptionIds = existing?.emphasisOptionIds,
                kind = SourceKind.CALENDAR.name,
            ),
        )
        scheduler.request(SyncTrigger.APP_OPEN, inspection.dataSourceId)
    }

    /** HB-01: 기록 DB의 relation([linkPropId])이 가리키는 🌱 습관을 읽어 추천 매핑을 만든다. */
    suspend fun inspectHabits(log: DatabaseInspection, linkPropId: String): HabitInspectResult = withContext(io) {
        val relation = HabitSuggester.relationTarget(log.schema, linkPropId) ?: return@withContext HabitInspectResult.NoRelationTarget
        val habitSourceId = relation.dataSourceId ?: return@withContext HabitInspectResult.NoRelationTarget
        try {
            val schema = client.dataSource(habitSourceId)
            val databaseId = relation.databaseId
            val name = databaseId?.let { id -> runCatching { client.database(id) }.getOrNull()?.title?.plainTitle() }
                ?.takeIf { it.isNotBlank() }
                ?: schema.title.plainTitle()
            val existing = dataSourceDao.get(habitSourceId)?.takeIf { it.sourceKind == SourceKind.HABIT }
            val suggested = HabitSuggester.suggestHabit(schema)
            HabitInspectResult.Ok(
                HabitInspection(
                    target = HabitTarget(habitSourceId, databaseId ?: existing?.databaseId ?: habitSourceId, name),
                    candidates = HabitSuggester.candidates(schema),
                    suggestion = existing?.let { keepValidHabit(it, schema) } ?: suggested,
                ),
            )
        } catch (e: NotionException) {
            HabitInspectResult.Failed(e.error)
        }
    }

    /** LD-01: 거래내역과 같은 페이지의 자식 DB에서 예산·카테고리 마스터를 찾는다. 찾지 못하거나 읽을 수 없으면 그쪽은 null. */
    suspend fun findLedgerCompanions(ledger: DatabaseInspection): LedgerCompanions = withContext(io) {
        val pageId = ledger.parentPageId ?: return@withContext LedgerCompanions(null, null)
        val children = try {
            client.childDatabases(pageId)
        } catch (e: NotionException) {
            return@withContext LedgerCompanions(null, null)
        }
        val (budgetId, categoryId) = LedgerSuggester.pickCompanions(children.filterNot { it.first == ledger.databaseId })
        LedgerCompanions(
            budget = budgetId?.let { (inspectCompanionDatabase(it, budget = true) as? CompanionResult.Ok)?.inspection },
            category = categoryId?.let { (inspectCompanionDatabase(it, budget = false) as? CompanionResult.Ok)?.inspection },
        )
    }

    /** LD-01: 자동으로 못 찾았을 때 사용자가 넣은 예산·카테고리 마스터 링크를 조회한다. */
    suspend fun inspectCompanion(link: String, budget: Boolean): CompanionResult = withContext(io) {
        val databaseId = NotionLinkParser.databaseId(link) ?: return@withContext CompanionResult.InvalidLink
        inspectCompanionDatabase(databaseId, budget)
    }

    private suspend fun inspectCompanionDatabase(databaseId: String, budget: Boolean): CompanionResult = try {
        val database = client.database(databaseId)
        val dataSourceId = database.dataSources.firstOrNull()?.id ?: throw NotionException(NotionError.NotShared)
        val schema = client.dataSource(dataSourceId)
        val name = database.title.plainTitle().ifBlank { schema.title.plainTitle() }
        val budgetChoice = if (budget) LedgerSuggester.suggestBudget(schema) else null
        val categoryChoice = if (budget) null else LedgerSuggester.suggestCategory(schema)
        if (budgetChoice == null && categoryChoice == null) {
            CompanionResult.Unusable
        } else {
            CompanionResult.Ok(
                CompanionInspection(
                    target = HabitTarget(dataSourceId, database.id, name),
                    candidates = LedgerSuggester.candidates(schema),
                    budget = budgetChoice,
                    category = categoryChoice,
                    groupOptions = LedgerSuggester.groupOptions(schema, budgetChoice?.group),
                ),
            )
        }
    } catch (e: NotionException) {
        CompanionResult.Failed(e.error)
    }

    /** LD-01: 거래내역·예산·카테고리 마스터를 한 묶음으로 저장하고 셋 다 동기화를 요청한다(예산·카테고리 먼저). */
    suspend fun registerLedger(
        ledger: DatabaseInspection,
        ledgerChoice: LedgerChoice,
        budget: CompanionInspection,
        budgetChoice: BudgetChoice,
        category: CompanionInspection,
        categoryChoice: CategoryChoice,
        budgetGroup: String,
        spendNegative: Boolean,
        colorHex: String,
    ) = withContext(io) {
        val ids = listOf(ledger.dataSourceId, budget.target.dataSourceId, category.target.dataSourceId)
        val (ledgerRow, budgetRow, categoryRow) = ledgerRows(
            ledger = HabitTarget(ledger.dataSourceId, ledger.databaseId, ledger.name),
            ledgerChoice = ledgerChoice,
            budget = budget.target,
            budgetChoice = budgetChoice,
            category = category.target,
            categoryChoice = categoryChoice,
            budgetGroup = budgetGroup,
            spendNegative = spendNegative,
            colorHex = colorHex,
            existing = ids.mapNotNull { id -> dataSourceDao.get(id)?.let { id to it } }.toMap(),
            nextPosition = dataSourceDao.nextPosition(),
        )
        listOf(ledgerRow, budgetRow, categoryRow).forEach { dataSourceDao.upsert(it) }
        scheduler.request(SyncTrigger.APP_OPEN, categoryRow.dataSourceId)
        scheduler.request(SyncTrigger.APP_OPEN, budgetRow.dataSourceId)
        scheduler.request(SyncTrigger.APP_OPEN, ledgerRow.dataSourceId)
    }

    /** HB-01: ✅ 습관 기록과 🌱 습관을 한 쌍으로 저장하고 두 DB 모두 동기화를 요청한다(습관을 먼저). */
    suspend fun registerHabit(log: DatabaseInspection, logChoice: HabitLogChoice, habit: HabitInspection, habitChoice: HabitChoice, colorHex: String) =
        withContext(io) {
            val existingLog = dataSourceDao.get(log.dataSourceId)
            val (logRow, habitRow) = habitRows(
                log = HabitTarget(log.dataSourceId, log.databaseId, log.name),
                logChoice = logChoice,
                habit = habit.target,
                habitChoice = habitChoice,
                colorHex = colorHex,
                existingLog = existingLog,
                existingHabit = dataSourceDao.get(habit.target.dataSourceId),
                nextPosition = dataSourceDao.nextPosition(),
            )
            dataSourceDao.upsert(logRow)
            dataSourceDao.upsert(habitRow)
            // 다른 🌱로 다시 연결했으면, 이제 아무 기록 DB도 가리키지 않는 옛 🌱를 지운다(설정에 홀로 남아 계속 동기화됐다).
            existingLog?.linkDataSourceId?.takeIf { it != habitRow.dataSourceId }?.let { dataSources.deleteOrphanHabit(it) }
            scheduler.request(SyncTrigger.APP_OPEN, habitRow.dataSourceId)
            scheduler.request(SyncTrigger.APP_OPEN, logRow.dataSourceId)
        }
}

/** 다시 연결: 기록 DB의 지금 매핑 중 스키마에 남은 것만 쓰고, 하나라도 사라졌으면 추천값을 쓴다. */
internal fun keepValidLog(existing: DataSourceEntity, schema: DataSourceDto): HabitLogChoice? {
    val types = schema.properties.values.associate { it.id to it.type }
    val date = existing.datePropId?.takeIf { types[it] == "date" }
    val link = existing.linkPropId?.takeIf { types[it] == "relation" }
    val title = existing.titlePropId.takeIf { types[it] == "title" }
    return if (title != null && date != null && link != null) HabitLogChoice(title, date, link) else HabitSuggester.suggestLog(schema)
}

/**
 * 다시 연결: 거래내역의 지금 매핑 중 스키마에 남은 것은 두고(같은 종류일 때), 사라지거나 비어 있던 칸은 새 등록처럼 추천값으로 채운다
 * (등록 때 노션에 없던 속성을 나중에 더한 경우. 등록 화면에서 보이니 사용자가 비울 수 있다).
 * 제목·날짜·금액·타입을 채울 수 없으면 추천값 전체(없으면 null)를 쓴다.
 */
internal fun keepValidLedger(existing: DataSourceEntity, schema: DataSourceDto): LedgerChoice? {
    val suggested = LedgerSuggester.suggestLedger(schema)
    val types = schema.properties.values.associate { it.id to it.type }
    val ids = LedgerPropIds.parse(existing.rolePropIds)
    fun keep(id: String?, type: String) = id?.takeIf { types[it] == type }
    return LedgerChoice(
        titlePropId = keep(existing.titlePropId, "title") ?: suggested?.titlePropId ?: return suggested,
        datePropId = keep(existing.datePropId, "date") ?: suggested?.datePropId ?: return suggested,
        amount = keep(ids.amount, "number") ?: suggested?.amount ?: return suggested,
        flow = keep(ids.flow, "select") ?: suggested?.flow ?: return suggested,
        category = keep(ids.category, "select") ?: suggested?.category,
        time = keep(ids.time, "rich_text") ?: suggested?.time,
        payment = keep(ids.payment, "select") ?: suggested?.payment,
        planned = keep(ids.planned, "checkbox") ?: suggested?.planned,
        manual = keep(ids.manual, "checkbox") ?: suggested?.manual,
    )
}

/** 다시 연결: 🌱 습관의 지금 매핑 중 스키마에 남은 것은 두고, 사라진 것만 추천값으로 채운다. */
internal fun keepValidHabit(existing: DataSourceEntity, schema: DataSourceDto): HabitChoice? {
    val suggested = HabitSuggester.suggestHabit(schema) ?: return null
    val types = schema.properties.values.associate { it.id to it.type }
    val ids = com.ysdoing.notioncal.core.data.HabitPropIds.parse(existing.habitPropIds)
    fun keep(id: String?, type: String, fallback: String?) = id?.takeIf { types[it] == type } ?: fallback
    return HabitChoice(
        titlePropId = keep(existing.titlePropId, "title", suggested.titlePropId)!!,
        emoji = keep(ids.emoji, "rich_text", suggested.emoji),
        weeklyTarget = keep(ids.weeklyTarget, "number", suggested.weeklyTarget),
        active = keep(ids.active, "checkbox", suggested.active),
        startDate = keep(ids.startDate, "date", suggested.startDate),
        sortOrder = keep(ids.sortOrder, "number", suggested.sortOrder),
    )
}

/**
 * 다시 연결(NS-09): 지금 매핑 중 스키마에 남아 있는 속성은 그대로 두고, 사라진 것만 추천값으로 채운다.
 * 제목·날짜를 채울 수 없으면 추천값 전체를 쓴다.
 */
internal fun keepValidMapping(existing: DataSourceEntity, schema: DataSourceDto, suggested: MappingChoice?): MappingChoice? {
    val ids = schema.properties.values.map { it.id }.toSet()
    fun keep(id: String?) = id?.takeIf { it in ids }
    val title = keep(existing.titlePropId) ?: suggested?.titlePropId ?: return suggested
    val date = keep(existing.datePropId) ?: suggested?.datePropId ?: return suggested
    return MappingChoice(
        titlePropId = title,
        datePropId = date,
        donePropId = keep(existing.donePropId),
        colorPropId = keep(existing.colorPropId),
        sortPropId = keep(existing.sortPropId),
    )
}
