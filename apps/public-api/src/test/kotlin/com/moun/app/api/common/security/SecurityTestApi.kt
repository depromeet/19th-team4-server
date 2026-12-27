package com.moun.app.api.common.security

import org.springframework.security.oauth2.jose.jws.MacAlgorithm
import org.springframework.security.oauth2.jwt.JwsHeader
import org.springframework.security.oauth2.jwt.JwtClaimsSet
import org.springframework.security.oauth2.jwt.JwtEncoder
import org.springframework.security.oauth2.jwt.JwtEncoderParameters
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpHeaders
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Instant
import kotlin.test.assertEquals

class SecurityTestApi(
    private val port: Int,
    private val jsonMapper: JsonMapper,
) {
    private val client = HttpClient.newHttpClient()

    fun get(path: String, authorization: String? = null) = send(request(path, authorization).GET())

    fun delete(path: String, authorization: String? = null) = send(request(path, authorization).DELETE())

    fun deleteAsync(path: String, authorization: String) =
        client.sendAsync(request(path, authorization).DELETE().build(), HttpResponse.BodyHandlers.ofString())

    fun post(path: String, json: String, authorization: String? = null) = send(
        request(path, authorization)
            .POST(HttpRequest.BodyPublishers.ofString(json))
            .header("Content-Type", "application/json"),
    )

    fun preflight(path: String, origin: String, method: String = "GET", headers: String = "authorization") = send(
        request(path, null)
            .method("OPTIONS", HttpRequest.BodyPublishers.noBody())
            .header("Origin", origin)
            .header("Access-Control-Request-Method", method)
            .header("Access-Control-Request-Headers", headers),
    )

    private fun request(path: String, authorization: String?): HttpRequest.Builder =
        HttpRequest.newBuilder(URI.create("http://localhost:$port$path"))
            .apply { authorization?.let { header("Authorization", it) } }

    private fun send(builder: HttpRequest.Builder): Result {
        val response = client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
        return Result(response.statusCode(), response.body(), response.headers(), jsonMapper)
    }

    class Result(val status: Int, val raw: String, val headers: HttpHeaders, jsonMapper: JsonMapper) {
        val body: JsonNode by lazy { jsonMapper.readTree(raw) }

        fun assertError(status: Int, code: String) {
            assertEquals(status, this.status, raw)
            assertEquals(code, body["code"].asString(), raw)
        }
    }
}

fun JwtEncoder.encodeToken(subject: String, issuedAt: Instant, expiresAt: Instant): String = encode(
    JwtEncoderParameters.from(
        JwsHeader.with(MacAlgorithm.HS256).build(),
        JwtClaimsSet.builder().subject(subject).issuedAt(issuedAt).expiresAt(expiresAt).build(),
    ),
).tokenValue
