// ContextRules 검증용 fixture. member와 달리 wish에 의존해도 된다.
package com.moun.app.fixturecontext.member.withdrawal

import com.moun.app.fixturecontext.wish.Wish

class Withdrawal(val memberId: Long)

class WithdrawalWishEraser {
    fun erase(wish: Wish): Long = wish.memberId
}
