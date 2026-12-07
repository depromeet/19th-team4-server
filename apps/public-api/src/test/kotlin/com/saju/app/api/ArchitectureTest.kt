package com.saju.app.api

import com.saju.app.domain.AppContext
import com.saju.app.support.testsupport.arch.ContextRules
import com.saju.app.support.testsupport.arch.EntityRules
import com.saju.app.support.testsupport.arch.LayerRules
import com.tngtech.archunit.core.domain.JavaClasses
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import org.junit.jupiter.api.Test

/**
 * 앱 런타임 클래스패스(앱 + core + infra + client + support)를 한 번에 가져와 아키텍처 규칙을 검사한다.
 */
class ArchitectureTest {

    private val classes: JavaClasses = ClassFileImporter()
        .withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages("com.saju.app")

    @Test
    fun `레이어 규칙을 지킨다`() {
        LayerRules.check(classes)
    }

    @Test
    fun `컨텍스트 의존 허용 목록을 지킨다`() {
        ContextRules.check(classes, AppContext.allowed)
    }

    @Test
    fun `엔티티는 다른 컨텍스트 엔티티를 연관관계로 참조하지 않는다`() {
        EntityRules.check(classes, AppContext.allowed.keys)
    }
}
