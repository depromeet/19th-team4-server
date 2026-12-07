// ContextRules 검증용 fixture. 허용 목록은 wish → member만 허용한다.
package com.saju.app.fixturecontext.member

import com.saju.app.fixturecontext.wish.Wish

class Member(val id: Long)

// C1 위반: member는 아무 컨텍스트에도 의존할 수 없다.
class MemberWishReader {
    fun read(wish: Wish): Long = wish.memberId
}
