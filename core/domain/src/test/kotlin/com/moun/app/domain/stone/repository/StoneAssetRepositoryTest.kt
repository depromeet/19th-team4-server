package com.moun.app.domain.stone.repository

import com.moun.app.domain.saju.calculation.ganji.HeavenlyStem
import com.moun.app.domain.stone.entity.Stone
import com.moun.app.domain.stone.entity.StoneType
import com.moun.app.support.testsupport.db.MySqlTestContainer
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.testcontainers.context.ImportTestcontainers
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.test.context.jdbc.Sql
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ImportTestcontainers(MySqlTestContainer::class)
@Sql(statements = ["INSERT INTO member (id, created_at, updated_at) VALUES (10, NOW(), NOW())"])
class StoneAssetRepositoryTest {
    @Autowired
    lateinit var repository: StoneAssetRepository

    @Autowired
    lateinit var stoneRepository: StoneRepository

    @Test
    fun `미션돌 이미지는 1번부터 107번까지 v1 경로에 있다`() {
        val missions = repository.findAll().filter { it.type == StoneType.MISSION }.sortedBy { it.assetNo }

        assertEquals((1..107).toList(), missions.map { it.assetNo })
        assertEquals((1..107).map { "stones/mission/v1/$it.webp" }, missions.map { it.imagePath })
        assertTrue(missions.all { it.dayStem == null && it.isPickable })
    }

    @Test
    fun `주춧돌 이미지는 천간 순서대로 일간마다 10장씩 번호가 이어진다`() {
        val foundations = repository.findAll().filter { it.type == StoneType.FOUNDATION }.sortedBy { it.assetNo }

        assertEquals((1..100).toList(), foundations.map { it.assetNo })
        assertEquals(HeavenlyStem.entries.flatMap { stem -> List(10) { stem.name } }, foundations.map { it.dayStem })
        assertEquals((1..100).map { "stones/foundation/v1/$it.webp" }, foundations.map { it.imagePath })
        assertTrue(foundations.all { it.isPickable })
    }

    @Test
    fun `목록에 없는 번호를 받은 돌은 저장되지 않는다`() {
        assertFailsWith<DataIntegrityViolationException> {
            stoneRepository.saveAndFlush(Stone.mission(1L, 1L, 10L, "FIRE", 108, DAY, NOW))
        }
    }

    @Test
    fun `번호가 없는 돌은 목록과 상관없이 저장된다`() {
        stoneRepository.saveAndFlush(Stone.foundation(1L, 10L, "WOOD", null, DAY, NOW))
        stoneRepository.saveAndFlush(Stone.mission(1L, 1L, 10L, "FIRE", null, DAY, NOW))
    }

    private companion object {
        val DAY: LocalDate = LocalDate.of(2026, 12, 20)
        val NOW: LocalDateTime = LocalDateTime.of(2026, 12, 20, 9, 0)
    }
}
