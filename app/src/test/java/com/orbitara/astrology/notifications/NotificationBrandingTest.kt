package com.orbitara.astrology.notifications

import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.orbitara.astrology.R
import com.orbitara.astrology.utils.NotificationHelper
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [32], application = Application::class)
class NotificationBrandingTest {
    @Test fun notificationUsesOriginalMarkAndHasNoSideThumbnail() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        NotificationHelper.showDailyNotification(context, "Your daily reading", "A quiet moment for your day.")
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notification = shadowOf(manager).allNotifications.single()
        assertEquals(R.drawable.orbitara_logo_white, notification.smallIcon.resId)
        assertNull(notification.getLargeIcon())
        assertEquals("Your daily reading", notification.extras.getString(Notification.EXTRA_TITLE))
        assertEquals("A quiet moment for your day.", notification.extras.getString(Notification.EXTRA_TEXT))
    }

    @Test fun backgroundPushesUseTheSameOriginalMark() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        val info = context.packageManager.getApplicationInfo(context.packageName, PackageManager.GET_META_DATA)
        assertEquals(R.drawable.orbitara_logo_white,
            info.metaData.getInt("com.google.firebase.messaging.default_notification_icon"))
    }
}
