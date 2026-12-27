package io.github.makiiii_git.tsunaguruma

import android.content.ComponentName
import android.content.Context
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.Parcel
import android.os.Process
import rikka.shizuku.Shizuku
import kotlin.system.exitProcess

/**
 * Shizuku を使って、このアプリに WRITE_SECURE_SETTINGS を許可する（上級者向け）。
 *
 * 利用者が画面のボタンを押したときだけ動く。実行するのは次の 1 つだけ:
 *   pm grant <このアプリ> android.permission.WRITE_SECURE_SETTINGS
 * 許可は再起動しても残るので、Shizuku が要るのは最初の 1 回だけ。
 */
object ShizukuGrant {
    const val PACKAGE = "moe.shizuku.privileged.api"

    enum class State { NOT_INSTALLED, NOT_RUNNING, READY }
    enum class Result { GRANTED, DENIED, FAILED }

    private const val REQUEST_CODE = 4201
    private const val TIMEOUT_MS = 15_000L
    private val main = Handler(Looper.getMainLooper())
    private var running = false

    fun state(context: Context): State = when {
        runCatching { Shizuku.pingBinder() && !Shizuku.isPreV11() }.getOrDefault(false) -> State.READY
        isInstalled(context) -> State.NOT_RUNNING
        else -> State.NOT_INSTALLED
    }

    private fun isInstalled(context: Context) =
        runCatching { context.packageManager.getPackageInfo(PACKAGE, 0) }.isSuccess

    /** 許可を求めて実行する。結果はメインスレッドで 1 回だけ返す。 */
    fun grant(context: Context, onDone: (Result) -> Unit) {
        if (running) return
        running = true
        val app = context.applicationContext
        val finish = { result: Result ->
            running = false
            onDone(result)
        }
        try {
            if (Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                runGrant(app, finish)
                return
            }
            Shizuku.addRequestPermissionResultListener(object : Shizuku.OnRequestPermissionResultListener {
                override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                    if (requestCode != REQUEST_CODE) return
                    Shizuku.removeRequestPermissionResultListener(this)
                    main.post {
                        if (grantResult == PackageManager.PERMISSION_GRANTED) runGrant(app, finish) else finish(Result.DENIED)
                    }
                }
            })
            // 前に「今後は表示しない」で断られていると、すぐに「拒否」が返る
            Shizuku.requestPermission(REQUEST_CODE)
        } catch (_: Exception) {
            finish(Result.FAILED)
        }
    }

    private fun runGrant(app: Context, finish: (Result) -> Unit) {
        val args = Shizuku.UserServiceArgs(ComponentName(app, GrantService::class.java))
            .daemon(false)
            .processNameSuffix("grant")
            .version(BuildConfig.VERSION_CODE)
        var connection: ServiceConnection? = null
        var done = false
        fun complete() {
            if (done) return
            done = true
            main.removeCallbacksAndMessages(this)
            connection?.let { runCatching { Shizuku.unbindUserService(args, it, true) } }
            // コマンドの結果ではなく、実際に許可されたかで決める
            finish(if (OnDemandA11y.canControl(app)) Result.GRANTED else Result.FAILED)
        }
        connection = object : ServiceConnection {
            override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
                Thread {
                    runCatching { GrantService.call(service!!, Process.myUid() / 100_000) }
                    main.post { complete() }
                }.start()
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                main.post { complete() }
            }
        }
        main.postDelayed({ complete() }, this, TIMEOUT_MS)
        try {
            Shizuku.bindUserService(args, connection)
        } catch (_: Exception) {
            complete()
        }
    }
}

/** Shizuku が shell の権限で動かす側。引数の無いコンストラクターが要る。 */
class GrantService : Binder() {
    override fun onTransact(code: Int, data: Parcel, reply: Parcel?, flags: Int): Boolean = when (code) {
        GRANT -> {
            val exit = ProcessBuilder(
                "pm", "grant", "--user", data.readInt().toString(),
                BuildConfig.APPLICATION_ID, OnDemandA11y.PERMISSION,
            ).redirectErrorStream(true).start().run {
                inputStream.readBytes()
                waitFor()
            }
            reply?.writeInt(exit)
            true
        }
        // Shizuku がサービスを終わらせるときの決まった番号
        DESTROY -> exitProcess(0)
        else -> super.onTransact(code, data, reply, flags)
    }

    companion object {
        private const val GRANT = IBinder.FIRST_CALL_TRANSACTION
        private const val DESTROY = 16777115

        fun call(service: IBinder, userId: Int) {
            val data = Parcel.obtain()
            val reply = Parcel.obtain()
            try {
                data.writeInt(userId)
                service.transact(GRANT, data, reply, 0)
            } finally {
                data.recycle()
                reply.recycle()
            }
        }
    }
}
