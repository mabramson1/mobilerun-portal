package com.mobilerun.portal.service

import android.app.Notification
import android.app.Service
import android.content.pm.ServiceInfo
import android.os.Build

/**
 * Foreground type for Portal's always-on services (local servers, reverse
 * connection, keep-alive).
 *
 * Apps targeting Android 15 may run dataSync foreground services for only
 * 6 hours in 24; after that the system calls onTimeout() and crashes the app
 * if the service keeps running. These services are meant to stay up, so on
 * Android 14+ they run as specialUse, which has no time limit. Older
 * versions keep dataSync, which has no limit there.
 */
internal object LongRunningForegroundService {

    fun type(sdkInt: Int = Build.VERSION.SDK_INT): Int =
        if (sdkInt >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        }

    fun startForeground(service: Service, notificationId: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            service.startForeground(notificationId, notification, type())
        } else {
            service.startForeground(notificationId, notification)
        }
    }
}
