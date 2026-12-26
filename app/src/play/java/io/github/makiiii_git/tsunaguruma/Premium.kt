package io.github.makiiii_git.tsunaguruma

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/**
 * プレミアム = Google Play の買い切りアイテム（非消費型）[PRODUCT_ID]。
 *
 * 購入は Google アカウントに紐づくので、機種変更や再インストールの後も、画面を開いたとき
 * （[restore]）に戻る。価格は Play Console で決め、画面には Play が返す表示用の価格を出す。
 * 問い合わせるのはアプリの画面を開いているときだけで、車とつながったときには通信しない。
 */
object Premium {

    /** Play Console に登録するアイテムの ID。 */
    const val PRODUCT_ID = "premium_unlock"

    enum class PurchaseResult { PURCHASED, PENDING, CANCELED, UNAVAILABLE, FAILED }

    enum class RestoreResult { RESTORED, PENDING, NOT_FOUND, UNAVAILABLE }

    private val main = Handler(Looper.getMainLooper())
    private var client: BillingClient? = null
    private var appContext: Context? = null

    /** 進行中の購入操作の結果待ち。購入画面は 1 つしか出ないので 1 つで足りる。 */
    private var pendingPurchase: ((PurchaseResult) -> Unit)? = null

    /** 購入画面の結果。別アプリ（Play ストア）での購入がここへ届くこともある。 */
    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        main.post {
            val context = appContext ?: return@post
            val outcome = when (result.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    val list = purchases.orEmpty()
                    applyPurchases(context, list)
                    when {
                        list.any { it.owns() } -> PurchaseResult.PURCHASED
                        // コンビニ払いなど、支払いが済むまで鍵は開かない
                        list.any { it.isPending() } -> PurchaseResult.PENDING
                        else -> PurchaseResult.FAILED
                    }
                }
                BillingClient.BillingResponseCode.USER_CANCELED ->
                    PurchaseResult.CANCELED
                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                    // 持っているのに鍵が閉じていた（再インストール直後など）。取り直す。
                    restore(context) {}
                    PurchaseResult.PURCHASED
                }
                else -> PurchaseResult.FAILED
            }
            pendingPurchase?.invoke(outcome)
            pendingPurchase = null
        }
    }

    /**
     * 画面を開いたときと「購入を復元」ボタンで呼ぶ。Google Play に購入済みかを尋ね、[License] に反映する。
     * 失敗したとき（圏外・Play が無い）は前回の結果を変えない。
     * 圏外を「購入が見つからない」と取り違えないよう、接続の失敗は [RestoreResult.UNAVAILABLE]。
     * コンビニ払いなどで支払いが済んでいない購入は [RestoreResult.PENDING]（鍵は開けない）。
     */
    fun restore(context: Context, onResult: (RestoreResult) -> Unit) {
        val app = context.applicationContext
        connect(app, onFail = { main.post { onResult(RestoreResult.UNAVAILABLE) } }) { billing ->
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
            billing.queryPurchasesAsync(params) { result, purchases ->
                main.post {
                    onResult(
                        if (result.isOk()) {
                            applyPurchases(app, purchases)
                            when {
                                purchases.any { it.owns() } -> RestoreResult.RESTORED
                                purchases.any { it.isPending() } -> RestoreResult.PENDING
                                else -> RestoreResult.NOT_FOUND
                            }
                        } else {
                            RestoreResult.UNAVAILABLE
                        },
                    )
                }
            }
        }
    }

    /** 表示用の価格（Play が地域と通貨に合わせて整形した文字列）。取れなければ null。 */
    fun loadPrice(context: Context, onPrice: (String?) -> Unit) {
        val app = context.applicationContext
        queryProduct(app) { details ->
            onPrice(details?.oneTimePurchaseOfferDetails?.formattedPrice)
        }
    }

    /** 購入画面を出す。結果は [onResult] へ（メインスレッド）。 */
    fun purchase(activity: Activity, onResult: (PurchaseResult) -> Unit) {
        val app = activity.applicationContext
        queryProduct(app) { details ->
            val billing = client
            if (details == null || billing == null || activity.isFinishing || activity.isDestroyed) {
                onResult(PurchaseResult.UNAVAILABLE)
                return@queryProduct
            }
            val product = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details)
                .build()
            val flow = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(product))
                .build()
            pendingPurchase = onResult
            val launched = billing.launchBillingFlow(activity, flow)
            if (!launched.isOk()) {
                pendingPurchase = null
                onResult(
                    if (launched.responseCode ==
                        BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED
                    ) {
                        restore(app) {}
                        PurchaseResult.PURCHASED
                    } else {
                        PurchaseResult.FAILED
                    },
                )
            }
        }
    }

    // ------------------------------------------------------------------ 内部

    private fun queryProduct(app: Context, onDetails: (ProductDetails?) -> Unit) {
        connect(app, onFail = { main.post { onDetails(null) } }) { billing ->
            val product = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(PRODUCT_ID)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(listOf(product))
                .build()
            billing.queryProductDetailsAsync(params) { result, found ->
                main.post {
                    onDetails(
                        if (result.isOk()) found.productDetailsList.firstOrNull() else null,
                    )
                }
            }
        }
    }

    /** 持っている購入を鍵へ反映し、未承認のものは承認する（3 日以内に承認しないと自動で払い戻される）。 */
    private fun applyPurchases(app: Context, purchases: List<Purchase>) {
        License.setPurchased(app, purchases.any { it.owns() })
        val billing = client ?: return
        for (purchase in purchases) {
            if (!purchase.owns() || purchase.isAcknowledged) continue
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            // 失敗しても、次に画面を開いたときにもう一度試す
            billing.acknowledgePurchase(params) { }
        }
    }

    private fun Purchase.owns(): Boolean =
        products.contains(PRODUCT_ID) && purchaseState == Purchase.PurchaseState.PURCHASED

    private fun Purchase.isPending(): Boolean =
        products.contains(PRODUCT_ID) && purchaseState == Purchase.PurchaseState.PENDING

    private fun BillingResult.isOk(): Boolean =
        responseCode == BillingClient.BillingResponseCode.OK

    /** 接続の完了を待っている要求（成功なら first、失敗なら second を呼ぶ）。 */
    private val waiting = mutableListOf<Pair<(BillingClient) -> Unit, () -> Unit>>()
    private var connecting = false

    /**
     * Play との接続を用意してから [onReady] を呼ぶ。繋がらなければ [onFail]。
     *
     * 画面を開くと「購入状態」と「価格」の問い合わせが同時に来る。接続中にもう一度
     * startConnection を呼ぶと後の方は DEVELOPER_ERROR で失敗する（＝起動直後の復元が
     * 黙って落ちる）ので、接続中に来た要求は待たせて、接続が済んだらまとめて流す。
     */
    private fun connect(app: Context, onFail: () -> Unit, onReady: (BillingClient) -> Unit) {
        main.post {
            appContext = app
            val existing = client
            if (existing != null && existing.isReady) {
                onReady(existing)
                return@post
            }
            waiting += onReady to onFail
            if (connecting) return@post
            connecting = true
            val billing = existing ?: BillingClient.newBuilder(app)
                .setListener(purchasesListener)
                .enablePendingPurchases(
                    PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
                )
                .build()
                .also { client = it }
            billing.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    main.post {
                        connecting = false
                        val ready = waiting.toList()
                        waiting.clear()
                        for ((ok, fail) in ready) if (result.isOk()) ok(billing) else fail()
                    }
                }

                // 切れたら次に使うときに繋ぎ直す（connect が isReady を見ている）
                override fun onBillingServiceDisconnected() = Unit
            })
        }
    }
}
