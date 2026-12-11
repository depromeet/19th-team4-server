package com.moun.app.domain.saju.input

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calendar.KoreanLunarCalendar
import com.moun.app.domain.saju.calendar.LunarDate
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalTime

/**
 * 사주를 보려고 입력한 정보. 분석할 때 그대로 저장하고, 가져갈 때 사주 정보로 옮긴다.
 *
 * 만들 때 날짜가 실제로 있는지 검사한다(양력 2월 30일, 음력 작은달의 30일, 그해에 없는 윤달은 거절).
 * 검사 실패 메시지에는 입력값(이름, 날짜)을 넣지 않는다.
 * 오늘보다 뒤인지는 시계가 필요해서 부르는 쪽이 검사한다.
 *
 * @property leapMonth 음력 윤달이면 true. 양력이면 늘 false다
 * @property birthTime 태어난 시각(한국 시간). 모르면 null
 */
data class SajuInput(
    val name: String,
    val gender: Gender,
    val birthDate: BirthDate,
    val calendarType: CalendarType,
    val leapMonth: Boolean,
    val birthTime: LocalTime?,
) {
    /** 사주 계산에 넣는 양력 생일 */
    val solarBirthDate: LocalDate

    init {
        require(NAME_PATTERN.matches(name)) { "이름은 한글(완성형)과 영문만 쓰고, 공백은 단어 사이에 하나씩만 둘 수 있습니다" }
        require(name.length <= NAME_MAX_LENGTH) { "이름은 ${NAME_MAX_LENGTH}자 이하입니다" }
        require(calendarType == CalendarType.LUNAR || !leapMonth) { "윤달은 음력일 때만 고를 수 있습니다" }
        require(birthDate.year >= MIN_YEAR) { "생년은 ${MIN_YEAR}년부터입니다" }
        solarBirthDate = when (calendarType) {
            CalendarType.SOLAR -> try {
                LocalDate.of(birthDate.year, birthDate.month, birthDate.day)
            } catch (e: DateTimeException) {
                throw IllegalArgumentException("없는 양력 날짜입니다")
            }
            // 음력 변환 예외 메시지에는 날짜가 들어 있어 로그에 남지 않게 바꾼다
            CalendarType.LUNAR -> try {
                KoreanLunarCalendar.toSolar(LunarDate(birthDate.year, birthDate.month, birthDate.day, leapMonth))
            } catch (e: IllegalArgumentException) {
                throw IllegalArgumentException("없는 음력 날짜입니다")
            }
        }
    }

    /** 사주 계산에 넣는 입력. 계산에는 양력 날짜와 시각만 쓰이고 이름, 성별은 쓰이지 않는다 */
    fun toBirthInput(): BirthInput = BirthInput(solarBirthDate, birthTime)

    // 이름과 생년월일이 로그에 남지 않게 한다
    override fun toString(): String = "SajuInput(calendarType=$calendarType, hasBirthTime=${birthTime != null})"

    companion object {
        const val NAME_MAX_LENGTH = 10

        /** 한글 완성형과 영문으로 된 단어를 공백 하나로 잇는다. 숫자, 특수문자, 이모지, 자음·모음만 있는 글자는 받지 않는다 */
        private val NAME_PATTERN = Regex("""[가-힣A-Za-z]+( [가-힣A-Za-z]+)*""")

        /** 음력 데이터가 1900년부터 있어 양력도 같은 해부터 받는다 */
        const val MIN_YEAR = KoreanLunarCalendar.MIN_YEAR
    }
}
