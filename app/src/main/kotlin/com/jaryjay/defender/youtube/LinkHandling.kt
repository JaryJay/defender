package com.jaryjay.defender.youtube

import android.content.Context
import android.content.Intent
import android.content.pm.verify.domain.DomainVerificationManager
import android.content.pm.verify.domain.DomainVerificationUserState.DOMAIN_STATE_NONE
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri

fun Context.opensYouTubeLinks(): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    val state = getSystemService(DomainVerificationManager::class.java)
        .getDomainVerificationUserState(packageName) ?: return false
    return state.isLinkHandlingAllowed && state.hostToStateMap.values.none { it == DOMAIN_STATE_NONE }
}

fun Context.openLinkSettings() {
    val action = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Settings.ACTION_APP_OPEN_BY_DEFAULT_SETTINGS
    } else {
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS
    }
    startActivity(Intent(action, "package:$packageName".toUri()))
}
