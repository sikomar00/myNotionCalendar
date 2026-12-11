package com.ysdoing.notioncal.core.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * 아직 노션에 보내지 않은 쓰기 1건(NS-04, PRD §10). 같은 페이지의 작업은 [createdAt]·[id] 순서로 보낸다.
 * [changes]·[baseValues]는 [com.ysdoing.notioncal.core.data.EventChange] JSON이다.
 */
@Entity(tableName = "outbox", indices = [Index("pageId"), Index("createdAt")])
data class OutboxEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pageId: String,
    val dataSourceId: String,
    /** "CREATE", "UPDATE", "TRASH", "CANCEL_CREATE"(OutboxOp) */
    val op: String,
    /** 보낼 값(바뀐 필드만). */
    val changes: String,
    /** 바꾸기 전 값(충돌 판정·400 되돌리기용, §8.5-6). TRASH는 지운 일정 전체. */
    val baseValues: String?,
    /** 마지막으로 받은 노션 last_edited_time(epoch ms). CREATE는 null. */
    val baseLastEdited: Long?,
    val createdAt: Long,
    val attempts: Int = 0,
    val nextAttemptAt: Long = 0,
    /** 마지막 실패 종류(NotionError 이름). 토큰·제목은 넣지 않는다(SEC-02). */
    val lastError: String? = null,
)

@Dao
interface OutboxDao {
    @Insert
    suspend fun insert(row: OutboxEntity): Long

    @Update
    suspend fun update(row: OutboxEntity)

    /** 쌓은 순서(id). 기기 시각(createdAt)으로 줄 세우면 시계를 되돌린 뒤의 바꿈이 앞선 바꿈보다 먼저 나가 노션에 옛 값이 남았다. */
    @Query("SELECT * FROM outbox ORDER BY id")
    suspend fun all(): List<OutboxEntity>

    @Query("SELECT * FROM outbox WHERE id = :id")
    suspend fun get(id: Long): OutboxEntity?

    /**
     * 보내기 직전에 시도를 센다: 응답을 못 받고 끊겨도(취소·중단) 노션이 이미 받았을 수 있어서다(SY-08 ②).
     * 행을 통째로 쓰지 않아, 보내는 사이 생성에 합쳐진 편집을 덮지 않는다(SY-08 ③).
     */
    @Query("UPDATE outbox SET attempts = attempts + 1 WHERE id = :id")
    suspend fun markAttempt(id: Long)

    /** 생성을 보내기 직전: 시도를 세고 보낸 내용([sent], EventChange JSON)을 남긴다. 끊긴 뒤 그 내용으로 만들어진 페이지를 찾고, 그 뒤 고친 것을 가른다. */
    @Query("UPDATE outbox SET attempts = attempts + 1, baseValues = :sent WHERE id = :id")
    suspend fun markSending(id: Long, sent: String)

    /** 생성 요청이 확실히 닿지 않았다(429·401): [markSending]이 센 시도 하나를 되돌린다. */
    @Query("UPDATE outbox SET attempts = MAX(attempts - 1, 0) WHERE id = :id")
    suspend fun unmarkSending(id: Long)

    @Query("UPDATE outbox SET lastError = :error WHERE id = :id")
    suspend fun markError(id: Long, error: String?)

    @Query("DELETE FROM outbox WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM outbox WHERE pageId = :pageId")
    suspend fun deleteForPage(pageId: String)

    @Query("UPDATE outbox SET pageId = :newId WHERE pageId = :oldId")
    suspend fun renamePage(oldId: String, newId: String)

    /** 아직 보내지 않은 작업이 있는 페이지(읽기 동기화가 건너뛴다). */
    @Query("SELECT DISTINCT pageId FROM outbox")
    suspend fun pageIds(): List<String>

    @Query("SELECT COUNT(*) FROM outbox WHERE pageId = :pageId")
    suspend fun countForPage(pageId: String): Int

    @Query("SELECT COUNT(*) FROM outbox")
    fun observeCount(): Flow<Int>
}

/** NS-05 충돌·반영 실패 기록. 화면 배너가 읽고, 사용자가 확인하면 seen = 1. */
@Entity(tableName = "conflicts", indices = [Index("seen")])
data class ConflictEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val pageId: String,
    val title: String,
    /** "TITLE", "DATE", "DONE", "SELECT", 또는 전체 작업이면 "PAGE". */
    val field: String,
    val localValue: String?,
    val remoteValue: String?,
    /** "CONFLICT"(노션 값 우선), "REMOTE_DELETED"(노션에서 삭제됨), "REJECTED"(노션이 거부해 되돌림) */
    val kind: String,
    val at: Long,
    val seen: Boolean = false,
)

@Dao
interface ConflictDao {
    @Insert
    suspend fun insert(row: ConflictEntity)

    @Query("SELECT * FROM conflicts WHERE seen = 0 ORDER BY at DESC")
    fun observeUnseen(): Flow<List<ConflictEntity>>

    @Query("SELECT * FROM conflicts ORDER BY at DESC")
    suspend fun all(): List<ConflictEntity>

    @Query("UPDATE conflicts SET seen = 1 WHERE seen = 0 AND kind != 'CREATE_UNCERTAIN'")
    suspend fun markAllSeen()

    @Query("UPDATE conflicts SET seen = 1 WHERE id = :id")
    suspend fun markSeen(id: Long)

    @Query("DELETE FROM conflicts")
    suspend fun deleteAll()
}
