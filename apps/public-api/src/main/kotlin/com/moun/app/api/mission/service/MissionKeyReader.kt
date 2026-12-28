package com.moun.app.api.mission.service

import com.moun.app.api.fortune.service.DailyFortuneService
import com.moun.app.api.mission.config.MissionProperties
import org.springframework.stereotype.Component
import java.time.LocalDate
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

@Component
class MissionKeyReader(private val properties: MissionProperties, private val fortunes: DailyFortuneService) {
    fun readTone(memberId: Long, date: LocalDate): String? {
        if (properties.keySource == "stub") return if (date.toEpochDay() % 2 == 0L) "ACTIVE" else "CALM"
        val task = FutureTask { fortunes.getOrCreate(memberId, date).analysis?.dayTendency }
        Thread.startVirtualThread(task)
        val tendency = try {
            task.get(properties.keyTimeout.toMillis(), TimeUnit.MILLISECONDS)
        } catch (_: TimeoutException) {
            task.cancel(true)
            return null
        } catch (_: ExecutionException) {
            return null
        }
        return when (tendency) {
            "active" -> "ACTIVE"
            "calm" -> "CALM"
            else -> null
        }
    }
}
