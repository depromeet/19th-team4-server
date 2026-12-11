package com.moun.app.domain.saju.input

/**
 * 요즘 가장 마음 쓰이는 분야. 풀이의 고민 분야 카드를 이 분야 중심으로 쓴다. 건너뛰면 null이다.
 *
 * @property label 풀이 프롬프트에 넣는 이름. 화면 문구는 프론트가 따로 가진다
 */
enum class ConcernCategory(val label: String) {
    LOVE("연애·인연"),
    CAREER("직장·취업"),
    WEALTH("재물"),
    STUDY("학업·시험"),
    HEALTH("건강"),
    RELATIONSHIP("관계"),
}
