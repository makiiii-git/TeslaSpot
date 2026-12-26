package io.github.makiiii_git.tsunaguruma

/** 配布先ごとに違うクラス。 */
object Edition {
    /** 動作ログを残して、画面に出すか。リリース版では残さない（開発用のビルドだけ）。 */
    val KEEPS_LOG = BuildConfig.DEBUG

    val a11yService: Class<out HotspotAccessibilityService> = HotspotAccessibilityService::class.java
}
