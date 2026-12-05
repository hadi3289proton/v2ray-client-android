package com.v2rayconnect.app.core

import com.v2rayconnect.app.data.Profile
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/**
 * ساخت کانفیگ JSON برای هسته‌ی Xray از روی پروفایل انتخاب‌شده.
 *
 * ساختار: یک inbound ساکس محلی (127.0.0.1) که هسته از طریق فایل‌دیسکریپتور
 * TUNِ سرویس VPN به آن متصل می‌شود، به‌همراه خروجی پروکسی و مسیریابی
 * آدرس‌های داخلی/رزروشده به خروجی مستقیم.
 */
object ConfigBuilder {

    private val privateRanges = listOf(
        "0.0.0.0/8", "10.0.0.0/8", "100.64.0.0/10", "127.0.0.0/8",
        "169.254.0.0/16", "172.16.0.0/12", "192.0.0.0/24", "192.168.0.0/16",
        "198.18.0.0/15", "224.0.0.0/3", "240.0.0.0/4"
    )

    fun build(p: Profile, socksPort: Int = 10808, tunMtu: Int = 8500): String {
        // اینباند TUN: هسته از طریق متغیر محیطی xray.tun.fd (که سرویس VPN تنظیم
        // می‌کند) به اینترفیس VPN اندروید وصل می‌شود. بدون این بخش هیچ ترافیکی
        // وارد هسته نمی‌شود و VPN «متصل» ولی بدون اینترنت می‌ماند.
        val tunIn = buildJsonObject {
            put("tag", "tun-in")
            put("protocol", "tun")
            put("settings", buildJsonObject {
                put("mtu", tunMtu)
                put("userLevel", 8)
            })
            put("sniffing", buildJsonObject {
                put("enabled", true)
                put("destOverride", buildJsonArray {
                    add(kotlinx.serialization.json.JsonPrimitive("http"))
                    add(kotlinx.serialization.json.JsonPrimitive("tls"))
                })
                put("routeOnly", false)
            })
        }

        val inbound = buildJsonObject {
            put("tag", "socks-in")
            put("listen", "127.0.0.1")
            put("port", socksPort)
            put("protocol", "socks")
            put("settings", buildJsonObject {
                put("auth", "noauth")
                put("udp", true)
                put("userLevel", 8)
            })
            put("sniffing", buildJsonObject {
                put("enabled", true)
                put("destOverride", buildJsonArray {
                    add(kotlinx.serialization.json.JsonPrimitive("http"))
                    add(kotlinx.serialization.json.JsonPrimitive("tls"))
                })
            })
        }

        // ---------- stream settings ----------
        val stream = buildJsonObject {
            put("network", p.network)
            put("security", when {
                p.reality -> "reality"
                p.tls -> "tls"
                else -> "none"
            })
            if (p.tls) {
                put("tlsSettings", buildJsonObject {
                    put("serverName", p.sni.ifBlank { p.address })
                    put("allowInsecure", p.allowInsecure)
                    put("alpn", buildJsonArray {
                        add(kotlinx.serialization.json.JsonPrimitive("h2"))
                        add(kotlinx.serialization.json.JsonPrimitive("http/1.1"))
                    })
                })
            }
            if (p.reality) {
                put("realitySettings", buildJsonObject {
                    put("serverName", p.sni.ifBlank { p.address })
                    put("fingerprint", p.fingerprint.ifBlank { "chrome" })
                    put("publicKey", p.publicKey)
                    put("shortId", p.shortId)
                    put("show", false)
                })
            }
            when (p.network) {
                "ws" -> put("wsSettings", buildJsonObject {
                    put("path", p.wsPath.ifBlank { "/" })
                    if (p.wsHost.isNotBlank()) {
                        put("headers", buildJsonObject { put("Host", p.wsHost) })
                    }
                })
                "grpc" -> put("grpcSettings", buildJsonObject {
                    put("serviceName", p.grpcServiceName)
                })
            }
        }

        // ---------- outbound ----------
        val user = if (p.protocol == "vmess") {
            buildJsonObject {
                put("id", p.uuid)
                put("alterId", p.alterId)
                put("security", p.encryption.ifBlank { "auto" })
                put("level", 8)
            }
        } else {
            buildJsonObject {
                put("id", p.uuid)
                put("encryption", p.encryption.ifBlank { "none" })
                if (p.flow.isNotBlank()) put("flow", p.flow)
                put("level", 8)
            }
        }

        val proxyOut = buildJsonObject {
            put("tag", "proxy")
            put("protocol", p.protocol)
            put("settings", buildJsonObject {
                put("vnext", buildJsonArray {
                    add(buildJsonObject {
                        put("address", p.address)
                        put("port", p.port)
                        put("users", buildJsonArray { add(user) })
                    })
                })
            })
            put("streamSettings", stream)
            put("mux", buildJsonObject { put("enabled", false) })
        }

        val directOut = buildJsonObject {
            put("tag", "direct")
            put("protocol", "freedom")
            put("settings", buildJsonObject { })
        }

        val blockOut = buildJsonObject {
            put("tag", "block")
            put("protocol", "blackhole")
            put("settings", buildJsonObject { })
        }

        // ---------- routing ----------
        val routing = buildJsonObject {
            put("domainStrategy", "AsIs")
            put("rules", buildJsonArray {
                add(buildJsonObject {
                    put("type", "field")
                    put("ip", buildJsonArray {
                        privateRanges.forEach { add(kotlinx.serialization.json.JsonPrimitive(it)) }
                    })
                    put("outboundTag", "direct")
                })
            })
        }

        val root = buildJsonObject {
            put("log", buildJsonObject { put("loglevel", "warning") })
            put("inbounds", buildJsonArray { add(tunIn); add(inbound) })
            put("outbounds", buildJsonArray { add(proxyOut); add(directOut); add(blockOut) })
            put("routing", routing)
        }

        return root.toString()
    }
}
