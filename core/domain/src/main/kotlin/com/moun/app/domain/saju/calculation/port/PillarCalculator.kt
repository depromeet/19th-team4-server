package com.moun.app.domain.saju.calculation.port

import com.moun.app.domain.saju.calculation.ganji.BirthInput
import com.moun.app.domain.saju.calculation.ganji.FourPillars

/**
 * 출생 정보로 사주팔자를 구한다.
 *
 * 구현(LLM, 온톨로지)은 앱 모듈에 두고 설정으로 하나만 등록한다. 구현이 바뀌어도 이 포트를 쓰는 코드는 그대로다.
 */
interface PillarCalculator {
    /** 어떤 구현과 버전으로 계산했는지. 결과와 함께 저장한다. 예: `llm:v1` */
    val engineId: String

    fun calculate(input: BirthInput): FourPillars
}
