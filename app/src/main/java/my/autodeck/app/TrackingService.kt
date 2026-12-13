package my.autodeck.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.os.Looper

class TrackingService : Service(), LocationListener {

    private var last: Location? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel("trip", "Trip tracking", NotificationManager.IMPORTANCE_LOW)
        nm.createNotificationChannel(channel)
        val n: Notification = Notification.Builder(this, "trip")
            .setContentTitle("Autodeck")
            .setContentText("Tracking your trip")
            .setSmallIcon(android.R.drawable.ic_menu_mylocation)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
        } else {
            startForeground(1, n)
        }
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        try {
            lm.requestLocationUpdates(
                LocationManager.GPS_PROVIDER, 4000L, 5f, this, Looper.getMainLooper()
            )
        } catch (e: SecurityException) {
            stopSelf()
        } catch (e: IllegalArgumentException) {
            stopSelf()
        }
        return START_STICKY
    }

    override fun onLocationChanged(location: Location) {
        Store.lat = location.latitude
        Store.lon = location.longitude
        Store.hasFix = true
        if (location.hasBearing() && location.speed > 1.5f) Store.bearing = location.bearing.toDouble()
        Store.speedKmh = if (location.hasSpeed()) location.speed * 3.6 else 0.0
        if (location.hasAccuracy() && location.accuracy > 40f) return
        val p = last
        if (p != null) {
            val d = p.distanceTo(location)
            if (d >= 3f && d < 1000f) {
                Store.liveMeters = Store.liveMeters + d
            }
        }
        last = location
    }

    @Deprecated("Needed on older Android versions")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {
    }

    override fun onProviderEnabled(provider: String) {
    }

    override fun onProviderDisabled(provider: String) {
    }

    override fun onDestroy() {
        Store.speedKmh = 0.0
        val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
        lm.removeUpdates(this)
        super.onDestroy()
    }
}
