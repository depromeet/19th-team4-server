package com.moun.app.api.fortune.writer

import java.time.LocalDate

interface WishLinkTextSource {
    /** 맡기기. 글 쓰기를 시작하고 기다리지 않는다. */
    fun prepare(request: WishLinkRequest)

    /** 얻기. 글이 있으면 바로 답하고 없으면 포트가 정한 한도까지 기다린다. 예외를 던지지 않는다. */
    fun find(request: WishLinkRequest): WishLinkResult

    /** 풀 알림. 풀 적재가 끝났다고 알리고 기다리지 않는다. */
    fun poolLoaded()
}

data class WishLinkRequest(
    val memberId: Long,
    val date: LocalDate,
    val drawNo: Int,
    val wishId: Long,
    val wishContent: String,
    val missionCode: String,
    val mission: MissionWritingBlock,
)

data class MissionWritingBlock(
    val title: String,
    val description: String,
    val means: String,
    val element: String,
    val writerHint: String?,
)

sealed interface WishLinkResult {
    data class Ready(val text: String) : WishLinkResult
    data object Preparing : WishLinkResult
    data object Failed : WishLinkResult
    data object None : WishLinkResult
}
