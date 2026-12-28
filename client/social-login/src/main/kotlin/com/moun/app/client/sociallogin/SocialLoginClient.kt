package com.moun.app.client.sociallogin

interface SocialLoginClient {
    val provider: SocialProvider

    fun authenticate(credential: SocialCredential): SocialUser

    /** [credential]로 확인한 계정이 [providerUserId]일 때만 그 계정과 우리 앱의 연결을 해제한다 */
    fun unlink(credential: SocialCredential, providerUserId: String)
}
