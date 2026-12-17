package xyz.crazyh.kscale3.ui.vm

import androidx.lifecycle.viewModelScope
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import xyz.crazyh.kscale3.ble.BleAdvertisement
import xyz.crazyh.kscale3.ble.BleScanner
import xyz.crazyh.kscale3.ble.GattUuids
import xyz.crazyh.kscale3.data.db.KScale3Database
import xyz.crazyh.kscale3.di.AppContainer
import xyz.crazyh.kscale3.domain.Sex
import xyz.crazyh.kscale3.domain.UserProfileDraft
import xyz.crazyh.kscale3.domain.WeightUnit
import xyz.crazyh.kscale3.session.SessionError
import xyz.crazyh.kscale3.session.SessionState
import xyz.crazyh.kscale3.session.TEST_MAC
import xyz.crazyh.kscale3.session.TestScale
import xyz.crazyh.kscale3.session.biaPayload
import xyz.crazyh.kscale3.session.tarePayload
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModelTest {
    private val scale = TestScale()
    private var scanning = false

    private fun withVm(block: suspend TestScope.(SessionViewModel) -> Unit) = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val driver = JdbcSqliteDriver(JdbcSqliteDriver.IN_MEMORY)
        KScale3Database.Schema.create(driver)
        val container = AppContainer(
            databaseFactory = { KScale3Database(driver) },
            peripheralFactory = { scale.peripheral },
            scannerFactory = {
                object : BleScanner {
                    override fun scan() = flow {
                        scanning = true
                        try {
                            emit(BleAdvertisement("Scale 3", TEST_MAC, -42))
                            awaitCancellation()
                        } finally {
                            scanning = false
                        }
                    }
                }
            },
        )
        val vm = SessionViewModel(container)
        try {
            container.userRepository.insert(UserProfileDraft("tester", Sex.Male, 30, 175, null))
            assertTrue(vm.saveDevice("Scale 3", TEST_MAC, TEST_MAC))
            runCurrent()
            block(vm)
        } finally {
            vm.viewModelScope.cancel()
            runCurrent()
            driver.close()
            Dispatchers.resetMain()
        }
    }

    @Test
    fun failedRegistration_cannotRetryAsMeasurement() = withVm { vm ->
        val user = vm.users.value.single()
        vm.startRegistration(user)
        scale.handshake()
        scale.peripheral.awaitWrite()
        scale.collectFrames(GattUuids.HUID_TARE, 4)
        testScheduler.advanceUntilIdle()
        val failure = assertIs<SessionState.Failed>(vm.sessionState.value)
        assertTrue(failure.duringRegistration)
        assertEquals(SessionError.Timeout("tare"), failure.error)
        val writes = scale.peripheral.attempts.size
        vm.startWeighIn(user)
        runCurrent()
        assertEquals(writes, scale.peripheral.attempts.size)
        assertFalse(vm.busy.value)
        assertEquals(SessionState.Failed(SessionError.UserNotRecognised), vm.sessionState.value)
    }

    private suspend fun TestScope.registerAndCancelBia(vm: SessionViewModel) {
        vm.startRegistration(vm.users.value.single())
        scale.handshake()
        scale.peripheral.awaitWrite()
        scale.collectFrames(GattUuids.HUID_TARE, 4)
        scale.sendEncrypted(GattUuids.HUID_TARE, tarePayload())
        assertEquals(GattUuids.TIME_SYNC, scale.peripheral.awaitWrite().uuid)
        scale.sendStatus(GattUuids.TIME_SYNC, 0)
        scale.awaitQuery(GattUuids.SERIAL)
        scale.awaitQuery(GattUuids.MODEL)
        scale.awaitQuery(GattUuids.CONFIG)
        val profile = scale.profileExchange(code = 0)
        scale.awaitQuery(GattUuids.MODEL)
        runCurrent()
        assertEquals(profile.huid, vm.users.value.single().huid)
        scale.awaitQuery(GattUuids.OFFLINE_HISTORY)
        scale.awaitProfilePacket()
        scale.sendStatus(GattUuids.USER_PROFILE, 0)
        scale.awaitQuery(GattUuids.BIA)
        vm.cancelSession()
        runCurrent()
        val registered = vm.users.value.single()
        assertTrue(registered.isRegisteredOn(TEST_MAC))
        assertEquals(profile.huid, registered.huid)
        assertFalse(vm.busy.value)
        assertNull(vm.pendingResult.value)
    }

    @Test
    fun measurementLocksMemberUntilResultIsSaved() = withVm { vm ->
        registerAndCancelBia(vm)
        val user = vm.users.value.single()
        vm.startWeighIn(user)
        vm.selectMember(null)
        assertEquals(user.id, vm.selectedId.value)
        assertEquals(GattUuids.TIME_SYNC, scale.peripheral.awaitWrite().uuid)
        scale.sendStatus(GattUuids.TIME_SYNC, 0)
        scale.profileExchange(code = 0)
        scale.awaitQuery(GattUuids.MODEL)
        scale.awaitQuery(GattUuids.OFFLINE_HISTORY)
        scale.awaitProfilePacket()
        scale.sendStatus(GattUuids.USER_PROFILE, 0)
        scale.awaitQuery(GattUuids.BIA)
        scale.sendEncrypted(GattUuids.BIA, biaPayload())
        assertEquals(2, scale.awaitProfilePacket().type)
        testScheduler.advanceUntilIdle()
        assertEquals(user.id, vm.pendingResult.value?.userId)
        vm.selectMember(null)
        assertEquals(user.id, vm.selectedId.value)
        vm.savePendingMeasurement()
        vm.discardPendingMeasurement()
        assertEquals(user.id, vm.pendingResult.value?.userId)
        runCurrent()
        assertEquals(72.5, vm.latestByUser.value[user.id]?.weightKg)
        assertNull(vm.pendingResult.value)
        assertEquals(SessionState.Idle, vm.sessionState.value)
        vm.selectMember(null)
        assertNull(vm.selectedId.value)
    }

    @Test
    fun cancelAfterConfirmation_keepsHuidAndSwitchingScaleBlocksStaleUser() = withVm { vm ->
        registerAndCancelBia(vm)
        val registered = vm.users.value.single()
        val other = "11:22:33:44:55:66"
        vm.saveDevice("Other", other, other)
        runCurrent()
        vm.startWeighIn(registered)
        runCurrent()
        assertEquals(SessionState.Failed(SessionError.UserNotRecognised), vm.sessionState.value)
        assertFalse(vm.busy.value)
    }

    @Test
    fun factoryReset_onlySuccessfulReplyClearsPairingAndRegistration() = withVm { vm ->
        registerAndCancelBia(vm)
        suspend fun reset(code: Int): Boolean {
            val job = async { vm.factoryReset() }
            scale.awaitQuery(GattUuids.FACTORY_RESET)
            scale.sendStatus(GattUuids.FACTORY_RESET, code)
            return job.await()
        }
        assertFalse(reset(1))
        runCurrent()
        assertTrue(vm.users.value.single().isRegisteredOn(vm.device.value?.mac))
        assertTrue(reset(0))
        runCurrent()
        assertNull(vm.device.value)
        assertNull(vm.users.value.single().huid)
        assertEquals(SessionState.Idle, vm.sessionState.value)
    }

    @Test
    fun stopAndSave_cancelScanWithoutFailure() = withVm { vm ->
        vm.startScan()
        runCurrent()
        assertTrue(scanning)
        vm.stopScan()
        vm.startScan()
        runCurrent()
        assertTrue(vm.scanning.value)
        assertNull(vm.scanError.value)
        vm.saveDevice("Scale 3", TEST_MAC, TEST_MAC)
        runCurrent()
        assertFalse(scanning)
        assertFalse(vm.scanning.value)
        assertNull(vm.scanError.value)
    }

    @Test
    fun debugToggle_controlsExistingSessionAndClearsLog() = withVm { vm ->
        vm.setWeightUnit(WeightUnit.Lb)
        scale.handshake(autoQueryUnit = false)
        assertEquals(GattUuids.WEIGHT_UNIT_SET, scale.peripheral.awaitWrite().uuid)
        scale.sendUnitReply(GattUuids.WEIGHT_UNIT_SET, 0)
        runCurrent()
        assertTrue(vm.frameLog.value.isEmpty())
        vm.setDebugEnabled(true)
        vm.setWeightUnit(WeightUnit.Kg)
        assertEquals(GattUuids.WEIGHT_UNIT_SET, scale.peripheral.awaitWrite().uuid)
        scale.sendUnitReply(GattUuids.WEIGHT_UNIT_SET, 0)
        runCurrent()
        assertTrue(vm.frameLog.value.any { it.startsWith("[TX") })
        vm.setDebugEnabled(false)
        assertTrue(vm.frameLog.value.isEmpty())
        assertEquals(1, scale.peripheral.connectCount)
    }
}
