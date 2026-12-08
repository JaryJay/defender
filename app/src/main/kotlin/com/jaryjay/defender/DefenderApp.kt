package com.jaryjay.defender

import android.app.Application
import com.jaryjay.defender.data.LimitStore
import com.jaryjay.defender.data.RedirectStore
import com.jaryjay.defender.data.RuleStore
import com.jaryjay.defender.data.TrustedClock

class DefenderApp : Application() {
    val redirects by lazy { RedirectStore(this) }
    val clock by lazy { TrustedClock(this) }
    val rules by lazy { RuleStore(this, clock) }
    val limits by lazy { LimitStore(this, clock) }
}
