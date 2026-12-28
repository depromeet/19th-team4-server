package com.moun.app.domain.stone.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated

/** 천간 이미지와 일반 이미지는 같은 번호를 쓸 수 있다. */
@Embeddable
data class StoneImage(
    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", length = 20)
    val type: StoneType,
    @Column(name = "asset_no")
    val number: Int,
) {
    init {
        require(number >= 1)
    }
}
