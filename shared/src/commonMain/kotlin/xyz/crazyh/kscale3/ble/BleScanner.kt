package xyz.crazyh.kscale3.ble

import kotlinx.coroutines.flow.Flow
import xyz.crazyh.kscale3.protocol.isValidMacAddress
import xyz.crazyh.kscale3.protocol.putU16Le
import xyz.crazyh.kscale3.protocol.toHex

private val scale3Name = Regex("HUAWEI Scale 3(?:-[a-z0-9]+)?", RegexOption.IGNORE_CASE)

data class BleAdvertisement(
    val name: String?,
    /** Android 为 MAC，iOS 为 CoreBluetooth UUID，只用于连接。 */
    val identifier: String,
    val rssi: Int,
    /** 厂商数据可能先于设备名到达。名称匹配前不用于配对。 */
    internal val manufacturerMac: String? = null,
) {
    /** Android 沿用扫描地址。iOS 只对已知型号解释六字节厂商数据。 */
    val suggestedMac: String?
        get() = identifier.takeIf { it.isValidMacAddress() }
            ?: manufacturerMac?.takeIf { scale3Name.matches(name.orEmpty().trim()) }

    /** 同一次扫描内合并广播和扫描响应，信号强度始终用最新值。 */
    internal fun mergePrevious(previous: BleAdvertisement?): BleAdvertisement {
        if (previous == null || previous.identifier != identifier) return this
        return copy(
            name = name?.takeIf { it.isNotBlank() } ?: previous.name,
            manufacturerMac = manufacturerMac ?: previous.manufacturerMac,
        )
    }
}

/** Scale 3 的 AD 07 FF 后是反序地址。Kable 已将开头两字节按小端序拆为 code。 */
internal fun scaleMacCandidate(code: Int, data: ByteArray): String? {
    if (code !in 0..0xffff || data.size != 4) return null
    val bytes = ByteArray(6)
    bytes.putU16Le(0, code)
    data.copyInto(bytes, 2)
    if (bytes.all { it == 0.toByte() } || bytes.all { it == 0xff.toByte() }) return null
    bytes.reverse()
    return bytes.toHex().uppercase().chunked(2).joinToString(":")
}

/** BLE 扫描薄封装；疑似秤的排序由调用方决定。 */
interface BleScanner {
    fun scan(): Flow<BleAdvertisement>
}
