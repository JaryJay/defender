package com.jaryjay.defender.act

import android.content.Context
import android.media.AudioManager

fun Context.isInCall() = getSystemService(AudioManager::class.java).mode in
    setOf(AudioManager.MODE_RINGTONE, AudioManager.MODE_IN_CALL, AudioManager.MODE_IN_COMMUNICATION)
