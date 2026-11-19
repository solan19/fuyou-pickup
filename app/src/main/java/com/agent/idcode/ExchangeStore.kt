package com.agent.idcode

import android.content.Context
import org.json.JSONArray

/**
 * ★★ v1.4.36：当前处于「换货/补寄进行中」的订单号集合。
 *
 * 为什么需要它：
 *   一个换货单的旧件和新件**共用订单号**，只是运单号/取件码不同。
 *   旧件的取件码（如 444-29-8006）会残留在缓存里被各条链反复写回，
 *   展示层必须有办法把它挡住 —— 否则用户拿旧码白跑驿站。
 *
 * 是谁写的：[PddNative.inTransitScan] 每轮扫描时更新：识别到换货进行中的单就 mark，
 *   同一订单不再换货时 unmark（换货完成后新码会正常显示）。
 * 是谁读的：[PickupGate.aliveEntries] —— 取件码展示的唯一裁决出口，
 *   四条链（首页/取件码页/流体云/小组件）共用，一处拦截处处生效。
 *
 * SP 存 JSON 数组，量很小（通常 0~2 条），读写都是同步内存操作。
 */
object ExchangeStore {
    private const val PREFS = "idcode_prefs"
    private const val KEY = "exchange_in_progress_orders"

    @Synchronized
    fun mark(ctx: Context, orderSn: String) {
        if (orderSn.isBlank()) return
        val set = load(ctx)
        if (set.add(orderSn)) save(ctx, set)
    }

    @Synchronized
    fun unmark(ctx: Context, orderSn: String) {
        if (orderSn.isBlank()) return
        val set = load(ctx)
        if (set.remove(orderSn)) save(ctx, set)
    }

    @Synchronized
    fun isExchange(ctx: Context, orderSn: String): Boolean =
        load(ctx).contains(orderSn)

    @Synchronized
    fun all(ctx: Context): Set<String> = load(ctx).toSet()

    private fun load(ctx: Context): MutableSet<String> {
        val out = LinkedHashSet<String>()
        try {
            val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "") ?: ""
            if (raw.isBlank()) return out
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val s = arr.optString(i)
                if (s.isNotBlank()) out.add(s)
            }
        } catch (t: Throwable) {
            SafeRun.w("ExchangeStore", t)
        }
        return out
    }

    private fun save(ctx: Context, set: Set<String>) {
        try {
            val arr = JSONArray()
            for (s in set) arr.put(s)
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, arr.toString()).apply()
        } catch (t: Throwable) {
            SafeRun.w("ExchangeStore", t)
        }
    }
}
