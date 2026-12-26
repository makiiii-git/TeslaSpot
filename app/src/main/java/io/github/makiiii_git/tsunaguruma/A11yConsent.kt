package io.github.makiiii_git.tsunaguruma

import android.content.Context

/**
 * ユーザー補助を使う前の説明と同意（Google Play のポリシーで必須）。
 * 同意するまでは、ユーザー補助が ON になっていても操作しない。
 *
 * GitHub 版では求めない（説明は README と設定画面にある）。
 */
object A11yConsent {
    fun isGiven(context: Context): Boolean =
        !BuildConfig.A11Y_CONSENT_REQUIRED || Prefs(context).a11yConsent
}
