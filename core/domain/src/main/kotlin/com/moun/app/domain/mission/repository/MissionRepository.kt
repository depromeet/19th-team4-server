package com.moun.app.domain.mission.repository

import com.moun.app.domain.mission.entity.Mission
import org.springframework.data.jpa.repository.JpaRepository

interface MissionRepository : JpaRepository<Mission, Long>
