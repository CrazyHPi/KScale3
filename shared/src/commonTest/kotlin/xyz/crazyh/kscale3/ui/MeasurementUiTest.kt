package xyz.crazyh.kscale3.ui

import xyz.crazyh.kscale3.domain.Sex
import xyz.crazyh.kscale3.ui.preview.previewDevice
import xyz.crazyh.kscale3.ui.preview.previewUsers
import xyz.crazyh.kscale3.ui.screens.ReadingStatus
import xyz.crazyh.kscale3.ui.screens.fatStatus
import xyz.crazyh.kscale3.ui.screens.heartStatus
import xyz.crazyh.kscale3.ui.screens.measurementChange
import xyz.crazyh.kscale3.ui.screens.selectedMember
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MeasurementUiTest {
    @Test
    fun readingsDistinguishMissingLowAndHigh() {
        assertEquals(ReadingStatus.Missing, heartStatus(0))
        assertEquals(ReadingStatus.Low, heartStatus(55))
        assertEquals(ReadingStatus.InRange, heartStatus(60))
        assertEquals(ReadingStatus.InRange, heartStatus(100))
        assertEquals(ReadingStatus.High, heartStatus(101))
        assertEquals(ReadingStatus.Low, fatStatus(9.2, Sex.Male))
        assertEquals(ReadingStatus.InRange, fatStatus(20.0, Sex.Male))
        assertEquals(ReadingStatus.High, fatStatus(21.3, Sex.Male))
        assertEquals(ReadingStatus.InRange, fatStatus(21.3, Sex.Female))
        assertEquals(ReadingStatus.Low, fatStatus(19.9, Sex.Female))
    }

    @Test
    fun changeUsesDisplayPrecisionAndMetricUnit() {
        assertEquals("0.0 kg", measurementChange(-0.01))
        assertEquals("↓ 0.6 kg", measurementChange(70.2 - 70.8))
        assertEquals("↑ 1.2 个百分点", measurementChange(1.2, "个百分点"))
    }

    @Test
    fun explicitMemberIncludesUnregisteredAndFallbackPrefersRegistered() {
        val users = previewUsers.reversed()
        val mac = previewDevice.mac
        assertEquals(1L, selectedMember(users, null, mac)?.id)
        assertEquals(2L, selectedMember(users, 2, mac)?.id)
        assertEquals(1L, selectedMember(users, 99, mac)?.id)
        assertNull(selectedMember(emptyList(), 1, mac))
    }
}
