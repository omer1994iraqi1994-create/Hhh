package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AppDatabase
import com.example.data.local.SignalReadingEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun `app name and main dashboard controls render in Arabic RTL`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Asiacell Ultra Signal Booster 4G/5G").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_list").performScrollToNode(hasTestTag("optimize_button"))
        composeRule.onNodeWithTag("optimize_button").assertIsDisplayed()

        // Navigate to Tower Analysis tab
        composeRule.onNodeWithText("الأبراج").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tower_refresh_button").assertIsDisplayed()

        // Navigate to Speed Test tab
        composeRule.onNodeWithText("السرعة").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("speed_test_start_button").assertIsDisplayed()

        // Navigate to Advisor tab
        composeRule.onNodeWithText("المستشار").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("advisor_toggle_button").assertIsDisplayed()

        // Navigate to History & Alerts tab
        composeRule.onNodeWithText("السجل").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("history_list").performScrollToNode(hasTestTag("export_report_button"))
        composeRule.onNodeWithTag("export_report_button").assertIsDisplayed()
    }

    @Test
    fun `room database persists and queries signal readings`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.signalReadingDao()
            dao.insert(
                SignalReadingEntity(
                    timestamp = 1_700_000_000_000L,
                    operatorName = "Asiacell",
                    isAsiacell = true,
                    networkGeneration = "GEN_4G",
                    networkTypeLabel = "4G LTE",
                    dbm = -88,
                    rsrp = -88,
                    rsrq = -9,
                    sinr = 16,
                    rssi = -65,
                    cellId = 123456L,
                    pci = 120,
                    tac = 4001,
                    earfcn = 1500,
                    qualityCode = "GOOD",
                    internetConnected = true,
                ),
            )
            val list = dao.observeLatestReadings(10).first()
            assertEquals(1, list.size)
            assertEquals(-88, list.first().dbm)
            assertTrue(list.first().isAsiacell)
        } finally {
            db.close()
        }
    }
}
