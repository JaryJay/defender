package com.jaryjay.defender

import android.app.Application
import com.jaryjay.defender.data.RedirectStore
import com.jaryjay.defender.data.SiteStore

class DefenderApp : Application() {
    val redirects by lazy { RedirectStore(this) }
    val sites by lazy { SiteStore(this) }
}
