// EntityRules 검증용 fixture.
package com.moun.app.fixtureentity.wish

import com.moun.app.fixtureentity.member.Member
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.ManyToOne
import jakarta.persistence.MappedSuperclass

// E1 위반: 다른 컨텍스트의 Entity를 @ManyToOne으로 참조한다.
@Entity
class Wish(
    @Id val id: Long = 0,
    @ManyToOne val member: Member? = null,
)

// 규칙을 지키는 Entity: 다른 컨텍스트의 Entity를 ID로만 참조한다.
@Entity
class WishLog(
    @Id val id: Long = 0,
    val memberId: Long = 0,
)

// E1 위반: 부모 클래스에 선언된 연관관계로 다른 컨텍스트의 Entity를 참조한다.
@MappedSuperclass
abstract class WishBase(
    @ManyToOne val owner: Member? = null,
)

@Entity
class WishItem(
    @Id val id: Long = 0,
) : WishBase()
