package io.github.makiiii_git.tsunaguruma

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * 再起動したら「車と接続中」の記録を消す。
 * 接続中に電源が切れると切断の知らせが来ないので、古い状態が残ってしまうため。
 * 再起動後も車とつながっていれば、システムがあらためて接続を知らせてくる。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = Prefs(context)
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            prefs.log("v${BuildConfig.VERSION_NAME} に更新しました")
            return
        }
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        prefs.carPresent = false
        prefs.doneThisConnection = false
        // 再起動でアラームは消えるので、予約の記録も消す
        prefs.turnOffScheduled = false
    }
}
