package com.superretro.corepack.local

import android.app.Service
import android.content.Intent
import android.os.IBinder

class CorePackMarkerService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null
}
