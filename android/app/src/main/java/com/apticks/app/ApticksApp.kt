package com.apticks.app

import android.app.Application

class ApticksApp : Application() {
    val container by lazy { AppContainer(this) }
}
