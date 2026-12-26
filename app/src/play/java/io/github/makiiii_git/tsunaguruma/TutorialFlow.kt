package io.github.makiiii_git.tsunaguruma

/** チュートリアルのページ。並び順がそのまま表示の順番になる。 */
enum class TutorialPage { WELCOME, CAR, ACCESSIBILITY, NOTIFICATION, FINISH }

/** チュートリアルの進み方の決まり（端末に頼らず確かめられるように分けてある）。 */
object TutorialFlow {
    /** 保存した値が無い（まだ一度も開いていない）。 */
    const val NOT_STARTED = -1

    /** 最後まで見た、またはスキップした。 */
    const val DONE = -2

    /**
     * アプリを開いたときに出すページ。出さないなら null。
     *
     * - 途中で閉じたとき（設定アプリへ移って終了させられたときも含む）は、続きから出す
     * - チュートリアルが無かった版から更新した人には出さない（[alreadySetUp]）
     */
    fun pageOnLaunch(saved: Int, alreadySetUp: Boolean): TutorialPage? = when {
        saved == DONE -> null
        saved == NOT_STARTED -> if (alreadySetUp) null else TutorialPage.WELCOME
        else -> TutorialPage.entries.getOrNull(saved) ?: TutorialPage.WELCOME
    }

    fun next(page: TutorialPage): TutorialPage? = TutorialPage.entries.getOrNull(page.ordinal + 1)

    fun previous(page: TutorialPage): TutorialPage? = TutorialPage.entries.getOrNull(page.ordinal - 1)
}
