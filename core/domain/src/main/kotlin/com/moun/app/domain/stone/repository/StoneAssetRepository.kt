package com.moun.app.domain.stone.repository

import com.moun.app.domain.stone.entity.StoneAsset
import org.springframework.data.jpa.repository.JpaRepository

interface StoneAssetRepository : JpaRepository<StoneAsset, Long>
