package io.github.makiiii_git.tsunaguruma

/** 配布先ごとに違うクラス。 */
object Edition {
    /** 動作ログを残して、画面に出すか。 */
    const val KEEPS_LOG = true

    val a11yService: Class<out HotspotAccessibilityService> =
        io.github.makiiii_git.teslaspot.HotspotAccessibilityService::class.java
}
