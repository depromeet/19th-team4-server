// ContextRules 검증용 fixture. wish는 member에 의존해도 된다.
package com.moun.app.fixturecontext.wish

import com.moun.app.fixturecontext.member.Member

class Wish(val memberId: Long)

class WishOwnerReader {
    fun owner(member: Member): Long = member.id
}
