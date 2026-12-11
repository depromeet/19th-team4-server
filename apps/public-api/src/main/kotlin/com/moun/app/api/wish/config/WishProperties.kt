package com.moun.app.api.wish.config

import org.springframework.boot.context.properties.ConfigurationProperties

@ConfigurationProperties("wish")
data class WishProperties(
    val contentMaxLength: Int = 18,
) {
    init {
        require(contentMaxLength in 1..16_383) { "wish.content-max-length must fit in a MySQL TEXT column" }
    }
}
