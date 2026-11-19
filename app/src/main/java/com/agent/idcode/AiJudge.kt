package com.agent.idcode

import android.content.Context
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * ★ v1.4.34：**AI 大模型识别取件码**（对齐上游 1.4.5 的 AiPicker，按其行为重写）。
 *
 * ## 为什么要有它
 * [NotifyRules] 的正则再全，也只是「人先想得到的写法」：
 * 驿小歌唱 `SF-5-5613`、某驿站写「凭 5-3 号格口自取」、快递员发「放门口鞋柜了」…
 * 每来一种新写法就得改一次正则。模型这条腿不追求 100% 准，只求**兜住正则兜不住的那部分**，
 * 判错的代价由三道闸兜着（见下）。
 *
 * ## 三道闸（缺一不可）
 *  1. **只在正则没抠到码时**才问模型 —— 正则已经拿到码就绝不调接口（省钱、也避免模型改坏）。
 *  2. 模型给的码必须过 [plausibleCode]：形态合法 + 不是手机号/日期/运单号。
 *  3. 落盘仍走 [NotifyCodeSink.persist]：屏蔽名单、作废码、同码去重、同单号冲突，
 *     一条都不少 —— 模型只是**多一个来源**，不是多一条捷径。
 *
 * ## 隐私
 * - 只把**当前这一条**通知的标题+正文发出去（截断 1200 字），不问历史、不传通讯录；
 * - 是否发送由用户总开关控制，且只对 [NotifyPrefs] 白名单里勾选的 App 生效；
 * - API Key 不明文落盘：`files/ai_key.dat` 里按 `(i*31)&255 ^ 90` 异或存，读取时还原。
 *
 * ## 与上游的差别
 * 上游把结果写成 `src="ai"`；本仓库的取件码页/流体云/小组件全部只认 `src="ntf"` 这条链，
 * 为不改任何既有 UI 与判据，这里一律写 `src="ntf"` + `platform=<平台id>`，
 * 页面上显示成「通知·拼多多」，与纯正则抓到的完全同构。
 */
object AiJudge {

    private const val TAG = "AiJudge"

    /** 单线程串行：通知连发时不并发打模型（省额度、也保证日志顺序） */
    val executor: java.util.concurrent.ExecutorService by lazy {
        java.util.concurrent.Executors.newSingleThreadExecutor { r ->
            Thread(r, "ai-judge").apply {
                isDaemon = true
                priority = Thread.MIN_PRIORITY
            }
        }
    }

    private const val PREF = "ai_config"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_PROVIDER = "provider"
    private const val KEY_BASE_URL = "base_url"
    private const val KEY_MODEL = "model"
    private const val KEY_CUSTOM_NAME = "custom_name"
    private const val KEY_FILE = "ai_key.dat"

    /** 同一段通知 30 秒内只问一次（上游同款） */
    private const val DEDUPE_MS = 30_000L
    private const val CACHE_MAX = 64

    /** 通知正文最长送去多少字 —— 取件通知都很短，1200 足够，也省 token */
    private const val TEXT_LIMIT = 1200

    /** 内置预设（选「自定义」时全部手填） */
    data class Preset(val key: String, val label: String, val baseUrl: String, val model: String)

    val PRESETS = listOf(
        Preset("deepseek", "DeepSeek", "https://api.deepseek.com/v1", "deepseek-chat"),
        Preset("custom", "自定义", "", "")
    )

    data class Config(
        val enabled: Boolean,
        val provider: String,
        val baseUrl: String,
        val model: String,
        val apiKey: String,
        val customName: String = ""
    ) {
        /** 三个必填项齐了才允许调接口 */
        fun ready(): Boolean = baseUrl.isNotBlank() && model.isNotBlank() && apiKey.isNotBlank()

        fun displayName(): String =
            if (provider == "custom") customName.ifBlank { "自定义" }
            else PRESETS.firstOrNull { it.key == provider }?.label ?: provider
    }

    data class Verdict(
        val status: String,
        val code: String,
        val address: String,
        val confidence: Double,
        val reason: String
    ) {
        val isPickup: Boolean get() = status == "pickup"
    }

    // ---------------- 配置读写 ----------------

    private fun sp(ctx: Context) = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)

    fun config(ctx: Context): Config {
        val p = sp(ctx)
        val provider = p.getString(KEY_PROVIDER, "deepseek").orEmpty().ifBlank { "deepseek" }
        val preset = PRESETS.firstOrNull { it.key == provider } ?: PRESETS[0]
        return Config(
            enabled = p.getBoolean(KEY_ENABLED, false),
            provider = provider,
            baseUrl = p.getString(KEY_BASE_URL, preset.baseUrl).orEmpty().ifBlank { preset.baseUrl },
            model = p.getString(KEY_MODEL, preset.model).orEmpty().ifBlank { preset.model },
            apiKey = readKey(ctx),
            customName = p.getString(KEY_CUSTOM_NAME, "").orEmpty()
        )
    }

    fun save(ctx: Context, cfg: Config) {
        sp(ctx).edit()
            .putBoolean(KEY_ENABLED, cfg.enabled)
            .putString(KEY_PROVIDER, cfg.provider)
            .putString(KEY_BASE_URL, cfg.baseUrl.trim())
            .putString(KEY_MODEL, cfg.model.trim())
            .putString(KEY_CUSTOM_NAME, cfg.customName.trim())
            .apply()
        writeKey(ctx, cfg.apiKey.trim())
    }

    fun enabled(ctx: Context): Boolean = sp(ctx).getBoolean(KEY_ENABLED, false)

    /** 设置页右侧那行状态文案 */
    fun statusText(ctx: Context): String {
        val c = config(ctx)
        return when {
            !c.enabled -> "已关闭"
            !c.ready() -> "缺 Key / 地址"
            else -> "已开启 · ${c.displayName()}"
        }
    }

    private fun keyFile(ctx: Context) = File(ctx.filesDir, KEY_FILE)

    /** 与上游同款异或，避免 Key 以明文躺在 files 目录里 */
    private fun readKey(ctx: Context): String = try {
        val f = keyFile(ctx)
        if (!f.exists()) "" else {
            val b = f.readBytes()
            val out = ByteArray(b.size) { i -> (b[i].toInt() xor (((i * 31) and 255) xor 90)).toByte() }
            String(out, Charsets.UTF_8)
        }
    } catch (t: Throwable) {
        SafeRun.w(TAG, t)
        ""
    }

    private fun writeKey(ctx: Context, key: String) {
        try {
            val f = keyFile(ctx)
            if (key.isEmpty()) {
                f.delete()
                return
            }
            val b = key.toByteArray(Charsets.UTF_8)
            f.writeBytes(ByteArray(b.size) { i -> (b[i].toInt() xor (((i * 31) and 255) xor 90)).toByte() })
        } catch (t: Throwable) {
            SafeRun.w(TAG, t)
        }
    }

    // ---------------- 去重 ----------------

    private val recent = object : LinkedHashMap<String, Long>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean =
            size > CACHE_MAX
    }

    /** 同一段通知 30 秒内问过一次就不再问（模型调用有延迟，重复问只会重复扣费） */
    fun shouldSkip(text: String, now: Long = System.currentTimeMillis()): Boolean = synchronized(recent) {
        val k = text.trim().take(200)
        val last = recent[k]
        if (last != null && now - last < DEDUPE_MS) return true
        recent[k] = now
        false
    }

    // ---------------- 码形态 ----------------

    /**
     * 模型给的码是否可信（上游 `f()` 的同等口径 + 我们自己的 [NotifyRules.plausible]）。
     *
     * 上游那条「含横杠、或数字位数 < 12」是关键：12 位以上纯数字几乎都是运单号，
     * 模型偶尔会把运单号当码抄回来，必须在这里挡掉。
     */
    fun plausibleCode(code: String): Boolean {
        val c = code.trim().replace(" ", "")
        if (c.isEmpty() || c.length > 20) return false
        if (!Regex("""^[0-9A-Za-z]+(?:-[0-9A-Za-z]+){0,3}$""").matches(c)) return false
        if (c.none { it.isDigit() }) return false
        val digits = c.count { it.isDigit() }
        if (!c.contains('-') && digits >= 12) return false
        return NotifyRules.plausible(c)
    }

    // ---------------- 判定 ----------------

    private const val SYSTEM_PROMPT = """你是一个快递取件通知识别助手。

## 任务
判断下面这条手机通知是不是「包裹已经到了、现在就能去取」的取件通知。只返回 JSON，不要任何其他文字。

## 判定标准
status = "pickup" 的情况（包裹已到点、现在可以去取）：
- 通知告知包裹已到达某个地点，要求或提示去取件
- 通知里带取件码 / 取货码 / 提货码 / 格口码
- 快递柜、驿站、代收点、自提点发来的到件提醒
- 快递员发来「包裹放在某处了」的放置位置通知

status = "not_pickup" 的情况（以下 5 类一律不是）：
- 快递物流状态更新（下单、已发货、运输中、派送中、清关中、异常提醒，即便出现「已到达某中转站」也不是取件通知）
- 电商订单状态通知（待付款、待发货、已发货、订单取消、退款到账）
- 签收确认（快件已被人签收、已取走、已放入柜但已被取出的回执）
- 广告 / 营销 / 促销 / 优惠券 / 拉新活动
- 验证码、登录提醒、账号安全提醒

status = "unknown" 的情况：内容残缺、看不出和包裹有关，或无法判断。

## 提取规则
- address：抄出完整的取货地点，要能让人找到地方的那一段（例：XX市XX区XX路XX号 菜鸟驿站、XX小区北门3号快递柜）。通知只写了品牌名（如「菜鸟驿站」「丰巢」）不带地点时，就填这一句，不要自己补地名。
- code：抄出通知里确实印着的取件码，例：8-2-6023、1234、A12、58867。
- code 允许为空。通知里没写取件码（例如只让你凭手机号取、或只给了格口号），就填 ""，绝对不许编一个出来。
- 不许把订单号、运单号、手机号、金额、时间、货架号当成取件码。纯数字且超过 12 位的几乎都是运单号，不是取件码。
- confidence：你对 status 的把握，0 到 1 之间的小数。
- reason：一句中文说明理由，不超过 30 字。
- 只能依据通知原文，不许用你自己的知识补充地理位置或猜测。

## 输出格式
{"status":"pickup","code":"取件码","address":"取货地点","confidence":0.95,"reason":"理由"}
{"status":"not_pickup","code":"","address":"","confidence":0.95,"reason":"理由"}
{"status":"unknown","code":"","address":"","confidence":0.3,"reason":"理由"}

再次强调：只输出那一个 JSON 对象本身，不要 markdown 代码块，不要任何前后说明。"""

    /**
     * 问一次模型。**阻塞调用**，必须在后台线程跑（[IdNotifyListener] 用的是单线程池）。
     * @return 解析成功返回 [Verdict]；没配置/网络失败/回复不合法返回 null
     */
    fun judge(ctx: Context, text: String): Verdict? {
        val cfg = config(ctx)
        if (!cfg.enabled) return null
        if (!cfg.ready()) {
            Log.i(TAG, "AI 未配置完整（地址/模型/Key），跳过")
            return null
        }
        val body = text.trim().take(TEXT_LIMIT)
        if (body.isEmpty()) return null
        if (shouldSkip(body)) {
            Log.i(TAG, "30 秒内同一段通知已问过，跳过")
            return null
        }
        val t0 = System.currentTimeMillis()
        var raw = post(ctx, cfg, body, jsonMode = true)
        // 上游同款：服务端不认 response_format 会回 400 ⇒ 去掉它再问一次
        if (raw.first == 400) {
            Log.i(TAG, "服务端不认 response_format（400），降级重试一次")
            raw = post(ctx, cfg, body, jsonMode = false)
        }
        val code = raw.first
        val resp = raw.second
        if (code !in 200..299) {
            Log.w(TAG, "AI 请求失败：HTTP $code ${whyOf(code)} ${resp.take(200)}")
            return null
        }
        val v = parse(resp) ?: run {
            Log.w(TAG, "AI 回复不是合法 JSON：${resp.take(200)}")
            null
        }
        Log.i(
            TAG,
            "AI 判定 status=${v?.status} code=${v?.code.orEmpty()} conf=${v?.confidence} " +
                    "(${System.currentTimeMillis() - t0}ms) 理由=${v?.reason.orEmpty()}"
        )
        return v
    }

    private fun whyOf(http: Int): String = when (http) {
        401 -> "API Key 无效或已过期"
        403 -> "没有权限调用这个模型"
        404 -> "接口地址不对（要带 /v1）"
        429 -> "限流/额度用尽"
        else -> "接口异常"
    }

    private fun post(
        ctx: Context,
        cfg: Config,
        text: String,
        jsonMode: Boolean
    ): Pair<Int, String> {
        var conn: HttpURLConnection? = null
        return try {
            val url = cfg.baseUrl.trimEnd('/') + "/chat/completions"
            conn = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 25_000
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Accept", "application/json")
                setRequestProperty("Authorization", "Bearer ${cfg.apiKey}")
            }
            val payload = JSONObject().apply {
                put("model", cfg.model)
                put("messages", JSONArray().apply {
                    put(JSONObject().put("role", "system").put("content", SYSTEM_PROMPT))
                    put(JSONObject().put("role", "user").put("content", text))
                })
                put("stream", false)
                put("temperature", 0.0)
                put("max_tokens", 400)
                if (jsonMode) put("response_format", JSONObject().put("type", "json_object"))
            }.toString()
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val out = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            code to out
        } catch (t: Throwable) {
            SafeRun.w(TAG, t)
            0 to (t.message ?: "")
        } finally {
            try {
                conn?.disconnect()
            } catch (_: Throwable) {
            }
        }
    }

    /** 从回复里抠出 JSON。模型偶尔会套一层 ```json 代码块或加一句前言，这里都能容忍。 */
    fun parse(resp: String): Verdict? {
        // ★★ v1.4.34 实测修正：OpenAI 兼容接口回的是包装体
        //   `{"choices":[{"message":{"content":"{...}"}}]}` ——
        //   原来直接对整包取「第一个 { 到最后一个 }」，解析出来的是包装体本身 ⇒
        //   status 全空（真机 mock 一跑就暴露）。现在先剥一层 choices。
        val root = jsonObjectOf(resp) ?: return null
        val inner = root.optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            .orEmpty()
        val o = if (inner.isNotBlank()) jsonObjectOf(inner) ?: return null else root
        return try {
            var status = o.optString("status").trim().lowercase()
            // 上游实测：有的模型回 "notpickup"（少个下划线）
            if (status == "notpickup") status = "not_pickup"
            val code = o.optString("code").trim()
            Verdict(
                status = status,
                code = if (plausibleCode(code)) code else "",
                address = o.optString("address").trim().take(60),
                confidence = o.optDouble("confidence", 0.0),
                reason = o.optString("reason").trim().take(40)
            )
        } catch (t: Throwable) {
            SafeRun.w(TAG, t)
            null
        }
    }

    /**
     * 从任意文本里取出**第一个完整的 JSON 对象**（按大括号配对，跳过字符串里的括号）。
     * 不能用 `第一个 { 到最后一个 }` —— 包装体里嵌着对象，那样切出来的是外层。
     */
    private fun jsonObjectOf(s: String): JSONObject? {
        val start = s.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inStr = false
        var esc = false
        for (i in start until s.length) {
            val c = s[i]
            if (inStr) {
                when {
                    esc -> esc = false
                    c == '\\' -> esc = true
                    c == '"' -> inStr = false
                }
            } else {
                when (c) {
                    '"' -> inStr = true
                    '{' -> depth++
                    '}' -> {
                        depth--
                        if (depth == 0) {
                            return try {
                                JSONObject(s.substring(start, i + 1))
                            } catch (t: Throwable) {
                                SafeRun.w(TAG, t)
                                null
                            }
                        }
                    }
                }
            }
        }
        return null
    }
}
