package com.moun.app.api.saju.profile.dto

import com.moun.app.api.saju.analysis.dto.SajuAnalysisRequest
import jakarta.validation.constraints.Pattern

class SajuClaimRequest(
    @field:Pattern(regexp = SajuAnalysisRequest.REQUEST_KEY_PATTERN)
    val requestKey: String,
)
