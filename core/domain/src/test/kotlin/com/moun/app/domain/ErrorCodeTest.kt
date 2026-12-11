package com.moun.app.domain

import com.moun.app.domain.auth.error.AuthErrorCode
import com.moun.app.domain.saju.error.SajuErrorCode
import com.moun.app.support.error.CommonErrorCode
import com.moun.app.support.error.ErrorCode
import com.tngtech.archunit.core.importer.ClassFileImporter
import com.tngtech.archunit.core.importer.ImportOption
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * 공통 코드를 뺀 에러 코드는 모두 core:domain에 두므로, 이 모듈에서 저장소 전체 에러 코드의 이름 규칙을 검사한다.
 */
class ErrorCodeTest {
    private val codesByEnum: Map<Class<*>, List<ErrorCode>> = ClassFileImporter()
        .withImportOption(ImportOption.DoNotIncludeTests())
        .importPackages("com.moun.app")
        .filter { it.isEnum && it.isAssignableTo(ErrorCode::class.java) }
        .map { it.reflect() }
        .associateWith { enum -> enum.enumConstants.map { it as ErrorCode } }

    @Test
    fun `검사할 에러 코드 enum을 찾는다`() {
        assertTrue(CommonErrorCode::class.java in codesByEnum, "찾은 enum: ${codesByEnum.keys}")
        assertTrue(AuthErrorCode::class.java in codesByEnum, "찾은 enum: ${codesByEnum.keys}")
        assertTrue(SajuErrorCode::class.java in codesByEnum, "찾은 enum: ${codesByEnum.keys}")
    }

    @Test
    fun `코드는 enum 상수 이름과 같다`() {
        codesByEnum.values.flatten().forEach { assertEquals((it as Enum<*>).name, it.code) }
    }

    @Test
    fun `코드는 저장소 전체에서 겹치지 않는다`() {
        val duplicated = codesByEnum.values.flatten().groupBy { it.code }.filterValues { it.size > 1 }.keys

        assertTrue(duplicated.isEmpty(), "겹치는 코드: $duplicated")
    }

    @Test
    fun `코드는 접두어가 가장 길게 맞는 enum에 있다`() {
        val prefixes = (codesByEnum.keys - CommonErrorCode::class.java).associateWith(::prefixOf)

        codesByEnum.forEach { (enum, codes) ->
            codes.forEach { code ->
                val owner = prefixes.filterValues { code.code.startsWith(it) }.maxByOrNull { it.value.length }?.key
                val expected = enum.takeIf { it != CommonErrorCode::class.java }
                assertEquals(expected, owner, "${code.code}가 ${enum.simpleName}에 있다")
            }
        }
    }

    private fun prefixOf(enum: Class<*>): String =
        enum.simpleName.removeSuffix("ErrorCode").replace(Regex("([a-z0-9])([A-Z])"), "$1_$2").uppercase() + "_"
}
