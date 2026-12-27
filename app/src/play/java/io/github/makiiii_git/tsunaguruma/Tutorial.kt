package io.github.makiiii_git.tsunaguruma

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.window.OnBackInvokedCallback
import android.window.OnBackInvokedDispatcher

/**
 * 初めて開いたときのチュートリアル。設定画面の上に重ねて出す。
 *
 * 読むだけの説明ではなく、使うのに要る準備（車の登録・ユーザー補助・通知）を、その場で 1 つずつ済ませる。
 * 操作は設定画面と同じもの（[MainActivity]）を呼ぶので、ユーザー補助の説明と同意もここから必ず通る。
 * どの準備も飛ばせる。飛ばしたものは最後のページと設定画面に残る。
 */
class Tutorial(private val activity: MainActivity) {

    private val sp = activity.getSharedPreferences("tutorial", Context.MODE_PRIVATE)
    private val prefs = Prefs(activity)

    private var root: FrameLayout? = null
    private var overlay: View? = null
    private var page = TutorialPage.WELCOME

    /** 通知の許可を断られた後か（システムがもう確認を出さないときは、設定画面を開く）。 */
    private var notificationAsked = false

    private lateinit var progress: TextView
    private lateinit var skipButton: Button
    private lateinit var scroll: ScrollView
    private lateinit var body: LinearLayout
    private lateinit var backButton: Button
    private lateinit var nextButton: Button

    private val onBack = OnBackInvokedCallback { goBack() }

    val isShowing: Boolean get() = overlay != null

    /** 初めて開いたとき（または途中で閉じたとき）だけ出す。 */
    fun showOnLaunch(root: FrameLayout) {
        this.root = root
        val alreadySetUp = prefs.carAddress != null || prefs.a11yConsentAsked
        TutorialFlow.pageOnLaunch(sp.getInt(KEY_PAGE, TutorialFlow.NOT_STARTED), alreadySetUp)?.let(::show)
    }

    /** 設定画面の「使い方をもう一度見る」から。 */
    fun showFromStart() = show(TutorialPage.WELCOME)

    /** 準備の状態が変わったとき（設定アプリから戻ったときなど）に呼ぶ。 */
    fun refresh() {
        if (isShowing) render(moved = false)
    }

    // ---- 出し入れ -------------------------------------------------------------

    private fun show(first: TutorialPage) {
        val root = root ?: return
        if (!isShowing) {
            // 後ろの設定画面は、見えないだけでなく、読み上げの対象からも外す
            root.getChildAt(0).visibility = View.GONE
            overlay = buildFrame().also(root::addView)
            activity.onBackInvokedDispatcher.registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, onBack,
            )
        }
        goTo(first)
    }

    private fun finish() {
        sp.edit().putInt(KEY_PAGE, TutorialFlow.DONE).apply()
        activity.onBackInvokedDispatcher.unregisterOnBackInvokedCallback(onBack)
        overlay?.let { root?.removeView(it) }
        overlay = null
        root?.getChildAt(0)?.visibility = View.VISIBLE
        activity.refresh()
    }

    private fun goTo(target: TutorialPage) {
        page = target
        sp.edit().putInt(KEY_PAGE, target.ordinal).apply()
        render(moved = true)
    }

    private fun goNext() = TutorialFlow.next(page)?.let(::goTo) ?: finish()

    /** 最初のページで戻ったら、アプリを閉じる（次に開いたときに、また最初から出す）。 */
    private fun goBack() = TutorialFlow.previous(page)?.let(::goTo) ?: activity.finish()

    // ---- 枠（進み具合・中身・下のボタン） ----------------------------------------

    private fun buildFrame(): View {
        progress = TextView(activity).apply { textSize = 14f }
        skipButton = textButton("スキップ") { finish() }
        val top = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(24), dp(8), dp(12), 0)
            addView(progress, LinearLayout.LayoutParams(0, WRAP, 1f))
            addView(skipButton, LinearLayout.LayoutParams(WRAP, WRAP))
        }

        body = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(16), dp(24), dp(24))
        }
        scroll = ScrollView(activity).apply { addView(body) }

        backButton = textButton("戻る") { goBack() }
        nextButton = Button(activity).apply {
            isAllCaps = false
            textSize = 16f
            minWidth = dp(140)
            setOnClickListener { goNext() }
        }
        val bottom = LinearLayout(activity).apply {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(24), dp(16))
            addView(backButton, LinearLayout.LayoutParams(WRAP, WRAP))
            addView(View(activity), LinearLayout.LayoutParams(0, 0, 1f))
            addView(nextButton, LinearLayout.LayoutParams(WRAP, WRAP))
        }

        return LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            addView(top, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(scroll, LinearLayout.LayoutParams(MATCH, 0, 1f))
            addView(bottom, LinearLayout.LayoutParams(MATCH, WRAP))
            setOnApplyWindowInsetsListener { v, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
    }

    private fun render(moved: Boolean) {
        val total = TutorialPage.entries.size
        progress.text = "${page.ordinal + 1} / $total"
        progress.contentDescription = "$total ページ中 ${page.ordinal + 1} ページ目"
        val last = page == TutorialPage.FINISH
        skipButton.visibility = if (last) View.INVISIBLE else View.VISIBLE
        backButton.visibility = if (page == TutorialPage.WELCOME) View.INVISIBLE else View.VISIBLE

        body.removeAllViews()
        val ready = when (page) {
            TutorialPage.WELCOME -> { welcome(); true }
            TutorialPage.CAR -> car()
            TutorialPage.ACCESSIBILITY -> accessibility()
            TutorialPage.NOTIFICATION -> notification()
            TutorialPage.FINISH -> { done(); true }
        }
        nextButton.text = when {
            last -> "使い始める"
            ready -> "次へ"
            else -> "あとで設定する"
        }
        // 準備が済むまでは、ページの中のボタンのほうを目立たせる
        style(nextButton, filled = ready)

        if (moved) {
            scroll.scrollTo(0, 0)
            overlay?.accessibilityPaneTitle = progress.contentDescription
        }
    }

    // ---- ページ ---------------------------------------------------------------

    private fun welcome() {
        picture(R.mipmap.ic_launcher, isAppIcon = true)
        title("車に乗ったら、テザリングを自動で ON")
        text("毎回スマホを操作しなくても、車が Wi-Fi でネットにつながります。")
        steps(
            "車とスマホが Bluetooth でつながる",
            "スマホのロックを解除する",
            "ツナグルマがテザリング（アクセス ポイント）を ON にする",
        )
        note("ON にするとき、設定画面が数秒表示されます。ロック中は動きません。")
        text("使う前の準備は、車の登録・ユーザー補助・通知の 3 つです。順番に進めましょう。")
    }

    private fun car(): Boolean {
        val registered = prefs.carAddress != null
        picture(R.drawable.tutorial_car)
        title("車を登録する")
        text("いつも乗る車を選びます。この車とつながったときだけ動きます。")
        if (registered) {
            status("登録しました: ${prefs.carName ?: prefs.carAddress}")
            return true
        }
        steps(
            "先に、車とスマホを Bluetooth でペアリングしておく",
            "下のボタンを押して「付近のデバイス」を許可する",
            "一覧から車を選ぶ（🚗 が付いているものが車の候補です）",
        )
        action("車を選ぶ") { activity.registerCar() }
        subAction("まだペアリングしていないとき（Bluetooth の設定を開く）") {
            activity.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
        }
        return false
    }

    private fun accessibility(): Boolean {
        val consent = A11yConsent.isGiven(activity)
        // 上級者向けの設定で「必要なときだけ ON」にしていれば、普段は OFF でよい
        val enabled = activity.isAccessibilityEnabled() || OnDemandA11y.isActive(activity)
        picture(R.drawable.tutorial_switch)
        title("ユーザー補助を ON にする")
        text("Android では、アプリがテザリングを直接 ON にできません。そのため、ユーザー補助を使って、設定画面のスイッチを代わりに押します。")
        text("ON にするのは最初の 1 回だけです。そのままにしておけば、車とつながるたびに自動で動きます。")
        if (consent && enabled) {
            status(if (OnDemandA11y.isActive(activity)) "必要なときだけ ON になります" else "ON になっています")
            subAction("ユーザー補助の設定を開く") { activity.onA11yButton() }
        } else {
            steps(
                "下のボタンを押し、説明を読んで「同意する」を押す",
                "開いた画面で「ダウンロードしたアプリ」の中の「${activity.getString(R.string.a11y_label)}」を選ぶ",
                "スイッチを ON にして、この画面に戻る",
            )
            action(if (consent) "ユーザー補助の設定を開く" else "説明を読む") { activity.onA11yButton() }
        }
        note("ユーザー補助が ON だと起動しないアプリがあります（PayPay や一部の銀行アプリなど）。そのときは、アプリの画面の「ユーザー補助の設定を開く」から OFF にしてください。" +
            "OFF のあいだは自動で動かないので、使い終わったら ON に戻してください。" +
            "音量キーの長押しで切り替える方法も、アプリの画面で案内しています。")
        return consent && enabled
    }

    private fun notification(): Boolean {
        val allowed = activity.granted(Manifest.permission.POST_NOTIFICATIONS)
        picture(R.drawable.tutorial_bell)
        title("通知を許可する")
        text("ロックの解除を待っているとき、うまく ON にできなかったとき、無料の回数を使い切ったときに、通知でお知らせします。")
        if (allowed) {
            status("許可されています")
            return true
        }
        action("通知を許可する") { askNotification() }
        return false
    }

    private fun askNotification() {
        val permission = Manifest.permission.POST_NOTIFICATIONS
        // 2 回断られると、システムは確認の画面を出さなくなる
        if (notificationAsked && !activity.shouldShowRequestPermissionRationale(permission)) {
            activity.startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, activity.packageName),
            )
            return
        }
        notificationAsked = true
        activity.requestNotifications()
    }

    private fun done() {
        val a11y = A11yConsent.isGiven(activity) &&
            (activity.isAccessibilityEnabled() || OnDemandA11y.isActive(activity))
        val missing = buildList {
            if (prefs.carAddress == null) add("車の登録")
            if (!a11y) add("ユーザー補助")
            if (!activity.granted(Manifest.permission.POST_NOTIFICATIONS)) add("通知の許可")
        }
        picture(R.drawable.tutorial_check)
        if (missing.isEmpty()) {
            title("準備ができました")
            text("次に車とつながってロックを解除すると、自動で ON になります。")
        } else {
            title("あと少しです")
            text("まだ済んでいない準備があります: ${missing.joinToString("、")}\n「戻る」で設定できます。後から設定画面でもできます。")
        }
        if (a11y) {
            text("お使いのスマホで動くか、車に乗る前に確かめられます。")
            action("今すぐテスト（テザリングを ON）", filled = false) { activity.runTest() }
        }
        note(
            "無料で使えるのは、自動で ON になった回数が ${FreeUse.LIMIT} 回になるまでです。" +
                "その後も使うには、プレミアムの購入（買い切り）が必要です。テストは回数に入りません。",
        )
        note("車から離れたときに OFF にする時間は、設定画面で選べます（はじめは「OFF にしない」です）。")
    }

    // ---- 部品 -----------------------------------------------------------------

    private fun picture(resId: Int, isAppIcon: Boolean = false) {
        val size = dp(96)
        body.addView(
            ImageView(activity).apply {
                setImageResource(resId)
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                if (!isAppIcon) {
                    val inset = dp(18)
                    setPadding(inset, inset, inset, inset)
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(activity.getColor(R.color.ic_background))
                    }
                }
            },
            LinearLayout.LayoutParams(size, size).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                topMargin = dp(8)
                bottomMargin = dp(20)
            },
        )
    }

    private fun title(value: String) = body.addView(
        TextView(activity).apply {
            text = value
            textSize = 24f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(themeColor(android.R.attr.textColorPrimary))
            isAccessibilityHeading = true
        },
        spaced(bottom = 12),
    )

    private fun text(value: String) = body.addView(
        TextView(activity).apply {
            text = value
            textSize = 16f
            setLineSpacing(0f, 1.25f)
            setTextColor(themeColor(android.R.attr.textColorPrimary))
        },
        spaced(bottom = 16),
    )

    private fun note(value: String) = body.addView(
        TextView(activity).apply {
            text = value
            textSize = 14f
            setLineSpacing(0f, 1.25f)
            setTextColor(themeColor(android.R.attr.textColorSecondary))
        },
        spaced(bottom = 16),
    )

    private fun steps(vararg values: String) = values.forEachIndexed { i, value ->
        body.addView(
            LinearLayout(activity).apply {
                addView(
                    TextView(activity).apply {
                        text = "${i + 1}"
                        // 丸からはみ出さないように、番号だけは文字サイズの設定で大きくしない
                        setTextSize(TypedValue.COMPLEX_UNIT_DIP, 14f)
                        gravity = Gravity.CENTER
                        setTypeface(typeface, Typeface.BOLD)
                        setTextColor(activity.getColor(android.R.color.white))
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(activity.getColor(R.color.ic_background))
                        }
                    },
                    LinearLayout.LayoutParams(dp(28), dp(28)),
                )
                addView(
                    TextView(activity).apply {
                        text = value
                        textSize = 16f
                        setLineSpacing(0f, 1.2f)
                        setTextColor(themeColor(android.R.attr.textColorPrimary))
                    },
                    LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                        marginStart = dp(12)
                        topMargin = dp(2)
                    },
                )
            },
            spaced(bottom = if (i == values.lastIndex) 20 else 12),
        )
    }

    private fun status(value: String) = body.addView(
        TextView(activity).apply {
            text = "✅ $value"
            textSize = 16f
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(themeColor(android.R.attr.textColorPrimary))
        },
        spaced(bottom = 16),
    )

    private fun action(label: String, filled: Boolean = true, onClick: () -> Unit) = body.addView(
        Button(activity).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            style(this, filled)
            setOnClickListener { onClick() }
        },
        spaced(bottom = 16),
    )

    private fun subAction(label: String, onClick: () -> Unit) =
        body.addView(textButton(label, onClick), spaced(bottom = 8))

    private fun textButton(label: String, onClick: () -> Unit) =
        Button(activity, null, android.R.attr.borderlessButtonStyle).apply {
            text = label
            isAllCaps = false
            setOnClickListener { onClick() }
        }

    /** 塗りつぶし（いちばん押してほしいもの）か、枠だけか。 */
    private fun style(button: Button, filled: Boolean) {
        val accent = themeColor(android.R.attr.colorAccent)
        val shape = GradientDrawable().apply {
            cornerRadius = dp(28).toFloat()
            if (filled) setColor(accent) else setStroke(dp(1), accent)
        }
        val mask = GradientDrawable().apply {
            cornerRadius = dp(28).toFloat()
            setColor(accent)
        }
        val ripple = ColorStateList.valueOf(themeColor(android.R.attr.colorControlHighlight))
        button.background = RippleDrawable(ripple, shape, mask)
        button.setTextColor(if (filled) themeColor(android.R.attr.colorBackground) else accent)
        button.setPadding(dp(20), dp(12), dp(20), dp(12))
        button.minHeight = dp(52)
    }

    private fun themeColor(attr: Int): Int {
        val a = activity.obtainStyledAttributes(intArrayOf(attr))
        try {
            return a.getColor(0, 0)
        } finally {
            a.recycle()
        }
    }

    private fun spaced(bottom: Int) = LinearLayout.LayoutParams(MATCH, WRAP).apply { bottomMargin = dp(bottom) }

    private fun dp(v: Int) = activity.dp(v)

    private companion object {
        const val KEY_PAGE = "page"
        const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
