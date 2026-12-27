package io.github.makiiii_git.tsunaguruma

import android.app.AlertDialog
import android.graphics.Typeface
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

/**
 * 配布先ごとに違う画面の部品。Google Play 版だけの部品（チュートリアル・プレミアム・プライバシーポリシー）をここにまとめる。
 *
 * GitHub 版にあって、ここに無いもの:
 *   - アップデートの確認: Play 以外からの更新は禁止されている（更新は Play に任せる）
 *   - ユーザー補助の自動 ON/OFF: [OnDemandA11y] を参照
 *   - 「制限付き設定を許可」の案内: Play から入れたアプリには要らない
 */
class EditionUi(private val activity: MainActivity) {

    private lateinit var premiumText: TextView
    private lateinit var buyButton: Button
    private lateinit var restoreButton: Button
    private var price: String? = null
    private val tutorial = Tutorial(activity)

    val isTutorialShowing: Boolean get() = tutorial.isShowing

    /** ユーザー補助が ON だと起動しないアプリ（PayPay など）のために OFF にしたいとき、いつでも設定を開けるように、ボタンを残す。 */
    val keepsA11yButton: Boolean get() = true

    fun addA11yNote(column: LinearLayout) {
        column.addView(TextView(activity).apply {
            text = "ユーザー補助が ON だと起動しないアプリがあります（PayPay や一部の銀行アプリなど）。" +
                "そのときは、上のボタンからツナグルマのユーザー補助を OFF にしてください。" +
                "OFF のあいだは自動で動かないので、使い終わったら ON に戻してください。"
            textSize = 13f
            setPadding(0, 0, 0, activity.dp(12))
        })
    }

    fun showTutorialOnLaunch(root: FrameLayout) = tutorial.showOnLaunch(root)

    @Suppress("UNUSED_PARAMETER")
    fun addSideloadHelp(column: LinearLayout) = Unit

    @Suppress("UNUSED_PARAMETER")
    fun addOnDemand(column: LinearLayout) = Unit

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
