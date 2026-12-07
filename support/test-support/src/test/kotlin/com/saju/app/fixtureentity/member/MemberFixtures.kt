// EntityRules 검증용 fixture. 컨텍스트를 넘는 JPA 연관관계를 일부러 만든다.
package com.saju.app.fixtureentity.member

import com.saju.app.fixtureentity.wish.Wish
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.OneToOne

@Entity
class Member(
    @Id val id: Long = 0,
    // 같은 컨텍스트 안의 연관관계는 허용한다.
    @OneToOne val profile: MemberProfile? = null,
    // E1 위반: 제네릭 타입 인자로 다른 컨텍스트의 Entity를 참조한다.
    @OneToMany val wishes: List<Wish> = emptyList(),
)

@Entity
class MemberProfile(
    @Id val id: Long = 0,
)
