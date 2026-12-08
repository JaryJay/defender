package com.jaryjay.defender

import android.app.Application
import com.jaryjay.defender.data.RedirectStore
import com.jaryjay.defender.data.RuleStore

class DefenderApp : Application() {
    val redirects by lazy { RedirectStore(this) }
    val rules by lazy { RuleStore(this) }
}
