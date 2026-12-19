package com.moun.app.domain

/**
 * 마이그레이션이 채우는 기준 데이터 테이블. 테스트가 끝나고 DB를 비울 때 남긴다.
 *
 * ```
 * DatabaseCleaner(dataSource, ReferenceTables.NAMES).clean()
 * ```
 */
object ReferenceTables {
    /** 돌 이미지 목록. 비우면 돌을 만들 때 번호를 고르지 못하고, 번호가 있는 돌은 외래 키 때문에 저장되지 않는다 */
    val NAMES: Set<String> = setOf("stone_asset")
}
