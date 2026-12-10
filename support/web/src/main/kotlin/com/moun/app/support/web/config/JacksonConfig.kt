package com.moun.app.support.web.config

import org.springframework.boot.jackson.autoconfigure.JsonMapperBuilderCustomizer
import tools.jackson.core.JsonGenerator
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.SerializationContext
import tools.jackson.databind.module.SimpleModule
import tools.jackson.databind.ser.std.StdSerializer
import java.time.Instant
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * 모든 API에 같은 JSON 형식을 적용한다.
 *
 * - 시점(`Instant`, `OffsetDateTime`)은 한국 시간 오프셋을 붙인다. `2026-12-10T09:00:00+09:00`
 * - `LocalTime`은 분까지만 쓴다. `09:00`. 요청은 `HH:mm`, `HH:mm:ss` 모두 받는다
 * - `LocalDate`는 ISO 날짜, enum은 이름, `null`은 그대로 보낸다 (Jackson 3 기본값)
 * - 모르는 필드는 무시한다
 */
object JacksonConfig {

    val KST: ZoneId = ZoneId.of("Asia/Seoul")

    private val TIME_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun customizer() = JsonMapperBuilderCustomizer { builder ->
        builder
            .addModule(module())
            .disable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES)
    }

    private fun module() = SimpleModule("moun-web")
        .addSerializer(Instant::class.java, KstInstantSerializer)
        .addSerializer(OffsetDateTime::class.java, KstOffsetDateTimeSerializer)
        .addSerializer(LocalTime::class.java, MinuteLocalTimeSerializer)

    private object KstInstantSerializer : StdSerializer<Instant>(Instant::class.java) {
        override fun serialize(value: Instant, gen: JsonGenerator, ctxt: SerializationContext) {
            gen.writeString(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(value.atZone(KST)))
        }
    }

    private object KstOffsetDateTimeSerializer : StdSerializer<OffsetDateTime>(OffsetDateTime::class.java) {
        override fun serialize(value: OffsetDateTime, gen: JsonGenerator, ctxt: SerializationContext) {
            gen.writeString(DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(value.atZoneSameInstant(KST)))
        }
    }

    private object MinuteLocalTimeSerializer : StdSerializer<LocalTime>(LocalTime::class.java) {
        override fun serialize(value: LocalTime, gen: JsonGenerator, ctxt: SerializationContext) {
            gen.writeString(TIME_FORMAT.format(value))
        }
    }
}
