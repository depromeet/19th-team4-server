package com.moun.app.domain.stone.repository

import com.moun.app.domain.stone.entity.StoneMilestone
import org.springframework.data.jpa.repository.JpaRepository

interface StoneMilestoneRepository : JpaRepository<StoneMilestone, Long>
