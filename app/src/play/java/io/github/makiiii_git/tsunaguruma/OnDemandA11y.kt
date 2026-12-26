package io.github.makiiii_git.tsunaguruma

import android.content.Context

/**
 * Google Play 版では「ユーザー補助を必要なときだけ ON にする」機能を持たない。
 *
 * アプリが自分のユーザー補助を切り替えると、Play のポリシー（許可のない設定変更や、
 * 保護機能の回避の禁止）に触れるおそれがあるため。WRITE_SECURE_SETTINGS も宣言しない。
 * GitHub 版の実装は src/github にある。
 */
object OnDemandA11y {
    @Suppress("UNUSED_PARAMETER")
    fun isActive(context: Context): Boolean = false

    @Suppress("UNUSED_PARAMETER")
    fun isEnabledInSettings(context: Context): Boolean = false

    @Suppress("UNUSED_PARAMETER")
    fun enable(context: Context): Boolean = false

    @Suppress("UNUSED_PARAMETER")
    fun disable(context: Context): Boolean = false
}
