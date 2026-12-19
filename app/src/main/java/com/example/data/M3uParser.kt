package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.UUID
import java.util.concurrent.TimeUnit

object M3uParser {

    private val attrRegex = Regex("""([a-zA-Z0-9_-]+)="([^"]*)"""")
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun fetchPlaylistText(url: String, userAgent: String = ""): Result<String> =
        withContext(Dispatchers.IO) {
            val trimmed = url.trim()
            if (!trimmed.startsWith("http://", ignoreCase = true) &&
                !trimmed.startsWith("https://", ignoreCase = true)
            ) {
                return@withContext Result.failure(IllegalArgumentException("يجب أن يبدأ الرابط بـ http:// أو https://"))
            }
            try {
                val reqBuilder = Request.Builder().url(trimmed)
                if (userAgent.isNotBlank()) {
                    reqBuilder.header("User-Agent", userAgent.trim())
                }
                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("فشل جلب القائمة (HTTP ${response.code})")
                        )
                    }
                    val body = response.body?.string().orEmpty()
                    if (body.isBlank()) {
                        return@withContext Result.failure(IllegalStateException("الملف فارغ ولا يحتوي على روابط"))
                    }
                    Result.success(body)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    fun parse(rawContent: String): List<ParsedM3uEntry> {
        val entries = mutableListOf<ParsedM3uEntry>()
        val lines = rawContent.lines().map { it.trim() }.filter { it.isNotEmpty() }

        var pendingTitle = ""
        var pendingLogo = ""
        var pendingGroup = ""
        var pendingUserAgent = ""
        var pendingReferer = ""
        var pendingOrigin = ""

        for (line in lines) {
            when {
                line.startsWith("#EXTM3U", ignoreCase = true) -> Unit
                line.startsWith("#EXTINF", ignoreCase = true) -> {
                    val attrs = mutableMapOf<String, String>()
                    attrRegex.findAll(line).forEach { match ->
                        attrs[match.groupValues[1].lowercase()] = match.groupValues[2]
                    }
                    pendingLogo = attrs["tvg-logo"].orEmpty().trim()
                    pendingGroup = attrs["group-title"].orEmpty().trim()
                    val commaIndex = line.lastIndexOf(',')
                    pendingTitle = if (commaIndex in 0 until line.lastIndex) {
                        line.substring(commaIndex + 1).trim()
                    } else {
                        attrs["tvg-name"].orEmpty().trim()
                    }
                }
                line.startsWith("#EXTVLCOPT:http-user-agent=", ignoreCase = true) -> {
                    pendingUserAgent = line.substringAfter('=').trim()
                }
                line.startsWith("#EXTVLCOPT:http-referrer=", ignoreCase = true) ||
                    line.startsWith("#EXTVLCOPT:http-referer=", ignoreCase = true) -> {
                    pendingReferer = line.substringAfter('=').trim()
                }
                line.startsWith("#EXTVLCOPT:http-origin=", ignoreCase = true) -> {
                    pendingOrigin = line.substringAfter('=').trim()
                }
                line.startsWith("#") -> Unit
                else -> {
                    val (cleanUrl, pipeHeaders) = splitPipeHeaders(line)
                    if (cleanUrl.startsWith("http://", ignoreCase = true) ||
                        cleanUrl.startsWith("https://", ignoreCase = true)
                    ) {
                        val resolvedUa = pipeHeaders["user-agent"] ?: pendingUserAgent
                        val resolvedRef = pipeHeaders["referer"] ?: pipeHeaders["referrer"] ?: pendingReferer
                        val resolvedOrigin = pipeHeaders["origin"] ?: pendingOrigin
                        val title = pendingTitle.ifBlank { deriveTitleFromUrl(cleanUrl, entries.size + 1) }
                        val category = guessCategory(title, pendingGroup)

                        entries.add(
                            ParsedM3uEntry(
                                id = UUID.randomUUID().toString(),
                                title = title.take(120),
                                url = cleanUrl.take(1000),
                                groupTitle = pendingGroup.take(60),
                                logoUrl = pendingLogo.take(500),
                                userAgent = resolvedUa.take(300),
                                referer = resolvedRef.take(500),
                                origin = resolvedOrigin.take(300),
                                category = category
                            )
                        )
                    }
                    pendingTitle = ""
                    pendingLogo = ""
                    pendingGroup = ""
                    pendingUserAgent = ""
                    pendingReferer = ""
                    pendingOrigin = ""
                }
            }
        }
        return entries
    }

    fun splitPipeHeaders(rawUrl: String): Pair<String, Map<String, String>> {
        val trimmed = rawUrl.trim()
        val pipeIdx = trimmed.indexOf('|')
        if (pipeIdx == -1) return trimmed to emptyMap()

        val url = trimmed.substring(0, pipeIdx).trim()
        val headerPart = trimmed.substring(pipeIdx + 1)
        val headers = mutableMapOf<String, String>()
        headerPart.split('&').forEach { pair ->
            val eq = pair.indexOf('=')
            if (eq > 0 && eq < pair.lastIndex) {
                val key = pair.substring(0, eq).trim().lowercase()
                val value = pair.substring(eq + 1).trim()
                headers[key] = value
            }
        }
        return url to headers
    }

    private fun deriveTitleFromUrl(url: String, index: Int): String {
        val clean = url.substringBefore('?').substringAfterLast('/').substringBeforeLast('.')
        return if (clean.isNotBlank() && clean.length in 2..40) {
            clean.replace('_', ' ').replace('-', ' ')
        } else {
            "قناة رياضية $index"
        }
    }

    private fun guessCategory(title: String, group: String): StreamCategory {
        val haystack = "$title $group".lowercase()
        return when {
            haystack.contains("ucl") || haystack.contains("champions") || haystack.contains("أبطال") ->
                StreamCategory.UCL
            haystack.contains(" vs ") || haystack.contains("ضد") || haystack.contains("مباراة") ||
                haystack.contains("match") -> StreamCategory.MATCH
            haystack.contains("محلي") || haystack.contains("سعود") || haystack.contains("مصر") ||
                haystack.contains("عرب") || haystack.contains("roshn") -> StreamCategory.LOCAL
            haystack.contains("sport") || haystack.contains("bein") || haystack.contains("ssc") ||
                haystack.contains("رياض") || haystack.contains("كأس") -> StreamCategory.SPORTS
            else -> StreamCategory.OTHER
        }
    }
}
