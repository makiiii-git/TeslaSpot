package io.github.makiiii_git.tsunaguruma

import android.content.Context
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 設定と状態の保存先。プロセスが落ちても「接続中かどうか」を覚えておくために使う。 */
class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences(BuildConfig.PREFS_NAME, Context.MODE_PRIVATE)

    /** CompanionDeviceManager の関連付け ID。未登録なら -1。 */
    var associationId: Int
        get() = sp.getInt("association_id", -1)
        set(v) = sp.edit().putInt("association_id", v).apply()

    var carAddress: String?
        get() = sp.getString("car_address", null)
        set(v) = sp.edit().putString("car_address", v).apply()

    var carName: String?
        get() = sp.getString("car_name", null)
        set(v) = sp.edit().putString("car_name", v).apply()

    /** 自動 ON を有効にするか（一時的に止めたいとき用）。 */
    var enabled: Boolean
        get() = sp.getBoolean("enabled", true)
        set(v) = sp.edit().putBoolean("enabled", v).apply()

    /**
     * 車から切断した後、何分たったら OFF にするか。
     * [OFF_NEVER] は OFF にしない（初期値）、0 はすぐ。
     * v0.5.0 までの「車から切断したら OFF にする」（ON/OFF）が ON なら「すぐ」として引き継ぐ。
     */
    var turnOffDelayMin: Int
        get() = when {
            sp.contains("turn_off_delay_min") -> sp.getInt("turn_off_delay_min", OFF_NEVER)
            sp.getBoolean("turn_off_on_disconnect", false) -> 0
            else -> OFF_NEVER
        }
        set(v) = sp.edit().putInt("turn_off_delay_min", v).remove("turn_off_on_disconnect").apply()

    /** 切断後に OFF にする予約が入っているか（再接続で取り消したことをログに出すため）。 */
    var turnOffScheduled: Boolean
        get() = sp.getBoolean("turn_off_scheduled", false)
        set(v) = sp.edit().putBoolean("turn_off_scheduled", v).apply()

    /**
     * ユーザー補助を必要なときだけ ON にするか（adb や Shizuku で許可したときだけ効く）。
     * 許可すればそのまま使えるように、初期値は ON。
     */
    var onDemandA11y: Boolean
        get() = sp.getBoolean("on_demand_a11y", true)
        set(v) = sp.edit().putBoolean("on_demand_a11y", v).apply()

    /** ユーザー補助の説明に同意したか（[A11yConsent]）。 */
    var a11yConsent: Boolean
        get() = sp.getBoolean("a11y_consent", false)
        set(v) = sp.edit().putBoolean("a11y_consent", v).putBoolean("a11y_consent_asked", true).apply()

    /** 説明を出して、同意するかどうかの答えをもらったか。 */
    val a11yConsentAsked: Boolean
        get() = sp.getBoolean("a11y_consent_asked", false)

    /** 今、車とつながっているか。 */
    var carPresent: Boolean
        get() = sp.getBoolean("car_present", false)
        set(v) = sp.edit().putBoolean("car_present", v).apply()

    /** 最後に接続を受け取った時刻（重複した知らせを見分けるため）。 */
    var connectedAt: Long
        get() = sp.getLong("connected_at", 0L)
        set(v) = sp.edit().putLong("connected_at", v).apply()

    /** この接続のあいだに、もう ON にしたか（同じ接続中に何度も設定画面を開かないため）。 */
    var doneThisConnection: Boolean
        get() = sp.getBoolean("done_this_connection", false)
        set(v) = sp.edit().putBoolean("done_this_connection", v).apply()

    /**
     * この接続で自動の操作をしてよいか。つながったときに [License] で決める。
     * 無料の最後の 1 回でも、切断後の OFF まで動かすために、接続ごとに覚えておく。
     */
    var allowedThisConnection: Boolean
        get() = sp.getBoolean("allowed_this_connection", true)
        set(v) = sp.edit().putBoolean("allowed_this_connection", v).apply()

    /**
     * 自動で見つけられない機種のための、スイッチの表示名（例: 「モバイルホットスポット」）。
     * 空なら組み込みの候補で探す。
     */
    var customLabel: String
        get() = sp.getString("custom_label", "") ?: ""
        set(v) = sp.edit().putString("custom_label", v.trim()).apply()

    val log: String
        get() = sp.getString("log", "") ?: ""

    fun log(message: String) {
        if (!Edition.KEEPS_LOG) return
        val stamp = SimpleDateFormat("MM/dd HH:mm:ss", Locale.JAPAN).format(Date())
        val lines = (listOf("$stamp  $message") + log.lines().filter { it.isNotBlank() }).take(MAX_LOG_LINES)
        sp.edit().putString("log", lines.joinToString("\n")).apply()
    }

    fun clearCar() {
        sp.edit()
            .remove("association_id")
            .remove("car_address")
            .remove("car_name")
            .putBoolean("car_present", false)
            .putBoolean("done_this_connection", false)
            .apply()
    }

    companion object {
        private const val MAX_LOG_LINES = 40

        /** [turnOffDelayMin]: OFF にしない。 */
        const val OFF_NEVER = -1

        /** [turnOffDelayMin] で選べる値。 */
        val OFF_DELAY_CHOICES = listOf(OFF_NEVER, 0, 1, 3, 5, 10)

        fun describeOffDelay(min: Int): String = when (min) {
            OFF_NEVER -> "OFF にしない"
            0 -> "すぐ"
            else -> "$min 分後"
        }
    }
}
