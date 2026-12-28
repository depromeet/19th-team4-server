package com.moun.app.api.fortune.generatedtext

/**
 * 지금 쓰는 금지어 목록을 주는 창구. 검사기와 지시문은 쓸 때마다 [current]로 목록을 받으므로,
 * 목록이 실행 중에 바뀌어도(예: DB에 둔 목록) 검사기와 지시문을 고치지 않고 새 목록을 따른다.
 */
fun interface ProhibitedTermPolicyProvider {
    fun current(): ProhibitedTermPolicy
}
