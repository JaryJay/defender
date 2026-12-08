package com.jaryjay.defender.act

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.jaryjay.defender.R
import com.jaryjay.defender.ui.MainActivity

private const val CHANNEL = "problems"
private const val SERVICE_ID = 1
private const val DNS_ID = 2

class Alerts(private val context: Context) {
    private val notifications = context.getSystemService(NotificationManager::class.java).apply {
        createNotificationChannel(
            NotificationChannel(CHANNEL, "Protection problems", NotificationManager.IMPORTANCE_HIGH),
        )
    }

    fun setServiceProblem(hasProblem: Boolean) =
        update(SERVICE_ID, hasProblem, "Defender is off", "Nothing is being blocked.")

    fun setDnsProblem(hasProblem: Boolean) =
        update(DNS_ID, hasProblem, "Private DNS is off", "Adult sites are no longer filtered.")

    private fun update(id: Int, hasProblem: Boolean, title: String, text: String) {
        if (!hasProblem) return notifications.cancel(id)
        val openDefender = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        notifications.notify(
            id,
            Notification.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_shield)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(openDefender)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .build(),
        )
    }
}
