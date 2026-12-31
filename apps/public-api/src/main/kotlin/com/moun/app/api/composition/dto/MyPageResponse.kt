package com.moun.app.api.composition.dto

import com.moun.app.api.saju.profile.service.SajuProfileView
import com.moun.app.client.sociallogin.SocialProvider
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.Gender
import io.swagger.v3.oas.annotations.media.Schema

data class MyPageResponse(
    @field:Schema(description = "가입한 소셜 로그인 벤더. 로그인과 회원 탈퇴 요청의 provider에 쓰는 값과 같다")
    val provider: SocialProvider,
    val saju: MyPageSajuResponse?,
    val stackedStoneCount: Long,
    val fulfilledWishCount: Long,
    val longestStreakDays: Int,
)

data class MyPageSajuResponse(
    val name: String,
    val gender: Gender,
    val birthDate: String,
    val calendarType: CalendarType,
    val leapMonth: Boolean,
    val birthTime: String?,
    @field:Schema(description = "원석 이름. 결과 화면의 gem.title과 같고 원석을 정하지 못했으면 null", nullable = true)
    val gemstoneName: String?,
    @field:Schema(description = "원석 한 줄 요약. 결과 화면의 gem.summary와 같다", nullable = true)
    val gemstoneSummary: String?,
) {
    companion object {
        fun of(profile: SajuProfileView): MyPageSajuResponse = MyPageSajuResponse(
            name = profile.name,
            gender = profile.gender,
            birthDate = profile.birthDate,
            calendarType = profile.calendarType,
            leapMonth = profile.leapMonth,
            birthTime = profile.birthTime,
            gemstoneName = profile.gemstoneName,
            gemstoneSummary = profile.gemstoneSummary,
        )
    }
}
