package com.v2rayconnect.app.data

import kotlinx.serialization.Serializable

/**
 * یک سرور (کانفیگ) ذخیره‌شده در برنامه.
 * پشتیبانی از VMess و VLESS با حمل‌کننده‌های TCP / WebSocket / gRPC
 * و حالت‌های TLS و Reality.
 */
@Serializable
data class Profile(
    var id: String = "",
    var name: String = "",
    var protocol: String = "vless",           // vless | vmess
    var address: String = "",
    var port: Int = 443,
    var uuid: String = "",
    var alterId: Int = 0,                     // فقط VMess
    var encryption: String = "none",          // vmess: auto / vless: none
    var flow: String = "",                    // فقط VLESS (مثل xtls-rprx-vision)
    var network: String = "tcp",              // tcp | ws | grpc
    var wsPath: String = "",
    var wsHost: String = "",
    var grpcServiceName: String = "",
    var tls: Boolean = false,
    var reality: Boolean = false,             // فقط VLESS + TCP (XTLS Reality)
    var sni: String = "",
    var fingerprint: String = "chrome",       // utls fingerprint (Reality)
    var publicKey: String = "",               // Reality public key (pbk)
    var shortId: String = "",                 // Reality short id (sid)
    var allowInsecure: Boolean = false,
    var testResultMs: Int = -1                // نتیجه‌ی آخرین تست تأخیر (-1 = تست نشده)
) {
    /** خلاصه‌ی یک‌خطی برای نمایش در لیست */
    fun subtitle(): String {
        val proto = protocol.uppercase()
        val transport = network.uppercase()
        val sec = when {
            reality -> "Reality"
            tls -> "TLS"
            else -> ""
        }
        return listOf(proto, transport, sec, "$address:$port")
            .filter { it.isNotBlank() }
            .joinToString(" • ")
    }
}
