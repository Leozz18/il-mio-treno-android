package it.ilmiotreno.app.notifications

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AlertNotifyPolicyTest {

    @Test
    fun `alerts are not onlyAlertOnce and cancel before republish`() {
        assertFalse(AlertNotifyPolicy.ONLY_ALERT_ONCE)
        assertTrue(AlertNotifyPolicy.shouldCancelBeforeRepublish())
    }
}
