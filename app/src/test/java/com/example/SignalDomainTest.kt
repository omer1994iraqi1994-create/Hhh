package com.example

import com.example.data.network.TelephonyMonitor
import com.example.domain.model.NetworkGeneration
import com.example.domain.model.SignalQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignalDomainTest {

    @Test
    fun `signal quality classification thresholds are accurate`() {
        assertEquals(SignalQuality.EXCELLENT, SignalQuality.classify(dbm = -78))
        assertEquals(SignalQuality.GOOD, SignalQuality.classify(dbm = -92))
        assertEquals(SignalQuality.FAIR, SignalQuality.classify(dbm = -105))
        assertEquals(SignalQuality.POOR, SignalQuality.classify(dbm = -118))
        assertEquals(SignalQuality.UNAVAILABLE, SignalQuality.classify(dbm = null, rsrp = null))
    }

    @Test
    fun `asiacell network detection matches mcc mnc and names`() {
        assertTrue(TelephonyMonitor.isAsiacellNetwork(null, null, "41805"))
        assertTrue(TelephonyMonitor.isAsiacellNetwork("Asiacell", null, null))
        assertTrue(TelephonyMonitor.isAsiacellNetwork("آسياسيل", null, null))
        assertFalse(TelephonyMonitor.isAsiacellNetwork("OtherCarrier", null, "41820"))
    }

    @Test
    fun `band estimation resolves common Iraq LTE and 5G bands`() {
        assertEquals("Band 3 (1800 MHz)", TelephonyMonitor.estimateLteBand(1500))
        assertEquals("Band 7 (2600 MHz)", TelephonyMonitor.estimateLteBand(3000))
        assertEquals("Band 20 (800 MHz)", TelephonyMonitor.estimateLteBand(6300))
        assertEquals("n78 (3500 MHz)", TelephonyMonitor.estimateNrBand(630000))
    }

    @Test
    fun `generation resolution prefers 5G NR when reported`() {
        assertEquals(
            NetworkGeneration.GEN_5G,
            TelephonyMonitor.resolveGeneration(
                cellGeneration = NetworkGeneration.GEN_5G,
                dataNetworkType = android.telephony.TelephonyManager.NETWORK_TYPE_NR,
                overrideType = 0,
            ),
        )
    }
}
