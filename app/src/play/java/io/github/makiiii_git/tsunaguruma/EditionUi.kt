package io.github.makiiii_git.tsunaguruma

import android.app.AlertDialog
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

/**
 * 配布先ごとに違う画面の部品。Google Play 版だけの部品（チュートリアル・プレミアム・プライバシーポリシー）をここにまとめる。
 *
 * GitHub 版にあって、ここに無いもの:
 *   - アップデートの確認: Play 以外からの更新は禁止されている（更新は Play に任せる）
 *   - ユーザー補助の自動 ON/OFF を PC から許可する案内: 代わりに、上級者向けの設定から Shizuku で許可する（[ShizukuGrant]）
 *   - 「制限付き設定を許可」の案内: Play から入れたアプリには要らない
 */
class EditionUi(private val activity: MainActivity) {

    private val prefs = Prefs(activity)
    private lateinit var a11yNote: TextView
    private lateinit var volumeKeyButton: Button
    private lateinit var onDemandSwitch: Switch
    private lateinit var onDemandText: TextView
    private lateinit var shizukuButton: Button
    private lateinit var premiumText: TextView
    private lateinit var buyButton: Button
    private lateinit var restoreButton: Button
    private var price: String? = null
    private val tutorial = Tutorial(activity)

    val isTutorialShowing: Boolean get() = tutorial.isShowing

    /** ユーザー補助が ON だと起動しないアプリ（PayPay など）のために OFF にしたいとき、いつでも設定を開けるように、ボタンを残す。 */
    val keepsA11yButton: Boolean get() = true

    fun addA11yNote(column: LinearLayout) {
        a11yNote = TextView(activity).apply {
            text = "ユーザー補助が ON だと起動しないアプリがあります（PayPay や一部の銀行アプリなど）。" +
                "そのときは、上のボタンからツナグルマのユーザー補助を OFF にしてください。" +
                "OFF のあいだは自動で動かないので、使い終わったら ON に戻してください。"
            textSize = 13f
            setPadding(0, 0, 0, activity.dp(4))
        }
        column.addView(a11yNote)
        volumeKeyButton = activity.button("音量キーで ON / OFF する方法") { showVolumeKeyHelp() }
        column.addView(volumeKeyButton)
    }

    /** Android 標準のユーザー補助のショートカット。許可は要らず、設定するのは利用者（アプリからは設定できない）。 */
    private fun showVolumeKeyHelp() {
        AlertDialog.Builder(activity)
            .setTitle("音量キーで ON / OFF する")
            .setMessage(
                "音量の大と小のボタンを同時に長押しして、ツナグルマのユーザー補助を ON / OFF できます。" +
                    "Android に元からある機能です。\n\n" +
                    "■ 設定（最初の 1 回だけ）\n" +
                    "1. 下の「設定を開く」を押す\n" +
                    "2. 「ダウンロードしたアプリ」の中の「${activity.getString(R.string.a11y_label)}」を選ぶ\n" +
                    "3. 「…のショートカット」の文字のところを押す（許可の確認が出たら「許可」を押す）\n" +
                    "4. 「音量ボタン」にチェックを入れる\n\n" +
                    "■ 使い方\n" +
                    "・PayPay などを使う前に、音量の大と小を同時に数秒長押しして OFF にする\n" +
                    "・使い終わったら、もう一度長押しして ON に戻す\n\n" +
                    "⚠️ ON に戻し忘れると、車とつながってもテザリングは自動で ON になりません。\n\n" +
                    "項目の名前や場所は、機種によって違うことがあります。",
            )
            .setPositiveButton("設定を開く") { _, _ -> activity.onA11yButton() }
            .setNegativeButton("閉じる", null)
            .show()
    }

    fun showTutorialOnLaunch(root: FrameLayout) = tutorial.showOnLaunch(root)

    @Suppress("UNUSED_PARAMETER")
    fun addSideloadHelp(column: LinearLayout) = Unit

    // ---- 上級者向け: ユーザー補助を必要なときだけ ON -----------------------------------

    fun addOnDemand(column: LinearLayout) {
        column.addView(TextView(activity).apply {
            text = "上級者向け"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, activity.dp(8), 0, activity.dp(4))
        })
        onDemandSwitch = Switch(activity).apply {
            text = "ユーザー補助を必要なときだけ ON にする"
            textSize = 16f
            setOnCheckedChangeListener { _, checked -> onOnDemandChanged(checked) }
        }
        column.addView(onDemandSwitch)
        onDemandText = TextView(activity).apply { textSize = 13f }
        column.addView(onDemandText)
        shizukuButton = activity.button("Shizuku で設定する") { showShizuku() }
        column.addView(shizukuButton)
    }

    private fun refreshOnDemand() {
        val canControl = OnDemandA11y.canControl(activity)
        val active = OnDemandA11y.isActive(activity)
        a11yNote.visibility = if (active) View.GONE else View.VISIBLE
        volumeKeyButton.visibility = a11yNote.visibility
        onDemandSwitch.visibility = if (canControl) View.VISIBLE else View.GONE
        shizukuButton.visibility = if (canControl) View.GONE else View.VISIBLE
        onDemandSwitch.isChecked = active
        onDemandText.text = when {
            !canControl ->
                "普段はユーザー補助を OFF にしておき、テザリングを操作する数秒だけ自動で ON にできます。" +
                    "PayPay などと一緒に使いやすくなります。別のアプリ「Shizuku」が必要です。"
            active -> "普段はユーザー補助を OFF にしておき、テザリングを操作する数秒だけ ON にします。"
            else -> "OFF のあいだは、ユーザー補助を常に ON にしておきます。"
        } + if (active && prefs.carAddress != null && prefs.associationId < 0) {
            "\n⚠️ 車が Bluetooth だけで登録されています。この方法では接続を検知できないので、車を登録し直してください。"
        } else {
            ""
        }
    }

    private fun onOnDemandChanged(checked: Boolean) {
        // refresh() で表示を合わせたときにも呼ばれるので、変わったときだけ動かす
        if (!OnDemandA11y.canControl(activity) || checked == prefs.onDemandA11y) return
        prefs.onDemandA11y = checked
        if (checked) Coordinator.releaseIfIdle(activity) else if (A11yConsent.isGiven(activity)) OnDemandA11y.enable(activity)
        activity.refresh()
    }

    private fun showShizuku() {
        val state = ShizukuGrant.state(activity)
        val dialog = AlertDialog.Builder(activity)
            .setTitle("Shizuku で設定する（上級者向け）")
            .setMessage(
                "ツナグルマに、ユーザー補助の ON / OFF を切り替える許可（WRITE_SECURE_SETTINGS）を与えます。" +
                    "切り替えるのは、ツナグルマのユーザー補助だけです。\n\n" +
                    "■ 手順\n" +
                    "1. 下の「Shizuku を入手」から、Google Play で Shizuku をインストールする\n" +
                    "2. スマホの設定の「デバイス情報」で「ビルド番号」を 7 回押し、開発者向けオプションを使えるようにする\n" +
                    "3. Wi-Fi につなぎ、開発者向けオプションの「ワイヤレス デバッグ」を ON にする\n" +
                    "4. Shizuku を開いて「ペアリング」を押し、「ワイヤレス デバッグ」の画面に出るペア設定コードを、Shizuku の通知に入力する\n" +
                    "5. Shizuku に戻って「開始」を押す\n" +
                    "6. この画面をもう一度開き、「自己責任で許可する」を押す\n" +
                    "画面の言葉は、機種や Shizuku の版で違うことがあります。詳しくは「公式の説明」をご覧ください。\n\n" +
                    "許可するのは 1 回だけです。済んだら、Shizuku とワイヤレス デバッグは OFF にできます。\n\n" +
                    "■ ご注意\n" +
                    "・Shizuku は、ツナグルマとは関係のない別の開発者のアプリです。\n" +
                    "・開発者向けオプションが ON だと動かないアプリもあります。\n" +
                    "・Shizuku の導入と設定は、ご自身の責任で行ってください。機種によっては使えません。不具合が起きても、開発者は責任を負えません。\n" +
                    "・分からないときは、設定しなくてもツナグルマは使えます。\n\n" +
                    "いまの状態: " + when (state) {
                        ShizukuGrant.State.NOT_INSTALLED -> "Shizuku が入っていません"
                        ShizukuGrant.State.NOT_RUNNING -> "Shizuku が起動していません"
                        ShizukuGrant.State.READY -> "Shizuku が動いています"
                    },
            )
            .setNegativeButton("閉じる", null)
            .setNeutralButton("公式の説明") { _, _ -> open("https://shizuku.rikka.app/guide/setup/") }
        when (state) {
            ShizukuGrant.State.NOT_INSTALLED -> dialog.setPositiveButton("Shizuku を入手") { _, _ ->
                open("https://play.google.com/store/apps/details?id=${ShizukuGrant.PACKAGE}")
            }
            ShizukuGrant.State.NOT_RUNNING -> dialog.setPositiveButton("Shizuku を開く") { _, _ ->
                activity.packageManager.getLaunchIntentForPackage(ShizukuGrant.PACKAGE)?.let(activity::startActivity)
            }
            ShizukuGrant.State.READY -> dialog.setPositiveButton("自己責任で許可する") { _, _ -> grantWithShizuku() }
        }
        dialog.show()
    }

    private fun grantWithShizuku() = ShizukuGrant.grant(activity) { result ->
        when (result) {
            ShizukuGrant.Result.GRANTED -> {
                prefs.onDemandA11y = true
                Coordinator.releaseIfIdle(activity)
                activity.toast("設定できました。ユーザー補助は、必要なときだけ ON になります")
            }
            ShizukuGrant.Result.DENIED -> activity.toast("Shizuku で許可されませんでした。Shizuku の「承認済みアプリ」を確かめてください")
            ShizukuGrant.Result.FAILED -> activity.toast("設定できませんでした。Shizuku が動いているか確かめてください")
        }
        refreshIfAlive()
    }

    private fun open(url: String) {
        runCatching { activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
            .onFailure { activity.toast("ページを開けませんでした") }
    }

    @Suppress("UNUSED_PARAMETER")
    fun addUpdate(column: LinearLayout) = Unit

    fun addPremium(column: LinearLayout) {
        column.addView(TextView(activity).apply {
            text = "プレミアム"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setPadding(0, activity.dp(16), 0, activity.dp(4))
        })
        premiumText = TextView(activity)
        column.addView(premiumText)
        buyButton = activity.button("") { buy() }
        column.addView(buyButton)
        restoreButton = activity.button("購入を復元") { restore() }
        column.addView(restoreButton)
    }

    fun addFooter(column: LinearLayout) {
        column.addView(activity.button("使い方をもう一度見る") { tutorial.showFromStart() })
        column.addView(activity.button("プライバシーポリシー") { showPrivacyPolicy() })
        column.addView(TextView(activity).apply {
            text = activity.getString(R.string.disclaimer, BuildConfig.VERSION_NAME)
            textSize = 12f
            setPadding(0, activity.dp(8), 0, 0)
        })
    }

    fun refresh() {
        refreshOnDemand()
        val purchased = License.isPurchased(activity)
        val left = License.remaining(activity)
        premiumText.text = when {
            purchased -> "✅ 購入済みです。回数の制限なく使えます。"
            left > 0 ->
                "無料で使える残り: $left 回（全 ${FreeUse.LIMIT} 回）\n" +
                    "車とつながって自動で ON にできたときだけ数えます。その後も使うには、プレミアムの購入（買い切り）が必要です。"
            else ->
                "⚠️ 無料の ${FreeUse.LIMIT} 回を使い切りました。\n" +
                    "プレミアムを購入（買い切り）すると、これからも自動で ON になります。「今すぐテスト」は無料のまま使えます。"
        }
        buyButton.text = "プレミアムを購入" + (price?.let { "（$it・買い切り）" } ?: "（買い切り）")
        val visibility = if (purchased) View.GONE else View.VISIBLE
        buyButton.visibility = visibility
        restoreButton.visibility = visibility
        tutorial.refresh()
    }

    /** 画面を開くたびに、購入済みかどうかと価格を Google Play に確かめる。 */
    fun onResume() {
        Premium.restore(activity) { refreshIfAlive() }
        if (price == null) {
            Premium.loadPrice(activity) {
                price = it
                refreshIfAlive()
            }
        }
    }

    private fun refreshIfAlive() {
        if (!activity.isDestroyed) activity.refresh()
    }

    private fun buy() = Premium.purchase(activity) { result ->
        when (result) {
            Premium.PurchaseResult.PURCHASED -> activity.toast("ありがとうございます。プレミアムが使えます")
            Premium.PurchaseResult.PENDING -> activity.toast("支払いが済むと、プレミアムが使えます")
            Premium.PurchaseResult.CANCELED -> Unit
            Premium.PurchaseResult.UNAVAILABLE -> activity.toast("Google Play につながりませんでした。通信できる場所でもう一度お試しください")
            Premium.PurchaseResult.FAILED -> activity.toast("購入できませんでした")
        }
        refreshIfAlive()
    }

    private fun restore() = Premium.restore(activity) { result ->
        activity.toast(
            when (result) {
                Premium.RestoreResult.RESTORED -> "購入を復元しました"
                Premium.RestoreResult.PENDING -> "支払いがまだ済んでいません"
                Premium.RestoreResult.NOT_FOUND -> "この Google アカウントでの購入が見つかりませんでした"
                Premium.RestoreResult.UNAVAILABLE -> "Google Play につながりませんでした"
            },
        )
        refreshIfAlive()
    }

    private fun showPrivacyPolicy() {
        AlertDialog.Builder(activity)
            .setTitle("プライバシーポリシー")
            .setMessage(R.string.privacy_policy)
            .setPositiveButton("閉じる", null)
            .show()
    }
}
