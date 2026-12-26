package io.github.makiiii_git.tsunaguruma

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.wifi.WifiManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

/**
 * 車から切断して、設定した時間がたったらアクセス ポイントを OFF にする。
 *
 * 普通の（正確でない）アラームを使う。正確な時刻に動かすには SCHEDULE_EXACT_ALARM が
 * 要るが、許可を増やすと Play Protect に警告されやすくなるため使わない。
 * そのため、スマホが休んでいると数分遅れることがある。
 */
object TurnOffTimer {

    private const val REQUEST_CODE = 1
    private const val ACTION = "io.github.makiiii_git.tsunaguruma.TURN_OFF"

    /** ユーザー補助の起動から操作が終わるまで、プロセスを生かしておく時間。 */
    private const val KEEP_ALIVE_MS = 9_000L

    fun schedule(context: Context, minutes: Int) {
        val at = SystemClock.elapsedRealtime() + minutes * 60_000L
        alarmManager(context).setAndAllowWhileIdle(AlarmManager.ELAPSED_REALTIME_WAKEUP, at, pendingIntent(context))
        Prefs(context).turnOffScheduled = true
    }

    /** 予約を取り消す。予約が入っていたら true。 */
    fun cancel(context: Context): Boolean {
        alarmManager(context).cancel(pendingIntent(context))
        val prefs = Prefs(context)
        val was = prefs.turnOffScheduled
        prefs.turnOffScheduled = false
        return was
    }

    private fun alarmManager(context: Context) = context.getSystemService(AlarmManager::class.java)

    private fun pendingIntent(context: Context): PendingIntent = PendingIntent.getBroadcast(
        context,
        REQUEST_CODE,
        Intent(context, Receiver::class.java).setAction(ACTION),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    class Receiver : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action != ACTION) return
            val prefs = Prefs(context)
            if (!prefs.turnOffScheduled) return
            prefs.turnOffScheduled = false
            if (prefs.carPresent) return // 念のため。再接続したときに取り消しているはず
            prefs.log("切断から ${Prefs.describeOffDelay(prefs.turnOffDelayMin)} になりました")
            // ユーザー補助を ON にしてから操作が終わるまで数秒かかるので、そのあいだ待ってもらう
            val result = goAsync()
            Handler(Looper.getMainLooper()).postDelayed({ result.finish() }, KEEP_ALIVE_MS)
            Coordinator.turnOffAfterDisconnect(context)
        }
    }
}

/** アクセス ポイントが ON かどうか。わからなければ null。 */
object HotspotState {
    private const val ACTION = "android.net.wifi.WIFI_AP_STATE_CHANGED"
    private const val EXTRA_STATE = WifiManager.EXTRA_WIFI_STATE
    private const val STATE_DISABLED = 11

    /**
     * システムが残している最後の知らせ（sticky broadcast）を読む。受け取りは登録しない。
     * 届いていない機種もあるので、そのときは null。
     */
    fun isOff(context: Context): Boolean? {
        val last = runCatching {
            context.applicationContext.registerReceiver(null, IntentFilter(ACTION), Context.RECEIVER_EXPORTED)
        }.getOrNull() ?: return null
        val state = last.getIntExtra(EXTRA_STATE, -1)
        if (state < 0) return null
        return state == STATE_DISABLED
    }
}
