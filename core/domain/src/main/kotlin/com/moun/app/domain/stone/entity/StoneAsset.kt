package com.moun.app.domain.stone.entity

import com.moun.app.domain.common.entity.BaseTimeEntity
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id

/**
 * 돌 이미지 목록의 한 줄. 에셋 번호와 에셋 버킷 안의 이미지 경로를 짝짓는다. 목록은 마이그레이션으로 채우고 바꾼다.
 *
 * @property assetNo 종류 안에서의 번호(1부터). 미션돌과 주춧돌은 번호가 따로다
 * @property dayStem 주춧돌 이미지의 일간(천간 이름, 예: `GAP`). 미션돌은 null
 * @property imagePath 이미지 경로(예: `stones/mission/v1/47.webp`). 주소(도메인)는 설정에 두고 여기에는 경로만 둔다
 * @property isPickable 새 돌에 이 번호를 고를 수 있는지. 꺼도 이미 이 번호를 받은 돌은 같은 이미지를 보여 준다(숨김이나 삭제가 아니다)
 */
@Entity
class StoneAsset(
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    val type: StoneType,
    val assetNo: Int,
    @Column(length = 20)
    val dayStem: String?,
    val imagePath: String,
    val isPickable: Boolean,
) : BaseTimeEntity() {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0

    init {
        require(assetNo >= 1)
        require((type == StoneType.FOUNDATION) == (dayStem != null))
    }
}
