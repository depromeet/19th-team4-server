package com.moun.app.domain.mission.error

import com.moun.app.support.error.ErrorCode
import com.moun.app.support.error.ErrorType

enum class MissionErrorCode(
    override val message: String,
    override val type: ErrorType,
) : ErrorCode {
    MISSION_NOT_FOUND("개운법을 찾을 수 없습니다.", ErrorType.NOT_FOUND),
    MISSION_NOT_TODAY("오늘의 개운법만 변경할 수 있습니다.", ErrorType.CONFLICT),
    MISSION_REDRAW_NOT_ALLOWED("개운법을 다시 뽑을 수 없습니다.", ErrorType.CONFLICT),
    MISSION_COMPLETE_NOT_ALLOWED("개운법을 실천 완료할 수 없습니다.", ErrorType.CONFLICT),
    MISSION_CATALOG_EMPTY("배정할 수 있는 개운법이 없습니다.", ErrorType.INTERNAL),
    ;

    override val code: String get() = name
}
