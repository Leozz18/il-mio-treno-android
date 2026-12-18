package it.ilmiotreno.app.service

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TripEndPolicyTest {

    @Test
    fun `automatic end keeps alert notifications`() {
        assertFalse(TripEndPolicy.cancelAlertNotifications(userInitiatedStop = false))
        assertTrue(TripEndPolicy.cancelOngoingNotification())
    }

    @Test
    fun `user stop cancels alerts and ongoing`() {
        assertTrue(TripEndPolicy.cancelAlertNotifications(userInitiatedStop = true))
        assertTrue(TripEndPolicy.cancelOngoingNotification())
    }
}
