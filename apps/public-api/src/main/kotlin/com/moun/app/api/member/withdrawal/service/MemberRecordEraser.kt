package com.moun.app.api.member.withdrawal.service

import com.moun.app.domain.fortune.repository.DailyFortuneRepository
import com.moun.app.domain.mission.repository.DailyMissionRepository
import com.moun.app.domain.mission.repository.MissionRecordRepository
import com.moun.app.domain.saju.repository.SajuAnalysisRepository
import com.moun.app.domain.saju.repository.SajuProfileRepository
import com.moun.app.domain.stone.repository.StoneRepository
import com.moun.app.domain.wish.repository.WishRepository
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/** 회원별 기록을 저장하는 테이블을 추가하면 여기에도 추가한다 */
@Component
class MemberRecordEraser(
    private val missionRecordRepository: MissionRecordRepository,
    private val dailyMissionRepository: DailyMissionRepository,
    private val stoneRepository: StoneRepository,
    private val wishRepository: WishRepository,
    private val sajuAnalysisRepository: SajuAnalysisRepository,
    private val sajuProfileRepository: SajuProfileRepository,
    private val dailyFortuneRepository: DailyFortuneRepository,
) {
    @Transactional
    fun erase(memberId: Long) {
        // 실천 기록은 개운법으로만 회원을 알 수 있어 개운법보다 먼저 지운다
        missionRecordRepository.deleteByMemberId(memberId)
        dailyMissionRepository.deleteByMemberId(memberId)
        stoneRepository.deleteByMemberId(memberId)
        wishRepository.deleteByMemberId(memberId)
        sajuAnalysisRepository.deleteByMemberId(memberId)
        sajuProfileRepository.deleteByMemberId(memberId)
        dailyFortuneRepository.deleteByMemberId(memberId)
    }
}
