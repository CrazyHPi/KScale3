package xyz.crazyh.kscale3.ble

import xyz.crazyh.kscale3.protocol.ScaleCrypto
import xyz.crazyh.kscale3.protocol.hexToBytes
import xyz.crazyh.kscale3.ui.screens.ScanSelection
import xyz.crazyh.kscale3.ui.screens.visibleDevices
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ScaleAdvertisementTest {
    private val id = "00000000-0000-0000-0000-00000000f00d"
    private val mac = "AA:BB:CC:DD:EE:FF"
    private val ad = BleAdvertisement(null, id, -50, scaleMacCandidate(0xeeff, "ddccbbaa".hexToBytes()))
    private val response = BleAdvertisement("HUAWEI Scale 3-000", id, -48)

    @Test
    fun restoreKableCodeLittleEndianAndReverseAllSixBytes() {
        val result = response.mergePrevious(ad)
        assertEquals(id, result.identifier)
        assertEquals(mac, result.suggestedMac)
        assertContentEquals(
            "d0d01fae597b65147ee89b03e26dd8ec".hexToBytes(),
            ScaleCrypto.deriveRootKey(requireNotNull(result.suggestedMac)),
        )
        assertEquals("01:02:03:04:00:05", scaleMacCandidate(5, byteArrayOf(4, 3, 2, 1)))
    }

    @Test
    fun acceptEitherOrderAndRetainBothFieldsOnRssiUpdates() {
        val combined = ad.mergePrevious(response)
        assertEquals(mac, combined.suggestedMac)
        val update = BleAdvertisement(null, id, -65).mergePrevious(combined)
        assertEquals(mac, update.suggestedMac)
        assertEquals(response.name, update.name)
        assertEquals(-65, update.rssi)
    }

    @Test
    fun ignoreUnknownDeviceWrongLengthAndPlaceholderValues() {
        assertNull(ad.suggestedMac)
        assertNull(response.suggestedMac)
        assertNull(response.copy(name = "Other Scale 3").mergePrevious(ad).suggestedMac)
        assertNull(response.copy(identifier = "other").mergePrevious(ad).suggestedMac)
        for (length in listOf(0, 3, 5, 6)) assertNull(scaleMacCandidate(1, ByteArray(length)))
        assertNull(scaleMacCandidate(0, ByteArray(4)))
        assertNull(scaleMacCandidate(65535, ByteArray(4) { -1 }))
    }

    @Test
    fun lateAdvertisementFillsSelectionAndNeverOverwritesEditsOrOtherDevices() {
        val selected = ScanSelection().select(id)
        assertEquals("", selected.macInput(response))
        val complete = ad.mergePrevious(response)
        assertEquals(mac, selected.macInput(complete))
        val manual = selected.copy(manualMac = "12:34:56:78:90:AB")
        assertEquals(manual.manualMac, manual.select(id).macInput(complete))
        assertEquals("", manual.select("other").macInput(response.copy(identifier = "other")))
        assertEquals("", manual.copy(manualMac = "").macInput(complete))
    }

    @Test
    fun filterKeepsScaleOrderAndRestoresAllDevicesWithoutRescanning() {
        val otherScale = BleAdvertisement("haigeble", "scale", -60)
        val headset = BleAdvertisement("Headphones", "other", -40)
        val results = listOf(otherScale, headset, ad)
        assertEquals(listOf(otherScale), results.visibleDevices(onlyLikelyScales = true))
        assertEquals(listOf(otherScale, headset, ad), results.visibleDevices(onlyLikelyScales = false))

        val updated = listOf(response.mergePrevious(ad), otherScale, headset)
        assertEquals(updated.take(2), updated.visibleDevices(onlyLikelyScales = true))
    }

    @Test
    fun androidKeepsPlatformAddress() {
        val android = ad.copy(identifier = "11:22:33:44:55:66", name = response.name)
        assertEquals(android.identifier, android.suggestedMac)
    }
}
