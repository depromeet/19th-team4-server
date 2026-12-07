package com.saju.app.support.testsupport.arch

import com.saju.app.fixtureentity.member.MemberProfile
import com.saju.app.fixtureentity.wish.WishLog
import com.tngtech.archunit.core.importer.ClassFileImporter
import org.junit.jupiter.api.Test
import kotlin.test.assertContains
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse

class EntityRulesTest {
    private val contexts = setOf("member", "wish")

    @Test
    fun `E1 다른 컨텍스트의 Entity를 연관관계로 참조하면 실패한다`() {
        val classes = ClassFileImporter().importPackages("com.saju.app.fixtureentity")

        val error = assertFailsWith<AssertionError> { EntityRules.check(classes, contexts) }
        val message = error.message.orEmpty()

        // @ManyToOne
        assertContains(message, "Wish.member")
        // @OneToMany List<Wish>: 제네릭 타입 인자도 잡는다
        assertContains(message, "Member.wishes")
        // 부모 클래스(@MappedSuperclass)에서 물려받은 연관관계도 잡는다
        assertContains(message, "WishItem: com.saju.app.fixtureentity.wish.WishBase.owner")
        // 같은 컨텍스트 안의 연관관계는 허용한다
        assertFalse("Member.profile" in message)
    }

    @Test
    fun `ID로만 참조하면 통과한다`() {
        val classes = ClassFileImporter().importClasses(WishLog::class.java, MemberProfile::class.java)

        EntityRules.check(classes, contexts)
    }
}
