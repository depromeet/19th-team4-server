package com.moun.app.client.sajuontology

/*
 * 두 질문 유형이 함께 쓰는 값 타입. 엔진 JSON의 모양은 모듈 밖으로 내보내지 않는다.
 * 계약이 null을 허락하는 칸은 지금 늘 값이 오더라도 null을 받는 타입으로 둔다.
 */

/**
 * 판 정보. 저장한 원문이 어느 판에서 나왔는지 행마다 남긴다.
 *
 * @property question 실행한 질문 유형과 전체 버전(예: `saju.report@2.3.0`)
 * @property knowledgeBaseVersion 판단 지식의 판
 * @property structureHash 판단 구조의 해시. 바뀌면 같은 입력에도 결과가 달라질 수 있다
 * @property assetHash 문장과 추천 소원 풀의 해시
 * @property wongukFormat `four-pillars` 또는 시각을 모를 때 `three-pillars`
 */
data class EngineVersion(
    val question: String,
    val knowledgeBaseVersion: String?,
    val channel: String?,
    val profile: String?,
    val structureHash: String?,
    val assetHash: String?,
    val wongukFormat: String?,
)

/** 엔진 어휘 값. 판단은 [id]로 하고 [label]은 보여 주기만 한다 */
data class EngineTerm(
    val id: String,
    val label: String,
) {
    /** ID의 끝 낱말(예: `saju:report-period-kind/opening`의 `opening`) */
    val localName: String get() = id.substringAfterLast('/')
}

/** 오행. 엔진 ID `ganji:ohaeng/<이름>`에서 읽고 모르는 오행이면 null로 둔다 */
enum class EngineOhaeng(val localName: String) {
    MOK("mok"), HWA("hwa"), TO("to"), GEUM("geum"), SU("su");

    companion object {
        fun ofId(id: String?): EngineOhaeng? = entries.firstOrNull { "ganji:ohaeng/${it.localName}" == id }
    }
}

/**
 * 엔진이 써 둔 문장. 화면 글은 엔진이 짓고 제품 서버는 칸에 옮기기만 한다.
 *
 * @property field 문장이 놓이는 자리(예: `hero.headline`)
 * @property selectedBy 문장을 고른 값(예: `{"tense": "last-year"}`)
 * @property text 화면 글. 아직 초고면 null이다. 호칭 자리표 `{form_of_address}`가 남아 있을 수 있다
 */
data class EngineSentence(
    val field: String,
    val key: String,
    val selectedBy: Map<String, String>,
    val text: String?,
)

/** 응답의 문장 묶음. 자리마다 응답 차례를 지킨다 */
class EngineSentences(val all: List<EngineSentence>) {
    /** 이 자리의 문장을 응답 차례대로. 글이 없는(초고) 문장도 들어 있다 */
    fun of(field: String): List<EngineSentence> = all.filter { it.field == field }

    /** 이 자리의 첫 글. 없거나 초고면 null */
    fun text(field: String): String? = of(field).firstNotNullOfOrNull { it.text }

    fun byKey(key: String): EngineSentence? = all.firstOrNull { it.key == key }
}

/**
 * @property fields 알림이 걸린 엔진 칸 경로
 * @property sentences 알림 글의 문장 키
 * @property screenTextKeys 제품이 가진 화면 글의 키
 */
data class EngineNotice(
    val id: String,
    val fields: List<String>,
    val sentences: List<String>,
    val screenTextKeys: List<String>,
)

/**
 * 정해지지 않은 칸. 그 칸은 null이고 "없음"과 다르다.
 *
 * @property partial 참이면 칸의 일부만 보류했고 나머지는 값이 있다
 */
data class EngineOnHold(
    val field: String,
    val reasons: List<String>,
    val partial: Boolean,
)
