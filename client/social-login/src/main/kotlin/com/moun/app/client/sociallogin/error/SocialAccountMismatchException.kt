package com.moun.app.client.sociallogin.error

import com.moun.app.client.sociallogin.SocialProvider

class SocialAccountMismatchException(
    val provider: SocialProvider,
) : RuntimeException("$provider 인가 코드의 계정이 연결을 해제할 계정과 다름")
