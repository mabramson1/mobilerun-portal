package com.mobilerun.portal.service

import android.content.pm.ServiceInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class LongRunningForegroundServiceTest {

    @Test
    fun usesDataSyncBeforeAndroid14() {
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC, LongRunningForegroundService.type(33))
    }

    @Test
    fun usesSpecialUseFromAndroid14_soAndroid15DataSyncLimitNeverApplies() {
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, LongRunningForegroundService.type(34))
        assertEquals(ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE, LongRunningForegroundService.type(35))
    }
}
