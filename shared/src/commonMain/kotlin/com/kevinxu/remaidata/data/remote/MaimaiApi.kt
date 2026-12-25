package com.kevinxu.remaidata.data.remote

import com.kevinxu.remaidata.platform.createHttpClient
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json

class ApiException(message: String) : Exception(message)

class MaimaiApi(
    val client: HttpClient = createHttpClient {
        install(ContentNegotiation) {
            json(AppJson)
            // The data bucket serves JSON as text/plain.
            json(AppJson, ContentType.Text.Plain)
        }
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            requestTimeoutMillis = 60_000
            socketTimeoutMillis = 60_000
        }
        expectSuccess = false
    },
) {
    suspend fun fetchDataUpdateInfo(): DataUpdateInfo =
        AppJson.decodeFromString(client.get(DATA_UPDATE_URL).ensureOk().bodyAsText())

    suspend fun fetchAppUpdateInfo(): AppUpdateInfo =
        AppJson.decodeFromString(client.get(APP_UPDATE_URL).ensureOk().bodyAsText())

    /** Returns the raw song-data JSON so it can be cached verbatim. */
    suspend fun downloadSongData(url: String): String = client.get(url).ensureOk().bodyAsText()

    /** Returns the raw chart-stats JSON so it can be cached verbatim. */
    suspend fun downloadChartStats(): String =
        client.get("$DIVING_FISH/api/maimaidxprober/chart_stats").ensureOk().bodyAsText()

    suspend fun fetchChartTags(): ChartTagsResponse =
        AppJson.decodeFromString(client.get("$DXRATING/api/v1/tags").ensureOk().bodyAsText())

    /** Logs in to Diving-Fish and returns the `jwt_token` cookie value. */
    suspend fun login(username: String, password: String): String {
        val response = client.post("$DIVING_FISH/api/maimaidxprober/login") {
            contentType(ContentType.Application.Json)
            setBody(LoginRequest(username, password))
        }
        if (!response.status.isSuccess()) {
            throw ApiException(response.errorMessage() ?: "登录失败（${response.status.value}）")
        }
        val token = response.headers.getAll(HttpHeaders.SetCookie).orEmpty()
            .flatMap { it.split(";") }
            .map { it.trim() }
            .firstOrNull { it.startsWith("jwt_token=") }
            ?.removePrefix("jwt_token=")
        return token?.takeIf { it.isNotBlank() } ?: throw ApiException("登录失败：未获取到凭证")
    }

    suspend fun fetchRecords(token: String): PlayerRecordsResponse {
        val response = client.get("$DIVING_FISH/api/maimaidxprober/player/records") {
            header(HttpHeaders.Cookie, "jwt_token=$token")
        }
        if (response.status.value == 401 || response.status.value == 403) {
            throw TokenExpiredException()
        }
        if (!response.status.isSuccess()) {
            throw ApiException(response.errorMessage() ?: "获取成绩失败（${response.status.value}）")
        }
        return AppJson.decodeFromString(response.bodyAsText())
    }

    companion object {
        const val DIVING_FISH = "https://www.diving-fish.com"
        const val DXRATING = "https://miruku.dxrating.net"
        const val DATA_UPDATE_URL = "https://bucket-1256206908.cos.ap-shanghai.myqcloud.com/update.json"
        const val APP_UPDATE_URL = "https://raw.githubusercontent.com/KevinXu07/Re-MaimaiData/master/update.json"
        const val PROJECT_URL = "https://github.com/KevinXu07/Re-MaimaiData"
    }
}

class TokenExpiredException : Exception("登录已过期，请重新登录")

internal suspend fun HttpResponse.ensureOk(): HttpResponse {
    if (!status.isSuccess()) throw ApiException(errorMessage() ?: "请求失败（${status.value}）")
    return this
}

private suspend fun HttpResponse.errorMessage(): String? = runCatching {
    AppJson.decodeFromString<ErrorResponse>(bodyAsText()).message
}.getOrNull()?.takeIf { it.isNotBlank() }
