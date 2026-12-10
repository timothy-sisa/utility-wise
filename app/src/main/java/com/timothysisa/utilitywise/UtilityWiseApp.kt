package com.timothysisa.utilitywise

import android.app.Application
import com.timothysisa.utilitywise.data.UtilityRepository

/** Connects the repository to the database once, before any screen opens. */
class UtilityWiseApp : Application() {
    override fun onCreate() {
        super.onCreate()
        UtilityRepository.init(this)
    }
}
