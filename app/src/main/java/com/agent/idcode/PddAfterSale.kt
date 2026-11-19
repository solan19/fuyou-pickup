package com.agent.idcode

import android.content.Context
import android.util.Log
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.GZIPInputStream

/**
 * ★★ v1.4.36：换货/售后单的「新运单号」解析。
 *
 * 背景（2026-11-19 真机实证，订单 261108-103913909791958）：
 *   一个订单号下挂了**两个包裹** —— 「商品」（旧件，已有取件码 444-29-8006）和「换货」（新件）。
 *   拼多多订单列表接口的 tracking_number 只给**旧件**（79157218098006），
 *   换货后商家重发的新单号（79160190709297）根本不在订单列表里。
 *   ⇒ 之前无论怎么改，App 只能显示旧件的轨迹和旧取件码，用户拿旧码白跑。
 *
 * 突破口：售后详情页 complaints_new_detail.html 是**服务端渲染**，把新单号直接内联在 HTML 里：
 *   发货物流：中通快递 → 79160190709297
 *   配套直链 psnl_goods_help.html?...&tracking_number=79160190709297&refer_scene=aftersales
 *   实测 2026-11-19：curl 带 cookie GET 该 HTML（357KB），新单号出现 2 次，页面里只有一个 79 开头的单号。
 *
 * 因此不需要摸任何未知 JSON 接口 —— 直接用 cookie GET HTML + 正则抠 tracking_number，
 * 比调 api/asm/detail（参数校验失败）稳得多，也不依赖拼多多改接口。
 *
 * 零外部依赖（与 PddNative 同风格）：只用 JDK；失败一律返回空串，由调用方退回旧行为。
 */
object PddAfterSale {
    private const val TAG = "PddAfterSale"

    /** 售后详情 HTML 里 tracking_number= 后面就是新运单号（14 位数字，如 79160190709297） */
    private val NEW_WAYBILL = Regex("""tracking_number=([0-9]{10,18})""")

    /** 兜底：从「发货物流：中通快递 ... 79160190709297」这段文本里抠数字单号 */
    private val SHIP_WAYBILL = Regex("""发货物流[^0-9]{0,80}([0-9]{10,18})""")

    /** 售后 HTML 里新件的完整物流直链（带 after_sales_id / refer_scene=aftersales，能切到换货 tab） */
    private val EXCHANGE_URL = Regex("""url":"(psnl_goods_help\.html\?[^"]*tracking_number=[0-9]{10,18}[^"]*)"""")

    private const val CACHE_TTL_MS = 30 * 60_000L
    private data class Cached(val result: Result, val at: Long)
    private val stamped = ConcurrentHashMap<String, Cached>()

    data class Result(
        val waybill: String = "",
        /** 新件完整物流直链（带 after_sales_id / refer_scene=aftersales，能切到换货 tab） */
        val expressUrl: String = ""
    )

    /** 查换货新件（单号 + 完整直链）。同步调用（调用方已在后台线程）；失败返回空 Result。 */
    fun newWaybill(ctx: Context, orderSn: String, afterSalesId: String): Result =
        newWaybill(PddChannel.cookies(ctx), orderSn, afterSalesId)

    /** 直接用 cookie 串（供 inTransitScan 等无 Context 的热路径调用） */
    fun newWaybill(cookie: String, orderSn: String, afterSalesId: String): Result {
        if (orderSn.isEmpty() || afterSalesId.isEmpty()) return Result()
        val now = System.currentTimeMillis()
        stamped[orderSn]?.let { c ->
            if (now - c.at < CACHE_TTL_MS) return c.result
        }
        val r = fetch(cookie, orderSn, afterSalesId)
        stamped[orderSn] = Cached(r, now)
        if (r.waybill.isNotEmpty()) Log.i(TAG, "换货新单号 $orderSn → ${r.waybill}（售后 $afterSalesId，直链${if (r.expressUrl.isEmpty()) "无" else "有"}）")
        return r
    }

    /** 强制清缓存（重置取件码缓存时一并调用） */
    fun clear() {
        stamped.clear()
    }

    private fun fetch(ck: String, orderSn: String, afterSalesId: String): Result {
        if (ck.isEmpty()) return Result()
        val url = "https://mobile.yangkeduo.com/complaints_new_detail.html" +
                "?after_sales_id=$afterSalesId&order_sn=$orderSn"
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 12_000
            conn.readTimeout = 20_000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", PddChannel.BROWSER_UA)
            conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*")
            conn.setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
            conn.setRequestProperty("Accept-Encoding", "gzip")
            conn.setRequestProperty("Referer", "https://mobile.yangkeduo.com/orders.html")
            conn.setRequestProperty("Cookie", ck)
            val code = conn.responseCode
            if (code !in 200..299) {
                Log.w(TAG, "售后详情 HTTP $code（$orderSn）")
                return Result()
            }
            val stream = conn.inputStream ?: return Result()
            val gz = (conn.contentEncoding ?: "").contains("gzip", ignoreCase = true)
            val br = BufferedReader(InputStreamReader(if (gz) GZIPInputStream(stream) else stream, Charsets.UTF_8))
            val sb = StringBuilder()
            var line: String?
            // HTML 是一整行大文件；只读前 1MB 足够（新单号在 320KB 处）
            while (br.readLine().also { line = it } != null) {
                sb.append(line).append('\n')
                if (sb.length > 1_200_000) break
            }
            br.close()
            val html = sb.toString()
            // 单号：首选直链 tracking_number=；兜底「发货物流：X ... 数字」
            val wb = NEW_WAYBILL.find(html)?.groupValues?.getOrNull(1)
                ?: SHIP_WAYBILL.find(html)?.groupValues?.getOrNull(1)
                ?: ""
            // 新件完整直链：带 after_sales_id / refer_scene=aftersales，拼多多才会渲染换货 tab。
            // bundle 里的 URL 是 JSON 转义的（\u002F = /），还原后交给 PddTraceChannel 直接打开。
            val rawUrl = EXCHANGE_URL.find(html)?.groupValues?.getOrNull(1).orEmpty()
            val eu = rawUrl.replace("\\u002F", "/").replace("\\\\", "\\")
            Result(waybill = wb, expressUrl = eu)
        } catch (t: Throwable) {
            Log.w(TAG, "售后详情抓取失败 $orderSn: ${t.message}")
            Result()
        } finally {
            try { conn?.disconnect() } catch (t: Throwable) { SafeRun.w(TAG, t) }
        }
    }

    /** 从订单 JSON 里取 after_sales_id（顶层 after_sales 对象） */
    fun afterSalesIdOf(o: org.json.JSONObject): String =
        o.optJSONObject("after_sales")?.optString("after_sales_id")?.trim().orEmpty()
}
