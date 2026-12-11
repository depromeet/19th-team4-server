package com.moun.app.api.saju.analysis.dto

import com.moun.app.domain.saju.input.BirthDate
import com.moun.app.domain.saju.input.CalendarType
import com.moun.app.domain.saju.input.ConcernCategory
import com.moun.app.domain.saju.input.Gender
import com.moun.app.domain.saju.input.SajuInput
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.DomainException
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import java.time.LocalTime

/**
 * 형식(필수 값, UUID, 날짜 모양)은 Bean Validation으로, 날짜가 실제로 있는지와 이름 길이는 [SajuInput]이 검사한다.
 */
class SajuAnalysisRequest(
    @field:Schema(description = "프론트가 만든 UUID. 같은 요청을 다시 보낼 때 같은 값을 쓴다", example = "3f2b6a1e-8c4d-4b7a-9e2f-1a2b3c4d5e6f")
    @field:Pattern(regexp = REQUEST_KEY_PATTERN)
    val requestKey: String,
    @field:Schema(description = "앞뒤 공백을 빼고 1~10자. 한글(완성형)과 영문만, 공백은 단어 사이에 하나씩", example = "김하늘")
    @field:NotBlank
    val name: String,
    val gender: Gender,
    @field:Schema(description = "yyyy-MM-dd. 음력이면 음력 날짜 그대로 보낸다(예: 음력 2월 30일)", example = "2001-01-18")
    @field:Pattern(regexp = """\d{4}-\d{2}-\d{2}""")
    val birthDate: String,
    val calendarType: CalendarType,
    @field:Schema(description = "음력 윤달이면 true. 양력이면 false여야 한다", defaultValue = "false")
    val leapMonth: Boolean = false,
    @field:Schema(description = "HH:mm. 모르면 null", type = "string", example = "21:05", nullable = true)
    val birthTime: LocalTime? = null,
    @field:Schema(description = "고민 분야. 여섯 분야 중 하나를 선택", requiredMode = Schema.RequiredMode.REQUIRED)
    val concernCategory: ConcernCategory,
) {
    fun toInput(): SajuInput =
        try {
            SajuInput(name.trim(), gender, BirthDate.parse(birthDate), calendarType, leapMonth, birthTime)
        } catch (e: IllegalArgumentException) {
            // SajuInput의 검사 메시지에는 입력값이 없어 로그에 남겨도 된다
            throw DomainException(CommonErrorCode.INVALID_INPUT, "사주 입력 검사 실패: ${e.message}")
        }

    companion object {
        const val REQUEST_KEY_PATTERN = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$"
    }
}
