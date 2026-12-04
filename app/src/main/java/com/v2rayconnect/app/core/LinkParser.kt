package com.v2rayconnect.app.core

import com.v2rayconnect.app.data.Profile
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.URI
import java.net.URLDecoder
import java.util.Base64

/**
 * تبدیل لینک کانفیگ (vmess:// یا vless://) به پروفایل و برعکس.
 */
object LinkParser {

    private val json = Json { ignoreUnknownKeys = true }

    fun parse(link: String): Profile? {
        val t = link.trim()
        return when {
            t.startsWith("vmess://", ignoreCase = true) -> parseVmess(t)
            t.startsWith("vless://", ignoreCase = true) -> parseVless(t)
            else -> null
        }
    }

    // ---------- VMess (base64 JSON) ----------

    private fun parseVmess(link: String): Profile? = runCatching {
        val decoded = String(decodeBase64(link.removePrefix("vmess://")))
        val o = json.parseToJsonElement(decoded).jsonObject

        fun s(key: String): String =
            if (o.containsKey(key)) o[key]!!.jsonPrimitive.content else ""
        fun i(key: String): Int = s(key).toIntOrNull() ?: 0

        Profile(
            name = s("ps"),
            protocol = "vmess",
            address = s("add"),
            port = i("port").takeIf { it > 0 } ?: 443,
            uuid = s("id"),
            alterId = i("aid"),
            encryption = s("scy").ifBlank { "auto" },
            network = s("net").ifBlank { "tcp" },
            wsPath = s("path"),
            wsHost = s("host"),
            grpcServiceName = if (s("net") == "grpc") s("path") else "",
            tls = s("tls") == "tls",
            sni = s("sni")
        )
    }.getOrNull()

    // ---------- VLESS (URI) ----------

    private fun parseVless(link: String): Profile? = runCatching {
        val uri = URI(link)
        val uuid = uri.userInfo ?: return@runCatching null
        val host = uri.host ?: return@runCatching null
        val port = if (uri.port > 0) uri.port else 443

        val q = uri.query?.split("&")?.mapNotNull {
            val parts = it.split("=", limit = 2)
            if (parts.size == 2) parts[0] to URLDecoder.decode(parts[1], "UTF-8") else null
        }?.toMap() ?: emptyMap()

        val name = uri.fragment?.let { URLDecoder.decode(it, "UTF-8") } ?: ""

        val security = q["security"] ?: ""
        Profile(
            name = name,
            protocol = "vless",
            address = host,
            port = port,
            uuid = uuid,
            encryption = q["encryption"] ?: "none",
            flow = q["flow"] ?: "",
            network = q["type"] ?: "tcp",
            wsPath = q["path"] ?: "",
            wsHost = q["host"] ?: "",
            grpcServiceName = q["serviceName"] ?: "",
            tls = security == "tls",
            reality = security == "reality",
            sni = q["sni"] ?: "",
            fingerprint = q["fp"] ?: "chrome",
            publicKey = q["pbk"] ?: "",
            shortId = q["sid"] ?: ""
        )
    }.getOrNull()

    // ---------- ساخت لینک برای اشتراک‌گذاری ----------

    fun toLink(p: Profile): String {
        return if (p.protocol == "vmess") {
            val payload = mapOf(
                "v" to "2",
                "ps" to p.name,
                "add" to p.address,
                "port" to p.port.toString(),
                "id" to p.uuid,
                "aid" to p.alterId.toString(),
                "scy" to p.encryption,
                "net" to p.network,
                "type" to "none",
                "host" to p.wsHost,
                "path" to p.wsPath,
                "tls" to (if (p.tls) "tls" else ""),
                "sni" to p.sni
            )
            val jsonStr = payload.entries.joinToString(",", "{", "}") {
                "\"${it.key}\":\"${it.value}\""
            }
            "vmess://" + Base64.getEncoder().encodeToString(jsonStr.toByteArray())
        } else {
            val sb = StringBuilder("vless://")
                .append(p.uuid).append("@").append(p.address).append(":").append(p.port)
                .append("?")
            val params = mutableListOf<String>()
            params += "encryption=${p.encryption.ifBlank { "none" }}"
            if (p.flow.isNotBlank()) params += "flow=${p.flow}"
            val security = when {
                p.reality -> "reality"
                p.tls -> "tls"
                else -> "none"
            }
            params += "security=$security"
            params += "type=${p.network}"
            if (p.sni.isNotBlank()) params += "sni=${p.sni}"
            if (p.network == "ws") {
                if (p.wsHost.isNotBlank()) params += "host=${p.wsHost}"
                if (p.wsPath.isNotBlank()) params += "path=${p.wsPath}"
            }
            if (p.network == "grpc" && p.grpcServiceName.isNotBlank()) {
                params += "serviceName=${p.grpcServiceName}"
            }
            if (p.reality) {
                params += "fp=${p.fingerprint.ifBlank { "chrome" }}"
                if (p.publicKey.isNotBlank()) params += "pbk=${p.publicKey}"
                if (p.shortId.isNotBlank()) params += "sid=${p.shortId}"
            }
            val name = java.net.URLEncoder.encode(p.name, "UTF-8")
            sb.append(params.joinToString("&"))
            if (name.isNotBlank()) sb.append("#").append(name)
            sb.toString()
        }
    }

    // ---------- helpers ----------

    private fun decodeBase64(raw: String): ByteArray {
        val cleaned = raw.trim()
            .replace('-', '+')
            .replace('_', '/')
            .trimEnd('=')
        val padded = cleaned + "=".repeat((4 - cleaned.length % 4) % 4)
        return Base64.getDecoder().decode(padded)
    }
}
