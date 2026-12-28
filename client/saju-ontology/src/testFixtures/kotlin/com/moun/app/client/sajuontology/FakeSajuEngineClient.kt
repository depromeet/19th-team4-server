package com.moun.app.client.sajuontology

/** 앱 시험용 가짜 엔진 클라이언트. 받은 요청을 적어 두고 정해 둔 응답이나 예외를 돌려준다 */
class FakeSajuEngineClient(
    val onReport: (EngineReportRequest) -> EngineReport = { error("결과 리포트를 부르지 않는다") },
    val onToday: (EngineTodayRequest) -> EngineToday = { error("오늘을 부르지 않는다") },
) : SajuEngineClient {
    val reports = mutableListOf<EngineReportRequest>()
    val todays = mutableListOf<EngineTodayRequest>()

    override fun report(request: EngineReportRequest): EngineReport {
        reports += request
        return onReport(request)
    }

    override fun today(request: EngineTodayRequest): EngineToday {
        todays += request
        return onToday(request)
    }
}
