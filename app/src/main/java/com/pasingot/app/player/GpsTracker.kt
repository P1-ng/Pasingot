package com.pasingot.app.player

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import com.pasingot.app.domain.Fix

/** Feeds GPS fixes to [onFix] while a session runs. Uses the phone's own GPS, no internet. */
class GpsTracker(context: Context, private val onFix: (Fix) -> Unit, private val onAvailable: (Boolean) -> Unit) {
    private val manager = context.getSystemService(LocationManager::class.java)

    private val listener = object : LocationListener {
        override fun onLocationChanged(l: Location) =
            onFix(Fix(l.latitude, l.longitude, if (l.hasAccuracy()) l.accuracy else 99f, l.elapsedRealtimeNanos / 1_000_000))
        override fun onProviderEnabled(provider: String) = onAvailable(true)
        override fun onProviderDisabled(provider: String) = onAvailable(false)
        // Phones before Android 11 crash without this one.
        @Deprecated("Deprecated in Java")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
    }

    @SuppressLint("MissingPermission")
    fun start(): Boolean {
        if (LocationManager.GPS_PROVIDER !in manager.allProviders) return false
        manager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, listener, Looper.getMainLooper())
        onAvailable(manager.isProviderEnabled(LocationManager.GPS_PROVIDER))
        return true
    }

    fun stop() = manager.removeUpdates(listener)

    companion object {
        fun allowed(context: Context) =
            context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }
}
