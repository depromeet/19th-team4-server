package com.moun.app.domain

import com.moun.app.support.testsupport.arch.ContextRules
import org.junit.jupiter.api.Test

class AppContextTest {
    @Test
    fun `컨텍스트 허용 목록에 순환이 없다`() {
        ContextRules.checkAllowedList(AppContext.allowed)
    }
}
