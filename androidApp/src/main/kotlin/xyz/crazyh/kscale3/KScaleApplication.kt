package xyz.crazyh.kscale3

import android.app.Application
import xyz.crazyh.kscale3.data.db.DriverFactory
import xyz.crazyh.kscale3.di.AppContainer

class KScaleApplication : Application() {
    // Activity 重建后，新页面与保留的 ViewModel 继续共享 SQLDelight 的查询通知。
    val container by lazy { AppContainer(DriverFactory(this)) }
}
