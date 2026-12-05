package com.inkandkin.lanchat.data

import android.net.Uri
import com.inkandkin.lanchat.model.MobilePingDto
import com.inkandkin.lanchat.model.MobileServerKind
import com.inkandkin.lanchat.model.UdpDiscoverResponseDto
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

data class PairDeepLinkPayload(
    val serverUrl: String,
    val code: String,
    val kind: MobileServerKind?
)

sealed class ScannedQrPayload {
    data class Pair(
        val serverUrl: String,
        val code: String,
        val kind: MobileServerKind?
    ) : ScannedQrPayload()

    data class ServerOnly(val serverUrl: String) : ScannedQrPayload()
    data class CodeOnly(val code: String) : ScannedQrPayload()
}

object MobileProtocol {
    const val VERSION = 1
    private val mirraiVersion = Regex("1\\.[0-9]+(?:\\.[0-9]+)?")

    fun recognizePing(payload: MobilePingDto): MobileServerKind? {
        if (!payload.ok) return null
        val kind = MobileServerKind.fromService(payload.service) ?: return null
        val supported = when (kind) {
            MobileServerKind.INK_AND_KIN -> payload.protocolVersion == VERSION
            MobileServerKind.MIRRAI -> payload.version?.matches(mirraiVersion) == true &&
                (payload.protocolVersion == null || payload.protocolVersion == VERSION)
        }
        return kind.takeIf { supported }
    }

    fun recognizeDiscovery(payload: UdpDiscoverResponseDto, senderPort: Int): MobileServerKind? {
        val kind = MobileServerKind.fromService(payload.service) ?: return null
        if (senderPort != kind.discoveryPort || payload.port !in 1..65535) return null
        val supported = when (kind) {
            MobileServerKind.INK_AND_KIN -> payload.protocolVersion == VERSION
            MobileServerKind.MIRRAI -> payload.protocolVersion == null || payload.protocolVersion == VERSION
        }
        return kind.takeIf { supported }
    }
}

object UrlResolver {
    private val sixDigitCode = Regex("[0-9]{6}")

    private fun isLanHost(host: String): Boolean {
        val lower = host.lowercase()
        if (lower == "localhost" || lower.endsWith(".local") || lower.endsWith(".ts.net")) return true
        if (!lower.contains('.') && !lower.contains(':') && lower.isNotEmpty()) return true
        if (lower.contains(':')) {
            return lower == "::1" || lower.startsWith("fc") || lower.startsWith("fd") ||
                listOf("fe8", "fe9", "fea", "feb").any { lower.startsWith(it) }
        }
        val octets = lower.split('.').map { it.toIntOrNull() ?: return false }
        if (octets.size != 4 || octets.any { it !in 0..255 }) return false
        val first = octets[0]
        val second = octets[1]
        return first == 10 || first == 127 || (first == 172 && second in 16..31) ||
            (first == 192 && second == 168) || (first == 169 && second == 254) ||
            (first == 100 && second in 64..127)
    }

    private fun isAllowedHttpUrl(url: HttpUrl): Boolean =
        url.username.isEmpty() && url.password.isEmpty() && (url.isHttps || isLanHost(url.host))

    fun normalizeBaseUrl(rawInput: String): String {
        val input = rawInput.trim()
        if (input.isEmpty()) return ""
        val hasScheme = input.contains("://")
        val text = if (hasScheme) input else {
            val probeHttp = "http://$input".toHttpUrlOrNull()
            if (probeHttp != null && !isLanHost(probeHttp.host)) "https://$input" else "http://$input"
        }
        val http = text.toHttpUrlOrNull() ?: return ""
        if (!isAllowedHttpUrl(http) || http.encodedPath != "/" || http.encodedQuery != null || http.fragment != null) return ""
        val explicitPort = Uri.parse(text).port != -1
        val normalized = if (!hasScheme && !explicitPort && !http.isHttps) http.newBuilder().port(3000).build() else http
        return normalized.toString().trimEnd('/')
    }

    /**
     * 从包含任意路径或参数的 HTTP(S) URL 中安全提取 origin（scheme://host[:port]）
     */
    fun extractServerOrigin(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        val hasScheme = trimmed.contains("://")
        val candidate = if (hasScheme) trimmed else "http://$trimmed"
        val http = candidate.toHttpUrlOrNull() ?: return ""
        if (!isAllowedHttpUrl(http)) return ""
        val originOnly = HttpUrl.Builder()
            .scheme(http.scheme)
            .host(http.host)
            .port(http.port)
            .build()
        return originOnly.toString().trimEnd('/')
    }

    fun hasSameOrigin(left: HttpUrl, right: HttpUrl): Boolean =
        left.scheme == right.scheme && left.host == right.host && left.port == right.port

    fun resolveMediaUrl(baseUrl: String, mediaUrl: String?): String? {
        val raw = mediaUrl?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val base = normalizeBaseUrl(baseUrl).toHttpUrlOrNull() ?: return null
        val resolved = base.resolve(raw) ?: return null
        if (!isAllowedHttpUrl(resolved) || (!resolved.isHttps && !hasSameOrigin(base, resolved))) return null
        return resolved.toString()
    }

    fun buildWebSocketUrl(baseUrl: String): String {
        val base = normalizeBaseUrl(baseUrl)
        val wsBase = if (base.startsWith("https://")) "wss://" + base.removePrefix("https://")
            else "ws://" + base.removePrefix("http://")
        return "$wsBase/api/mobile/ws"
    }

    fun buildApkDownloadUrl(baseUrl: String, customUrl: String?): String? {
        val base = normalizeBaseUrl(baseUrl).toHttpUrlOrNull() ?: return null
        val download = base.resolve(customUrl?.takeIf { it.isNotBlank() } ?: "/api/mobile/download/apk") ?: return null
        return download.toString().takeIf { isAllowedHttpUrl(download) && hasSameOrigin(base, download) }
    }

    fun parsePairDeepLink(uri: Uri?): PairDeepLinkPayload? {
        if (uri == null || !uri.isHierarchical) return null
        val scheme = uri.scheme?.lowercase().orEmpty()

        // 1) mirrai://pair?url=...&code=123456 或 ink-and-kin://pair?url=...&code=123456
        if (uri.host == "pair") {
            val kind = MobileServerKind.fromService(scheme) ?: return null
            val server = normalizeBaseUrl(uri.getQueryParameter("url").orEmpty())
            val code = uri.getQueryParameter("code").orEmpty().trim()
            if (server.isEmpty() || !code.matches(sixDigitCode)) return null
            return PairDeepLinkPayload(server, code, kind)
        }

        // 2) http(s)://<host>:<port>/api/mobile/pair/landing?code=123456
        if (scheme == "http" || scheme == "https") {
            val path = uri.path.orEmpty()
            val code = uri.getQueryParameter("code").orEmpty().trim()
            if (path.contains("/api/mobile/pair/landing") && code.matches(sixDigitCode)) {
                val origin = extractServerOrigin(uri.toString())
                if (origin.isNotEmpty()) {
                    return PairDeepLinkPayload(origin, code, null)
                }
            }
        }
        return null
    }

    fun parsePairDeepLink(raw: String?): PairDeepLinkPayload? =
        raw?.trim()?.takeIf { it.isNotEmpty() }?.let { parsePairDeepLink(Uri.parse(it)) }

    /**
     * 解析相机或相册扫描出的二维码内容：
     * - 支持 mirrai://pair?... / ink-and-kin://pair?...
     * - 支持网页端生成的 /api/mobile/pair/landing?code=123456
     * - 支持网页端生成的 /api/mobile/download/apk 或纯服务器网址
     * - 支持纯 6 位配对码
     */
    fun parseScannedQr(raw: String?): ScannedQrPayload? {
        val text = raw?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        if (text.matches(sixDigitCode)) {
            return ScannedQrPayload.CodeOnly(text)
        }

        parsePairDeepLink(text)?.let { pair ->
            return ScannedQrPayload.Pair(pair.serverUrl, pair.code, pair.kind)
        }

        val normalizedDirect = normalizeBaseUrl(text)
        if (normalizedDirect.isNotEmpty()) {
            return ScannedQrPayload.ServerOnly(normalizedDirect)
        }

        val extractedOrigin = extractServerOrigin(text)
        if (extractedOrigin.isNotEmpty()) {
            val uri = runCatching { Uri.parse(text) }.getOrNull()
            val codeParam = uri?.getQueryParameter("code")?.trim().orEmpty()
            if (codeParam.matches(sixDigitCode)) {
                return ScannedQrPayload.Pair(extractedOrigin, codeParam, null)
            }
            return ScannedQrPayload.ServerOnly(extractedOrigin)
        }
        return null
    }
}
