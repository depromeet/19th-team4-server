package com.moun.app.domain.migrationprobe

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import org.springframework.data.jpa.repository.JpaRepository

/** 테스트 전용 Entity. 테이블은 테스트 스크립트 `V0_1__create_migration_probe.sql`이 만든다. */
@Entity
@Table(name = "migration_probe")
class MigrationProbe(
    @Column(nullable = false, length = 20)
    val name: String,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    val id: Long = 0
}

interface MigrationProbeRepository : JpaRepository<MigrationProbe, Long>
