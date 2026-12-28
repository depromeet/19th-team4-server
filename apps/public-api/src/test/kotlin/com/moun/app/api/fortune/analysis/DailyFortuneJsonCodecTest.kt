package com.moun.app.api.fortune.analysis

import com.moun.app.client.sajuontology.EngineToday
import com.moun.app.client.sajuontology.FakeEngine
import com.moun.app.domain.fortune.entity.DailyFortune
import com.moun.app.domain.saju.calculation.port.DailyFortuneText
import com.moun.app.domain.saju.entity.ResultFormat
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode
import java.nio.file.Files
import java.nio.file.Path
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull

class DailyFortuneJsonCodecTest {

    private val raw = FakeEngine.response("saju-today.json")
    private val analysis = DailySajuAnalysis.from(EngineToday.parse(raw))

    @Test
    fun `analysis 칸의 저장 모양을 고정한다`() {
        val columns = DailyFortuneJsonCodec.engineColumns(analysis, raw)

        if (System.getenv("SNAPSHOT_UPDATE") == "1") {
            val path = Path.of("src/test/resources$STORED_ANALYSIS")
            Files.createDirectories(path.parent)
            Files.writeString(path, MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(MAPPER.readTree(columns.analysis)) + "\n")
            return
        }
        val expected = checkNotNull(javaClass.getResourceAsStream(STORED_ANALYSIS)).use { it.readAllBytes().decodeToString() }
        assertEquals(MAPPER.readTree(expected), MAPPER.readTree(columns.analysis))
        assertFalse(MAPPER.readTree(columns.analysis).has("dayTendency"))
    }

    @Test
    fun `엔진 운세는 analysis 칸에 그날의 분석을, engine_snapshot 칸에 엔진 응답 원문과 판을, time_scores 칸에 빈 객체를 적는다`() {
        val columns = DailyFortuneJsonCodec.engineColumns(analysis, raw)

        assertEquals("{}", columns.timeScores)
        val snapshot = MAPPER.readTree(columns.engineSnapshot)
        assertEquals(listOf("format", "version", "raw"), snapshot.propertyNames().toList())
        assertEquals("ENGINE_V2", snapshot["format"].asString())
        assertEquals(listOf("question", "knowledgeBaseVersion"), snapshot["version"].propertyNames().toList())
        assertEquals("saju.today@1.1.0", snapshot["version"]["question"].asString())
        assertEquals("development-2bba41a6213f", snapshot["version"]["knowledgeBaseVersion"].asString())
        assertEquals(MAPPER.readTree(raw), snapshot["raw"])
    }

    @Test
    fun `analysis 칸이 있으면 그 값만 읽는다`() {
        val columns = DailyFortuneJsonCodec.engineColumns(analysis, raw)
        // 원문과 다른 값을 넣어 analysis 칸에서 읽었는지 가린다
        val stored = MAPPER.readTree(columns.analysis) as ObjectNode
        (stored["luck"] as ObjectNode).put("direction", "south")

        val read = DailyFortuneJsonCodec.readAnalysis(fortune(analysis = MAPPER.writeValueAsString(stored), engineSnapshot = columns.engineSnapshot))

        assertEquals(analysis.copy(luck = analysis.luck?.copy(direction = "south")), read)
        assertEquals("active", read.dayTendency)
    }

    @Test
    fun `analysis 칸이 빈 옛 행은 보관한 원문에서 만들 때와 같은 값으로 옮긴다`() {
        val columns = DailyFortuneJsonCodec.engineColumns(analysis, raw)

        val read = DailyFortuneJsonCodec.readAnalysis(fortune(analysis = null, engineSnapshot = columns.engineSnapshot))

        assertEquals(analysis, read)
    }

    @Test
    fun `모르는 필드는 무시하고 없는 필드는 기본값으로 읽는다`() {
        val read = DailyFortuneJsonCodec.readAnalysis(
            fortune(analysis = """{"missionKey":{"dayTendency":"calm","later":1},"onHold":[{"field":"luck"}],"later":{"a":1}}""", engineSnapshot = null),
        )

        assertEquals("calm", read.dayTendency)
        assertNull(read.version)
        assertEquals(listOf(DailySajuAnalysis.OnHold("luck", emptyList(), false)), read.onHold)
        assertEquals(emptyList(), read.materials)
    }

    @Test
    fun `LLM 운세의 구간 점수 맵은 차례를 지켜 적고 읽는다`() {
        val scores = linkedMapOf("새벽" to 45, "아침" to 70, "밤" to 40)

        val written = DailyFortuneJsonCodec.writeTimeScores(scores)

        assertEquals("""{"새벽":45,"아침":70,"밤":40}""", written)
        assertEquals(scores.toList(), DailyFortuneJsonCodec.readTimeScores(fortune(timeScores = written, analysis = null, engineSnapshot = null)).toList())
    }

    private fun fortune(analysis: String?, engineSnapshot: String?, timeScores: String = "{}") = DailyFortune(
        memberId = 1,
        fortuneDate = LocalDate.of(2027, 3, 5),
        dayGanji = "계미",
        timeScores = timeScores,
        text = DailyFortuneText(null, "제목", "본문", "좋은 점", "조심할 점", null, null, null),
        calculationEngine = "engine:saju.today@1.1.0",
        resultFormat = ResultFormat.ENGINE_V2,
        engineSnapshot = engineSnapshot,
        analysis = analysis,
    )

    private companion object {
        const val STORED_ANALYSIS = "/fortune/daily-saju-analysis/saju-today.analysis.json"
        val MAPPER: JsonMapper = JsonMapper.builder().build()
    }
}
