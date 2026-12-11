package com.moun.app.api.composition.dto

import com.moun.app.api.saju.profile.service.SajuProfileView
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.Gender

data class MyPageResponse(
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
    val gemstoneName: String?,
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
