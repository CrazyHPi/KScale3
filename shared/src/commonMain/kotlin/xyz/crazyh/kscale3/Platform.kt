package xyz.crazyh.kscale3

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

/** iOS（含 iPadOS）判定：连接标识与物理地址分开处理。 */
fun isIosPlatform(): Boolean = getPlatform().name.let { it.startsWith("iOS") || it.startsWith("iPadOS") }