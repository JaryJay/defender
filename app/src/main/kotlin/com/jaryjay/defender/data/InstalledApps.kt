package com.jaryjay.defender.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.core.net.toUri
import com.jaryjay.defender.core.Conditions
import com.jaryjay.defender.core.Decider
import com.jaryjay.defender.core.Hardcoded
import com.jaryjay.defender.core.Screen

data class InstalledApp(val packageName: String, val name: String)

class InstalledApps(private val context: Context) {
    private val packageManager = context.packageManager

    fun essential(): Set<String> = buildSet {
        add(context.packageName)
        addAll(Hardcoded.systemApps)
        context.getSystemService(TelecomManager::class.java).run {
            defaultDialerPackage?.let(::add)
            systemDialerPackage?.let(::add)
        }
        Telephony.Sms.getDefaultSmsPackage(context)?.let(::add)
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let { add(it.substringBefore('/')) }
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            ?.let { add(it.activityInfo.packageName) }
    }

    fun browsers(): Set<String> {
        val openAnySite = Intent(Intent.ACTION_VIEW, "https://example.com".toUri())
            .addCategory(Intent.CATEGORY_BROWSABLE)
        return packageManager.queryIntentActivities(openAnySite, PackageManager.MATCH_ALL or PackageManager.GET_RESOLVED_FILTER)
            .filter { it.filter?.countDataAuthorities() == 0 }
            .map { it.activityInfo.packageName }
            .toSet()
    }

    fun redirectChoices(): List<InstalledApp> {
        val decider = Decider()
        val conditions = Conditions(browsers = browsers())
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(launcher, 0)
            .map { InstalledApp(it.activityInfo.packageName, it.loadLabel(packageManager).toString()) }
            .distinctBy { it.packageName }
            .filter { it.packageName != context.packageName }
            .filter { decider.findBlocked(Screen(it.packageName), conditions) == null }
            .sortedBy { it.name.lowercase() }
    }
}
