package io.github.makiiii_git.tsunaguruma

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.provider.Settings
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

/** 配布先ごとに違う画面の部品。GitHub 版だけの機能をここにまとめる。 */
class EditionUi(private val activity: MainActivity) {

    private val prefs = Prefs(activity)
    private lateinit var onDemandSwitch: Switch
    private lateinit var onDemandText: TextView
    private lateinit var updateText: TextView
    private lateinit var updateButton: Button
    private var updateState: Updater.State? = null

    /** チュートリアルは Google Play 版だけ。 */
    val isTutorialShowing: Boolean get() = false

    /** ユーザー補助が ON になった後も、設定を開くボタンを残すか。GitHub 版は「必要なときだけ ON」があるので残さない。 */
    val keepsA11yButton: Boolean get() = false

    @Suppress("UNUSED_PARAMETER")
    fun addA11yNote(column: LinearLayout) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun showTutorialOnLaunch(root: FrameLayout) = Unit

    fun onResume() {
        if (updateState == null && Updater.shouldAutoCheck(activity)) Updater.check(activity, ::onUpdateState)
    }

    fun refresh() {
        val canControl = OnDemandA11y.canControl(activity)
        val onDemand = OnDemandA11y.isActive(activity)
        onDemandSwitch.isEnabled = canControl
        onDemandSwitch.isChecked = onDemand
        onDemandText.text = when {
            !canControl ->
                "PayPay など、ユーザー補助が ON だと起動しないアプリ向けです。" +
                    "PC から次のコマンドで 1 回だけ許可すると使えます（README 参照）:\n" +
                    "adb shell pm grant ${activity.packageName} android.permission.WRITE_SECURE_SETTINGS"
            onDemand ->
                "普段はユーザー補助を OFF にしておき、アクセス ポイントを操作する数秒だけ ON にします。"
            else ->
                "OFF のあいだは、ユーザー補助を常に ON にしておきます。"
        } + if (onDemand && prefs.associationId < 0) {
            "\n⚠️ 車が「Bluetooth 検知のみ」で登録されています。この方法では接続を検知できないので、車を登録し直してください。"
        } else {
            ""
        }
    }

    // ---- サイドロードの案内 -----------------------------------------------------

    fun addSideloadHelp(column: LinearLayout) {
        column.addView(activity.button("アプリ情報を開く（制限付き設定の許可）") {
            activity.toast("右上の ︙ →「制限付き設定を許可」")
            activity.startActivity(
                Intent(
                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.fromParts("package", activity.packageName, null),
                ),
            )
        })
    }

    // Google Play 版だけの部品
    @Suppress("UNUSED_PARAMETER")
    fun addPremium(column: LinearLayout) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun addFooter(column: LinearLayout) = Unit

    // ---- ユーザー補助を必要なときだけ ON ---------------------------------------------

    fun addOnDemand(column: LinearLayout) {
        onDemandSwitch = Switch(activity).apply {
            text = "ユーザー補助を必要なときだけ ON にする"
            textSize = 16f
            setPadding(0, activity.dp(4), 0, 0)
            setOnCheckedChangeListener { _, checked -> onOnDemandChanged(checked) }
        }
        column.addView(onDemandSwitch)
        onDemandText = TextView(activity).apply {
            textSize = 13f
            setTextIsSelectable(true)
            setPadding(0, 0, 0, activity.dp(12))
        }
        column.addView(onDemandText)
    }

    private fun onOnDemandChanged(checked: Boolean) {
        // refresh() で表示を合わせたときにも呼ばれるので、変わったときだけ動かす
        if (!OnDemandA11y.canControl(activity) || checked == prefs.onDemandA11y) return
        prefs.onDemandA11y = checked
        if (checked) {
            prefs.log("ユーザー補助を必要なときだけ ON にします")
            Coordinator.releaseIfIdle(activity)
        } else {
            prefs.log("ユーザー補助を常に ON にします")
            OnDemandA11y.enable(activity)
        }
        activity.refresh()
    }

    // ---- アップデート -----------------------------------------------------------

    fun addUpdate(column: LinearLayout) {
        column.addView(TextView(activity).apply {
            text = "アップデート"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, activity.dp(16), 0, activity.dp(4))
        })
        updateText = TextView(activity).apply { text = "現在のバージョン: v${Updater.currentVersion}" }
        column.addView(updateText)
        updateButton = activity.button("アップデートを確認") { onUpdateButton() }
        column.addView(updateButton)
    }

    private fun onUpdateButton() {
        when (val s = updateState) {
            // ダウンロードとインストールはブラウザと Android のインストーラーに任せる
            is Updater.State.Available -> openReleasePage(s.release.pageUrl)
            Updater.State.Checking -> Unit
            else -> Updater.check(activity, ::onUpdateState)
        }
    }

    private fun openReleasePage(url: String) {
        try {
            activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            activity.toast("ブラウザを開けませんでした")
        }
    }

    private fun onUpdateState(state: Updater.State) {
        updateState = state
        if (activity.isDestroyed) return
        val current = "現在のバージョン: v${Updater.currentVersion}"
        updateButton.isEnabled = state !is Updater.State.Checking
        when (state) {
            Updater.State.Checking -> {
                updateText.text = "$current\n確認しています…"
                updateButton.text = "確認中…"
            }
            Updater.State.UpToDate -> {
                updateText.text = "$current\n最新です"
                updateButton.text = "アップデートを確認"
            }
            is Updater.State.Available -> {
                val notes = state.release.notes.trim().take(300)
                updateText.text = "$current\n新しいバージョン v${state.release.version} があります。" +
                    "ブラウザで APK をダウンロードして開くと、上書きでインストールできます" +
                    if (notes.isNotEmpty()) "\n\n$notes" else ""
                updateButton.text = "v${state.release.version} のダウンロードページを開く"
            }
            is Updater.State.Failed -> {
                updateText.text = "$current\n${state.message}"
                updateButton.text = "もう一度確認"
            }
        }
    }
}
