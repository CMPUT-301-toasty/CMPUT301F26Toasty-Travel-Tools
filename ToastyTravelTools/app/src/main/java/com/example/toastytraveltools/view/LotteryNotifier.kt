
package com.example.toastytraveltools.view

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.toastytraveltools.R
import com.example.toastytraveltools.model.Lottery
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore

/**
 * The words of a lottery result notification.
 *
 * @property place what the lottery is called in the message
 */
internal data class LotteryResultText(val place: String, val title: String, val message: String)

/**
 * The notification text for a lottery result.
 *
 * @param campsiteName the lottery's campsite names; when blank the lottery's name is used, and
 *   "the campsite" when that is blank too
 * @param win true for "Congratulations!", false for "Lottery closed."
 */
internal fun lotteryResultText(lottery: Lottery, win: Boolean, campsiteName: String): LotteryResultText {
    val place = campsiteName.ifBlank { lottery.lotteryName.ifBlank { "the campsite" } }
    return if (win) {
        LotteryResultText(
            place,
            "Congratulations!",
            "You have just won the lottery for $place, book your reservation(s) on the app."
        )
    } else {
        LotteryResultText(place, "Lottery closed.", "Unfortunately, you did not win the lottery for $place.")
    }
}

/** Posts lottery win/loss notifications and logs each one in "notification_logs". */
object LotteryNotifier {
    private const val CHANNEL_ID = "lotteries"

    /** True if the app may post notifications (always below Android 13). */
    fun canPost(context: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED

    /**
     * Shows a win or loss notification ([lotteryResultText]) and, once it's posted, adds a
     * "notification_logs" entry. Does nothing if notifications can't be posted.
     */
    @SuppressLint("MissingPermission")
    fun send(
        context: Context,
        l: Lottery,
        win: Boolean,
        campsiteName: String = "",
        recipientId: String,
        recipientName: String
    ) {
        if (!canPost(context)) return

        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Lotteries",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            context.getSystemService(NotificationManager::class.java)
                .createNotificationChannel(channel)
        }

        val (place, title, message) = lotteryResultText(l, win, campsiteName)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(message)
            .setAutoCancel(true)
            .build()

        // Only create a log after the Android notification is successfully posted.
        try {
            NotificationManagerCompat.from(context)
                .notify(l.id.hashCode(), notification)

            FirebaseFirestore.getInstance()
                .collection("notification_logs")
                .add(
                    mapOf(
                        "sender" to "System",
                        "recipientId" to recipientId,
                        "recipientName" to recipientName,
                        "message" to message,
                        "title" to title,
                        "type" to if (win) "Lottery Win" else "Lottery Loss",
                        "lotteryId" to l.id,
                        "campsiteName" to place,
                        "timestamp" to FieldValue.serverTimestamp()
                    )
                )
        } catch (e: SecurityException) {
            // Permission was revoked before the notification could be posted.
        }
    }
}
