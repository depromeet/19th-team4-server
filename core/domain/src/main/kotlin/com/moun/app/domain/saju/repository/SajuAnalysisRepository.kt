package com.moun.app.domain.saju.repository

import com.moun.app.domain.saju.entity.ResultFormat
import com.moun.app.domain.saju.entity.SajuAnalysis
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDateTime

/**
 * 상태를 바꾸는 메서드는 모두 조건부 UPDATE이고 바뀐 행 수를 돌려준다. 0이면 조건이 맞지 않아 아무것도 바꾸지 않은 것이다.
 */
interface SajuAnalysisRepository : JpaRepository<SajuAnalysis, Long> {
    fun findByRequestKey(requestKey: String): SajuAnalysis?

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM SajuAnalysis a WHERE a.requestKey = :requestKey")
    fun findByRequestKeyForUpdate(requestKey: String): SajuAnalysis?

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        "UPDATE SajuAnalysis a SET a.memberId = :memberId, a.updatedAt = :now " +
            "WHERE a.id = :id AND a.memberId IS NULL AND a.status = $COMPLETED",
    )
    fun claim(id: Long, memberId: Long, now: LocalDateTime): Int

    /**
     * 실패했거나, [staleBefore] 전에 시작해 아직 PENDING인 분석을 다시 시작한다.
     * 동시에 불러도 한 번만 1을 돌려주므로, 1을 받은 쪽만 실행하면 된다.
     */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        RESTART + "a.requestKey = :requestKey AND a.memberId IS NULL" + RESTARTABLE,
    )
    fun restart(requestKey: String, now: LocalDateTime, staleBefore: LocalDateTime): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(RESTART + "a.id = :id AND a.memberId = :memberId" + RESTARTABLE)
    fun restartOwned(id: Long, memberId: Long, now: LocalDateTime, staleBefore: LocalDateTime): Int

    /** [attempt]번째 실행이 아직 최신이고 PENDING이면 결과와 그 모양([format])을 저장하고 끝낸다 */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        "UPDATE SajuAnalysis a " +
            "SET a.status = $COMPLETED, a.result = :result, a.resultFormat = :format, a.completedAt = :now, a.updatedAt = :now " +
            "WHERE a.id = :id AND a.attempt = :attempt AND a.status = $PENDING",
    )
    fun complete(id: Long, attempt: Int, result: String, now: LocalDateTime, format: ResultFormat = ResultFormat.LLM_V1): Int

    /** [attempt]번째 실행이 아직 최신이고 PENDING이면 실패로 둔다 */
    @Transactional
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query(
        "UPDATE SajuAnalysis a " +
            "SET a.status = $FAILED, a.completedAt = :now, a.updatedAt = :now " +
            "WHERE a.id = :id AND a.attempt = :attempt AND a.status = $PENDING",
    )
    fun fail(id: Long, attempt: Int, now: LocalDateTime): Int

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("DELETE FROM SajuAnalysis a WHERE a.memberId = :memberId")
    fun deleteByMemberId(memberId: Long): Int

    private companion object {
        const val STATUS = "com.moun.app.domain.saju.entity.AnalysisStatus"
        const val PENDING = "$STATUS.PENDING"
        const val COMPLETED = "$STATUS.COMPLETED"
        const val FAILED = "$STATUS.FAILED"
        const val RESTART = "UPDATE SajuAnalysis a " +
            "SET a.status = $PENDING, a.attempt = a.attempt + 1, a.result = NULL, " +
            "a.startedAt = :now, a.completedAt = NULL, a.updatedAt = :now WHERE "
        const val RESTARTABLE = " AND (a.status = $FAILED OR (a.status = $PENDING AND a.startedAt < :staleBefore))"
    }
}
