// ContextRules 검증용 fixture. wish는 member에 의존해도 된다.
package com.moun.app.fixturecontext.wish

import com.moun.app.fixturecontext.member.Member
import com.moun.app.fixturecontext.member.withdrawal.Withdrawal

class Wish(val memberId: Long)

class WishOwnerReader {
    fun owner(member: Member): Long = member.id
}

// C1 위반: member.withdrawal을 허용 목록에 따로 적으면 member만 허용된 wish는 의존할 수 없다.
class WishWithdrawalReader {
    fun read(withdrawal: Withdrawal): Long = withdrawal.memberId
}
