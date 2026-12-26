package io.github.makiiii_git.tsunaguruma

import android.content.Context

/** 無料で使える回数の決まり（端末に頼らず確かめられるように分けてある）。 */
object FreeUse {
    /** 無料で自動 ON にできる回数。 */
    const val LIMIT = 5

    fun remaining(used: Int): Int = (LIMIT - used).coerceIn(0, LIMIT)

    fun canAutoRun(used: Int, purchased: Boolean): Boolean = purchased || remaining(used) > 0
}

/**
 * 自動 ON を使えるか。車とつながって [FreeUse.LIMIT] 回 ON にした後は、プレミアムの購入が要る。
 *
 * - 数えるのは、自動で実際に ON にできたときだけ。失敗・はじめから ON・「今すぐテスト」は数えない
 * - 購入しているかどうかは [Premium] が Google Play に尋ね、結果をここに残す。
 *   車とつながったときは残した結果だけを見るので、圏外でも動く
 */
object License {
    private fun sp(context: Context) =
        context.applicationContext.getSharedPreferences("license", Context.MODE_PRIVATE)

    fun isPurchased(context: Context): Boolean = sp(context).getBoolean("purchased", false)

    fun setPurchased(context: Context, purchased: Boolean) {
        if (isPurchased(context) == purchased) return
        sp(context).edit().putBoolean("purchased", purchased).apply()
        Prefs(context).log(if (purchased) "プレミアムが有効になりました" else "プレミアムが無効になりました")
        if (purchased) Coordinator.onUnlocked(context)
    }

    private fun used(context: Context): Int = sp(context).getInt("used", 0)

    fun remaining(context: Context): Int = FreeUse.remaining(used(context))

    fun canAutoRun(context: Context): Boolean = FreeUse.canAutoRun(used(context), isPurchased(context))

    fun onAutoTurnedOn(context: Context) {
        if (isPurchased(context)) return
        sp(context).edit().putInt("used", used(context) + 1).apply()
        val left = remaining(context)
        Prefs(context).log("無料で使える残り: $left 回")
        if (left == 0) Notifier.showPurchaseNeeded(context)
    }
}
