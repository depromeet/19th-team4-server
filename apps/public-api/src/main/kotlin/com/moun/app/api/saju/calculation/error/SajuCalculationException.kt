package com.moun.app.api.saju.calculation.error

/**
 * 계산 결과를 쓸 수 없어 계산이 실패했다. 다시 불러도 검사를 통과하지 못한 경우다.
 * 메시지에는 무엇을 계산했는지와 실패 이유만 담고 생년월일은 담지 않는다.
 */
class SajuCalculationException(purpose: String, reason: String) :
    RuntimeException("사주 계산 실패: purpose=$purpose, reason=$reason")
