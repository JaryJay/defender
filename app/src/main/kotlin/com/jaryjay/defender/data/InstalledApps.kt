package com.jaryjay.defender.data

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.provider.Settings
import android.provider.Telephony
import android.telecom.TelecomManager
import androidx.core.net.toUri
import com.jaryjay.defender.core.AppGroup
import com.jaryjay.defender.core.Conditions
import com.jaryjay.defender.core.Decider
import com.jaryjay.defender.core.Hardcoded
import com.jaryjay.defender.core.Screen

data class InstalledApp(
    val packageName: String,
    val name: String,
    val suggestedGroup: AppGroup,
    val isPreinstalled: Boolean,
) {
    val groupWhenNew
        get() = if (suggestedGroup == AppGroup.ALLOWED && !isPreinstalled) AppGroup.NEW else suggestedGroup
}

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

    /** Excludes essential apps and apps Defender always blocks. */
    fun blockable(): List<InstalledApp> {
        val decider = Decider()
        val conditions = Conditions(browsers = browsers())
        val essential = essential()
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return packageManager.queryIntentActivities(launcher, 0)
            .map { it.activityInfo.applicationInfo }
            .distinctBy { it.packageName }
            .filter { it.packageName !in essential }
            .filter { decider.findBlocked(Screen(it.packageName), conditions) == null }
            .map {
                InstalledApp(
                    packageName = it.packageName,
                    name = it.loadLabel(packageManager).toString(),
                    suggestedGroup = when (it.category) {
                        ApplicationInfo.CATEGORY_GAME -> AppGroup.GAME
                        ApplicationInfo.CATEGORY_NEWS -> AppGroup.NEWS
                        else -> AppGroup.ALLOWED
                    },
                    isPreinstalled = it.flags and ApplicationInfo.FLAG_SYSTEM != 0,
                )
            }
            .sortedBy { it.name.lowercase() }
    }
}
