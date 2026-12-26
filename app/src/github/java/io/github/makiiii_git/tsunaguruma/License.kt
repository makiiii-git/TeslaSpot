package io.github.makiiii_git.tsunaguruma

import android.content.Context

/** GitHub 版はすべて無料で、回数の制限も無い。Google Play 版は src/play にある。 */
@Suppress("UNUSED_PARAMETER")
object License {
    fun canAutoRun(context: Context): Boolean = true
    fun onAutoTurnedOn(context: Context) = Unit
}
