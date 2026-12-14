package xyz.crazyh.kscale3.ble

import com.juul.kable.Advertisement
import com.juul.kable.Scanner
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import xyz.crazyh.kscale3.isIosPlatform

/** Kable 扫描实装：映射 Advertisement → [BleAdvertisement]（筛选/排序由调用方决定）。 */
class KableBleScanner(private val scanner: Scanner<out Advertisement>) : BleScanner {

    private val ios = isIosPlatform()

    override fun scan(): Flow<BleAdvertisement> = scanner.advertisements.map { adv ->
        BleAdvertisement(
            name = adv.name?.takeIf { it.isNotBlank() } ?: adv.peripheralName,
            identifier = adv.identifier.toString(),
            rssi = adv.rssi,
            manufacturerMac = if (ios) {
                adv.manufacturerData?.let { scaleMacCandidate(it.code, it.data) }
            } else null,
        )
    }
}
