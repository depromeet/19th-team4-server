// LayerRules 검증용 fixture. 레이어 규칙을 일부러 지키거나 어긴 클래스다.
package com.saju.app.fixturelayer.member

import jakarta.persistence.Entity
import jakarta.persistence.Id
import org.springframework.data.repository.Repository
import org.springframework.stereotype.Controller
import org.springframework.stereotype.Service
import org.springframework.web.bind.annotation.RestController

@Entity
class Member(
    @Id val id: Long = 0,
)

interface MemberRepository : Repository<Member, Long>

data class MemberResponse(val id: Long)

// 규칙을 지키는 Controller와 Service
@Service
class MemberService(
    private val memberRepository: MemberRepository,
) {
    fun find(): MemberResponse = MemberResponse(Member().id)
}

@RestController
class MemberController(
    private val memberService: MemberService,
) {
    fun find(): MemberResponse = memberService.find()
}

// L1 위반: Controller가 Repository에 의존한다. @Controller를 직접 붙인 경우.
@Controller
class RepositoryCallingController(
    private val memberRepository: MemberRepository,
)

// L2 위반: Controller가 Entity를 반환한다.
@RestController
class EntityReturningController {
    fun find(): Member = Member()
}

// L3 위반: Service가 Controller를 참조한다.
@Service
class ControllerCallingService(
    private val memberController: MemberController,
)
