// EntityRules 검증용 fixture.
package com.saju.app.fixtureentity.wish

import com.saju.app.fixtureentity.member.Member
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.ManyToOne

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
