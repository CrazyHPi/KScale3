package xyz.crazyh.kscale3.session

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import xyz.crazyh.kscale3.ble.BlePeripheral
import xyz.crazyh.kscale3.ble.GattUuids
import xyz.crazyh.kscale3.domain.BodyCompositionEstimator
import xyz.crazyh.kscale3.domain.HuidGenerator
import xyz.crazyh.kscale3.domain.MeasurementResult
import xyz.crazyh.kscale3.domain.Sex
import xyz.crazyh.kscale3.domain.UserProfile
import xyz.crazyh.kscale3.domain.UserProfileDraft
import xyz.crazyh.kscale3.domain.WeightUnit
import xyz.crazyh.kscale3.protocol.Frame
import xyz.crazyh.kscale3.protocol.FrameMagic
import xyz.crazyh.kscale3.protocol.MacAddress
import xyz.crazyh.kscale3.protocol.ProtocolConstants
import xyz.crazyh.kscale3.protocol.ScaleCrypto
import xyz.crazyh.kscale3.protocol.crypto.secureRandomBytes
import xyz.crazyh.kscale3.protocol.isValidMacAddress
import xyz.crazyh.kscale3.protocol.packets.BiaMeasurement
import xyz.crazyh.kscale3.protocol.packets.TareResponse
import xyz.crazyh.kscale3.protocol.packets.UserProfilePacket
import xyz.crazyh.kscale3.protocol.packets.WeightUnitPacket
import xyz.crazyh.kscale3.protocol.toHex
import kotlin.math.roundToInt

/**
 * Scale session state machine (PLAN zh-CN docs; control scale3.py Scale3Driver.run).
 *
 * **Persistent connection**: the first operation connects + handshakes; the connection and
 * WorkKey are kept afterwards, so later operations skip both. If the scale drops the link,
 * the next operation reconnects and re-handshakes. Only [close] disconnects.
 *
 * Structured concurrency: the operation itself (and its notify collectors / disconnect
 * watcher / timeouts) runs in the caller coroutine context, so `runTest` virtual time
 * makes e.g. the 120s BIA timeout fire instantly. Collectors are started per operation
 * (cheap CCCD re-subscribe, no reconnect) and cancelled when the operation ends.
 *
 * Deliberate deviations from the Python reference (PLAN diff notes 1/2/5/7/8):
 * tokenA verification, 0x31 Code 1/2 branches, 20ms inter-frame gap only on 0x25/0x29,
 * strict 0x2D status handling, unbind step default off.
 */
class ScaleSessionImpl(
    private val peripheral: BlePeripheral,
    private val options: SessionOptions = SessionOptions(),
) : ScaleSession {

    private val _state = MutableStateFlow<SessionState>(SessionState.Idle)
    override val state: StateFlow<SessionState> = _state.asStateFlow()

    private val _hardwareInfo = MutableStateFlow(HardwareInfo())
    override val hardwareInfo: StateFlow<HardwareInfo> = _hardwareInfo.asStateFlow()

    /** 操作串行化：同一连接上同时只允许一个 pair/measure/单位操作。 */
    private val operationMutex = Mutex()

    /** [close] 的断连收尾（close 非 suspend，且需脱离已取消的调用方作用域）。 */
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 连接级会话密钥；仅在同一连接内有效，断连后置空（下次操作重新握手）。 */
    private var workKey: ByteArray? = null

    private var activeJob: Job? = null

    private var closed = false

    override suspend fun pair(
        user: UserProfileDraft,
        mac: MacAddress,
        onRegistered: suspend (String) -> Unit,
    ): PairingResult {
        val huid = HuidGenerator.generate()
        return try {
            val output = runOperation(mac, Mode.Pairing(user, huid, onRegistered))
            _state.value = SessionState.Paired(huid)
            PairingResult.Success(huid, output.result)
        } catch (e: SessionException) {
            PairingResult.Failure(e.error)
        }
    }

    override suspend fun measure(user: UserProfile, mac: MacAddress): MeasurementResult {
        if (!mac.isValidMacAddress()) failMeasurement(SessionError.MacInvalid)
        val huid = user.huid?.takeIf { user.isRegisteredOn(mac) }
            ?: failMeasurement(SessionError.UserNotRecognised)
        val output = runOperation(mac, Mode.Routine(user, huid))
        val result = requireNotNull(output.result)
        _state.value = SessionState.Done(result)
        return result
    }

    private fun failMeasurement(error: SessionError): Nothing {
        _state.value = SessionState.Failed(error)
        throw SessionException(error)
    }

    override suspend fun readWeightUnit(mac: MacAddress): WeightUnit =
        runAuxiliaryOperation(mac) { io -> queryWeightUnit(io) }

    override suspend fun setWeightUnit(unit: WeightUnit, mac: MacAddress) {
        runAuxiliaryOperation(mac) { io ->
            // 无响应写（TECH.md §7.3）；确认是同特征的 Indication `BD 04 00 00`
            io.writeRaw(
                GattUuids.WEIGHT_UNIT_SET,
                WeightUnitPacket.setFrame(unit.code),
                withResponse = false
            )
            val frame = io.await(GattUuids.WEIGHT_UNIT_SET, "weightUnitSet", options.timing.unit)
            val code = WeightUnitPacket.replyCode(frame.payload)
            if (code != 0) throw SessionException(
                SessionError.UnexpectedReply(
                    "weightUnitSet",
                    code
                )
            )
            // 设置确认 status 0 即成功。⚠️ 不要紧接着回读：真机日志（2026-10-29）显示
            // 秤的 status 0 只是"命令已接收"，单位应用是异步的，立即回读会拿到切换前的旧值
            // （8 次切换中 6 次如此），导致 UI 闪回旧单位且持久化错误。
            // 单位同步交给「新连接握手后自动查询」和「进入设置页刷新」这两个稳定时机。
            _hardwareInfo.value = _hardwareInfo.value.copy(weightUnit = unit)
        }
    }

    override suspend fun factoryReset(mac: MacAddress) {
        runAuxiliaryOperation(mac) { io ->
            // 与查询帧字节相同；语义由目标特征 4599778a 决定（TECH.md §7.4）
            io.writeRaw(
                GattUuids.FACTORY_RESET,
                ProtocolConstants.FACTORY_RESET,
                withResponse = false
            )
            val frame =
                io.await(GattUuids.FACTORY_RESET, "factoryReset", options.timing.factoryReset)
            val code = statusCode(frame, "factoryReset")
            if (code != 0) throw SessionException(
                SessionError.UnexpectedReply("factoryReset", code)
            )
            // status 0 后秤会主动断开并清除绑定；断连由调用方 close() 收尾，
            // 本次操作不在此等待（避免与断连 watcher 竞争）。
        }
    }

    /** 通用查询 `db0300c140`（无响应写，TECH.md §7.3）；成功时同步 [hardwareInfo]。 */
    private suspend fun queryWeightUnit(io: FrameIo): WeightUnit {
        io.writeRaw(
            GattUuids.WEIGHT_UNIT_QUERY,
            ProtocolConstants.QUERY_ARM,
            withResponse = false
        )
        val frame = io.await(GattUuids.WEIGHT_UNIT_QUERY, "weightUnit", options.timing.unit)
        val code = WeightUnitPacket.replyCode(frame.payload)
        val unit = code?.let(WeightUnit::fromCode)
            ?: throw SessionException(SessionError.UnexpectedReply("weightUnit", code))
        _hardwareInfo.value = _hardwareInfo.value.copy(weightUnit = unit)
        return unit
    }

    /**
     * 软查询：失败只记日志并返回 null（重连自动查询/设置回读不应打断主流程）。
     * 取消与断链不吞——断链由断连 watcher 统一收尾。
     */
    private suspend fun queryWeightUnitSoft(io: FrameIo): WeightUnit? = try {
        queryWeightUnit(io)
    } catch (e: CancellationException) {
        throw e
    } catch (e: SessionException) {
        if (e.error == SessionError.Disconnected) throw e
        options.onLog?.invoke("weightUnit query failed (ignored): ${e.error}")
        null
    } catch (e: Exception) {
        options.onLog?.invoke("weightUnit query failed (ignored)")
        null
    }

    override fun cancelOperation() {
        activeJob?.cancel()
    }

    override fun close() {
        closed = true
        _state.value = SessionState.Idle
        activeJob?.cancel()
        // UNDISPATCHED：disconnect() 不挂起时（如 Fake）立即完成；真机挂起后转 Default 继续
        cleanupScope.launch(start = CoroutineStart.UNDISPATCHED) {
            runCatching { peripheral.disconnect() }
        }
    }

    // ---- session skeleton ----

    private sealed class Mode {
        abstract val huid: String
        abstract val sex: Sex
        abstract val age: Int
        abstract val heightCm: Int

        /** 0x31 type=0 Estimated Weight: pairing uses 0x2D tare, routine uses last measurement. */
        abstract val fallbackWeightDg: Int

        class Pairing(
            val draft: UserProfileDraft,
            override val huid: String,
            val onRegistered: suspend (String) -> Unit,
        ) : Mode() {
            override val sex: Sex get() = draft.sex
            override val age: Int get() = draft.age
            override val heightCm: Int get() = draft.heightCm
            override val fallbackWeightDg: Int get() = 0
        }

        class Routine(val user: UserProfile, override val huid: String) : Mode() {
            override val sex: Sex get() = user.sex
            override val age: Int get() = user.age
            override val heightCm: Int get() = user.heightCm
            override val fallbackWeightDg: Int
                get() = user.lastWeightKg?.let { (it * 100).roundToInt().coerceIn(0, 0xFFFF) } ?: 0
        }
    }

    private class SessionOutput(val result: MeasurementResult?)

    /**
     * 持久连接骨架：按需连接 + 握手 → [block] → 仅拆除本次操作的订阅/监视（**不断连**）。
     *
     * - 已连接且 WorkKey 有效：直接复用，不再 connect/握手。
     * - 秤主动断开：watcher 以 [SessionError.Disconnected] 取消本次操作并清空 WorkKey，
     *   下一次操作重新 connect + 握手。
     * - 失败原因不在此映射状态：配对流程的"Code 0 后断连仍算成功"需要调用方判断。
     */
    private suspend fun <T> withConnectedSession(
        mac: MacAddress,
        queryUnitOnConnect: Boolean = false,
        block: suspend (workKey: ByteArray, io: FrameIo) -> T,
    ): T = operationMutex.withLock {
        if (closed) throw SessionException(SessionError.Disconnected, "session closed")

        val rootKey = try {
            ScaleCrypto.deriveRootKey(mac)
        } catch (e: IllegalArgumentException) {
            throw SessionException(SessionError.MacInvalid, cause = e)
        }

        coroutineScope {
            activeJob = coroutineContext[Job]
            var linkLost = false
            var watcher: Job? = null
            var collectors: List<Job> = emptyList()
            try {
                if (!peripheral.isConnected.value) {
                    _state.value = SessionState.Connecting
                    try {
                        peripheral.connect()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        throw SessionException(SessionError.Disconnected, cause = e)
                    }
                    // 新连接 = 秤端会话状态已重置，旧 WorkKey 不再有效
                    workKey = null
                }

                // mid-session disconnect watcher (true -> false counts as disconnect)
                watcher = launch {
                    peripheral.isConnected.dropWhile { !it }.first { !it }
                    linkLost = true
                    throw SessionException(SessionError.Disconnected)
                }
                val io = FrameIo(peripheral, this, options.onLog)
                collectors = io.start()

                // 复用连接时订阅是异步重建的：等 CCCD 就绪再发首个写入，否则即时应答会丢
                // （真机：设置/查询单位在复用连接上漏掉 Indication，2s 超时）
                if (!io.awaitSubscriptions(options.timing.subscribe)) {
                    options.onLog?.invoke("subscribe wait timed out; continuing (optional characteristic?)")
                }

                var freshHandshake = false
                val key = workKey ?: run {
                    _state.value = SessionState.Handshaking
                    delay(options.timing.settle)
                    handshake(rootKey, io).also {
                        workKey = it
                        freshHandshake = true
                    }
                }
                // 重新连接（新握手）后向秤查询一次显示单位；软失败不影响本次操作
                if (freshHandshake && queryUnitOnConnect) queryWeightUnitSoft(io)
                block(key, io)
            } finally {
                // stop background children before the operation returns; the connection stays up
                watcher?.cancel()
                collectors.forEach { it.cancel() }
                // 断连后 WorkKey 作废；连接保持则留给下一次操作复用
                if (linkLost || !peripheral.isConnected.value) workKey = null
                activeJob = null
            }
        }
    }

    private suspend fun runOperation(mac: MacAddress, mode: Mode): SessionOutput {
        // 清掉上一次操作的终态：复用连接时 UI 不应短暂显示旧的 Done/Paired
        _state.value = SessionState.Idle

        // Reaching this point after measurementFlow() means 0x31 Code 0 confirmed the profile.
        // Mode 1 failures after that do not undo the flash registration (see pair() KDoc).
        var profileConfirmed = false
        var captured: MeasurementResult? = null

        return try {
            withConnectedSession(mac, queryUnitOnConnect = true) { workKey, io ->
                val profileWeightDg = when (mode) {
                    is Mode.Pairing -> bindingPreamble(workKey, mode.huid, io)
                    is Mode.Routine -> mode.fallbackWeightDg
                }

                // hard for both modes up to 0x31 Code 0 (registration/ownership proven)
                measurementFlow(workKey, mode, profileWeightDg, io) {
                    if (mode is Mode.Pairing) mode.onRegistered(mode.huid)
                    profileConfirmed = true
                }

                // BIA tail: Mode 1 failures do not undo the flash registration
                val result = try {
                    biaTail(workKey, mode, io) { captured = it }
                } catch (e: SessionException) {
                    if (mode is Mode.Pairing) {
                        options.onLog?.invoke("pairing BIA tail failed (${e.error}); registration kept")
                        null
                    } else {
                        throw e
                    }
                }
                SessionOutput(result)
            }
        } catch (e: SessionException) {
            // BIA 已解出、提交也已发出后才断连（如收尾静置期间）：测量结果仍然有效
            val capturedResult = captured
            if (capturedResult != null && e.error == SessionError.Disconnected) {
                options.onLog?.invoke("disconnected after measurement captured; result kept")
                return SessionOutput(capturedResult)
            }
            // A child coroutine failure (the disconnect watcher) bypasses the inner try/catch:
            // without this outer catch the state stays at AwaitingMeasurement forever and the
            // UI dialog cannot be dismissed.
            if (mode is Mode.Pairing && profileConfirmed && e.error == SessionError.Disconnected) {
                options.onLog?.invoke("pairing: disconnected after Code 0; registration kept")
                return SessionOutput(null)
            }
            _state.value = SessionState.Failed(e.error, duringRegistration = mode is Mode.Pairing)
            throw e
        }
    }

    /**
     * 轻量控制操作（单位读写、恢复出厂设置）：复用持久连接执行一次命令；
     * 结束后状态回到 [SessionState.Idle]（不进称重屏的错误条）。
     * 会话骨架与配对/称重共用（按需连接/握手、断连 watcher、帧日志），但不断开连接。
     */
    private suspend fun <T> runAuxiliaryOperation(
        mac: MacAddress,
        block: suspend (io: FrameIo) -> T,
    ): T = try {
        withConnectedSession(mac) { _, io -> block(io) }
    } finally {
        if (_state.value != SessionState.Idle) _state.value = SessionState.Idle
    }

    // ---- common handshake (0x21/0x25/0x29/0xD7) ----

    private suspend fun handshake(rootKey: ByteArray, io: FrameIo): ByteArray {
        _state.value = SessionState.Handshaking
        val timing = options.timing

        // 0x21: QUERY_ARM -> randA (>=16B)
        io.writeRaw(GattUuids.AUTH_REQ, ProtocolConstants.QUERY_ARM)
        val randAFrame = io.await(GattUuids.AUTH_REQ, "randA", timing.randA)
        val randA = randAFrame.payload.let {
            if (it.size < 16) throw SessionException(
                SessionError.UnexpectedReply("randA"),
                "randA ${it.size}B < 16B"
            )
            it.copyOfRange(0, 16)
        }

        // 0x25: randB(16B)+tokenB(32B), clear 0xDB in 4 frames (20ms gap)
        val randB = secureRandomBytes(16)
        val tokenB = ScaleCrypto.generateTokenB(randA, randB)
        io.writeFrames(
            GattUuids.AUTH_TOKENS,
            randB + tokenB,
            FrameMagic.PlainUpstream,
            timing.interFrameWrite
        )
        if (options.verifyTokenA) {
            val tokenAFrame = io.await(GattUuids.AUTH_TOKENS, "tokenA", timing.tokenA)
            val expected = ScaleCrypto.generateTokenA(randA, randB)
            val got = tokenAFrame.payload.let {
                if (it.size < 32) throw SessionException(
                    SessionError.UnexpectedReply("tokenA"),
                    "tokenA ${it.size}B < 32B"
                )
                it.copyOfRange(0, 32)
            }
            if (!got.contentEquals(expected)) throw SessionException(SessionError.TokenMismatch)
        }

        // 0x29: IV + AES-CTR(RootKey, WorkKey), 0xDC in 3 frames (20ms gap) -> Code 0
        // (Code 0 only means WorkKey installed, TECH.md section 2 note)
        val workKey = secureRandomBytes(16)
        io.writeFrames(
            GattUuids.WORK_KEY,
            ScaleCrypto.encryptAesCtr(rootKey, workKey),
            FrameMagic.EncryptedUpstream,
            timing.interFrameWrite,
        )
        val code = statusCode(io.await(GattUuids.WORK_KEY, "workKey", timing.workKey), "workKey")
        if (code != 0) throw SessionException(SessionError.UnexpectedReply("workKey", code))

        // 0xD7: raw 10B capability write (write-without-response; soft-fail like Python)
        try {
            io.writeRaw(
                GattUuids.CAPABILITIES,
                ProtocolConstants.CAPABILITY_BYTES,
                withResponse = false
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            options.onLog?.invoke("0xD7 capabilities write failed (ignored)")
        }
        return workKey
    }

    // ---- Mode 1 preamble (0x45 arm -> 0x2D HUID -> tare weigh-in) ----

    /** Returns tare weight in centi-kg: prerequisite for 0x31 Code 0 (TECH.md section 6 step 8). */
    private suspend fun bindingPreamble(workKey: ByteArray, huid: String, io: FrameIo): Int {
        val timing = options.timing

        // 0x45 arm (frame db04000120d9); no unbind step by default (diff note 8, see SessionOptions)
        io.writeFrames(GattUuids.BINDING, byteArrayOf(0x01), FrameMagic.PlainUpstream)
        io.awaitSoft(GattUuids.BINDING, "bindArm", timing.bindArm)

        // 0x2D: AES(WorkKey, HUID 30B) -> 0xDC frames written back-to-back
        val huid30 = ByteArray(30).also { buf ->
            val bytes = huid.encodeToByteArray()
            require(bytes.size <= 30) { "huid longer than 30B: $huid" }
            bytes.copyInto(buf)
        }
        io.writeFrames(
            GattUuids.HUID_TARE,
            ScaleCrypto.encryptAesCtr(workKey, huid30),
            FrameMagic.EncryptedUpstream
        )

        // Tare weigh-in reply: [status u8][tare u16le /100kg][pad].
        // Real-device finding (2026-10-25, 3 consecutive attempts): after the HUID write this unit
        // replies ONCE with a 15B message: status=1, weight ~57.5kg (varies 57.50/57.60), plus a
        // second u16 that varies ~5512..5570 (likely raw impedance). No status=0 message ever
        // arrives within the 25s window (nor after), so requiring status=0 always times out.
        // Interpretation: status here is a "weigh-in captured" flag, not 0x31's Code 1 meaning
        // ("no validation weigh-in"); accept status 0/1 as long as the weight is plausible.
        // (Earlier 2026-09-24 note assumed a separate status=0 tare would follow — not observed.)
        _state.value = SessionState.AwaitingTare
        val tareDg = withTimeoutOrNull(timing.tare) {
            var captured: Int? = null
            while (captured == null) {
                val frame = io.receive(GattUuids.HUID_TARE, "tare")
                val plain = decryptBody(workKey, frame, "tare")
                val tare = try {
                    TareResponse.decode(plain)
                } catch (e: IllegalArgumentException) {
                    throw SessionException(SessionError.UnexpectedReply("tare"), cause = e)
                }
                options.onLog?.invoke("[0x2D] status=${tare.status}")
                when {
                    (tare.status == 0 || tare.status == 1) && tare.weightKg in 1.0..300.0 ->
                        captured = (tare.weightKg * 100).roundToInt().coerceIn(0, 0xFFFF)

                    tare.status == 0 || tare.status == 1 -> Unit // no weigh-in yet: keep waiting
                    else -> throw SessionException(
                        SessionError.UnexpectedReply(
                            "tare",
                            tare.status
                        )
                    )
                }
            }
            captured
        }
        return tareDg ?: throw SessionException(SessionError.Timeout("tare"))
    }

    // ---- shared measurement stage ----

    /** Time sync -> 0x31 Code check -> queries/refresh. Hard for both modes. */
    private suspend fun measurementFlow(
        workKey: ByteArray,
        mode: Mode,
        profileWeightDg: Int,
        io: FrameIo,
        onProfileConfirmed: suspend () -> Unit,
    ) {
        val timing = options.timing

        // 0x52 time sync (private 8B layout, plaintext; ack soft)
        _state.value = SessionState.SyncingTime
        io.writeFrames(
            GattUuids.TIME_SYNC,
            options.timeProvider().encode(),
            FrameMagic.PlainUpstream
        )
        io.awaitSoft(GattUuids.TIME_SYNC, "timeSync", timing.timeSync)

        // Mode 1 only: serial/model/config queries (Python STEP3.5, diff note 4)
        if (mode is Mode.Pairing) {
            querySerial(io)
            queryModel(io)
            queryConfig(io)
        }

        // 0x31 profile type=0 (weight = tare / last measurement) -> Code is the ownership check
        _state.value = SessionState.SendingProfile
        val profile = UserProfilePacket(
            huid = mode.huid,
            uid = "",
            sex = if (mode.sex == Sex.Male) 1 else 0,
            age = mode.age,
            heightCm = mode.heightCm,
            weightDg = profileWeightDg,
            type = 0,
        )
        io.writeFrames(
            GattUuids.USER_PROFILE,
            ScaleCrypto.encryptAesCtr(workKey, profile.encode()),
            FrameMagic.EncryptedUpstream,
        )
        val code =
            statusCode(io.await(GattUuids.USER_PROFILE, "profile", timing.profileFirst), "profile")
        options.onLog?.invoke("[0x31 type=0 -> code=$code]")
        _state.value = SessionState.ProfileResponded(code)
        when (code) {
            0 -> onProfileConfirmed()
            1 -> throw SessionException(SessionError.MissingTare)
            2 -> throw SessionException(SessionError.UserNotRecognised)
            else -> throw SessionException(SessionError.UnexpectedReply("profile", code))
        }

        // "unbind" debug switch (default off; diff note 8)
        if (mode is Mode.Pairing && options.sendUnbindStep) {
            io.writeRaw(GattUuids.BINDING, ProtocolConstants.QUERY_ARM)
            io.awaitSoft(GattUuids.BINDING, "unbind", timing.bindArm)
        }

        // 0x7A/0x8F queries (both modes, Python STEP5)
        queryModel(io)
        queryHistory(io)

        // 0x31 refresh (same packet, new IV; ack soft, Python STEP6)
        io.writeFrames(
            GattUuids.USER_PROFILE,
            ScaleCrypto.encryptAesCtr(workKey, profile.encode()),
            FrameMagic.EncryptedUpstream,
        )
        io.awaitSoft(GattUuids.USER_PROFILE, "profileRefresh", timing.profileRefresh)
    }

    /**
     * 0x97 arm + BIA stream -> 0x31 commit. Failures here are soft for Mode 1 (registration kept).
     * [onCaptured] 在 BIA 解出后、提交前回调：若提交/收尾期间断连，调用方仍可保留测量结果。
     */
    private suspend fun biaTail(
        workKey: ByteArray,
        mode: Mode,
        io: FrameIo,
        onCaptured: (MeasurementResult) -> Unit = {},
    ): MeasurementResult {
        val timing = options.timing

        // 0x97 arm + BIA stream
        _state.value = SessionState.AwaitingMeasurement
        io.writeRaw(GattUuids.BIA, ProtocolConstants.QUERY_ARM)
        val bia = awaitBia(workKey, io)

        val estimates = BodyCompositionEstimator.estimate(
            weightKg = bia.weightKg,
            fatPct = bia.fatPct,
            heightCm = mode.heightCm,
            sex = mode.sex,
            age = mode.age,
        )
        val result = MeasurementResult(
            weightKg = bia.weightKg,
            fatPct = bia.fatPct,
            heartRate = bia.heartRate,
            feetImp = bia.feet,
            handsImp = bia.hands,
            deviceTs = deviceTsOf(bia),
            estimates = estimates,
        )
        onCaptured(result)

        // 0x31 commit type=2 (weight=0; no ack wait, settle 0.5s like Python)
        _state.value = SessionState.Committing
        val commit = UserProfilePacket(
            huid = mode.huid,
            uid = "",
            sex = if (mode.sex == Sex.Male) 1 else 0,
            age = mode.age,
            heightCm = mode.heightCm,
            weightDg = 0,
            type = 2,
        )
        io.writeFrames(
            GattUuids.USER_PROFILE,
            ScaleCrypto.encryptAesCtr(workKey, commit.encode()),
            FrameMagic.EncryptedUpstream,
        )
        delay(timing.commitSettle)
        return result
    }

    /**
     * 0x97: 38B BIA (0xCD decrypt / 0xBD plaintext, SUMMARY section 9); isPlausible filter
     * plus the "wait for last frame" switch (PLAN risk 7).
     */
    private suspend fun awaitBia(workKey: ByteArray, io: FrameIo): BiaMeasurement {
        var sawImplausible = false
        fun timeoutError() =
            if (sawImplausible) SessionException(SessionError.MacInvalid)
            else SessionException(SessionError.Timeout("bia"))

        try {
            val completed = withTimeoutOrNull(options.timing.bia) {
                val done = CompletableDeferred<BiaMeasurement>()
                val consumer = launch {
                    try {
                        var quiet: Job? = null
                        while (true) {
                            val frame = io.receive(GattUuids.BIA, "bia")
                            val plain = decryptBody(workKey, frame, "bia")
                            val bia = try {
                                BiaMeasurement.decode(plain)
                            } catch (e: IllegalArgumentException) {
                                sawImplausible = true
                                options.onLog?.invoke("BIA payload undecodable")
                                continue
                            }
                            if (options.rejectImplausibleBia && !bia.isPlausible()) {
                                sawImplausible = true
                                options.onLog?.invoke("BIA implausible frame filtered")
                                continue
                            }
                            options.onLog?.invoke("BIA decoded")
                            if (options.acceptFirstBiaFrame) {
                                done.complete(bia)
                                break
                            }
                            // "wait last frame": take the last frame inside the quiet window
                            quiet?.cancel()
                            val captured = bia
                            quiet = launch {
                                delay(options.biaQuietWindow)
                                done.complete(captured)
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        done.completeExceptionally(e)
                    }
                }
                try {
                    done.await()
                } finally {
                    consumer.cancel()
                }
            }
            return completed ?: throw timeoutError()
        } catch (e: TimeoutCancellationException) {
            throw timeoutError()
        }
    }

    // ---- query steps (soft timeout; results go to hardwareInfo) ----

    private suspend fun querySerial(io: FrameIo) {
        if (!peripheral.hasCharacteristic(GattUuids.SERIAL)) return
        val frame = query(io, GattUuids.SERIAL, "serial") ?: return
        // Scale 3 返回 4 字节头 + 16 字节 ASCII 序列号，兼容直接返回文本的设备。
        val data = frame.payload
        val serial = if (data.size == 20 &&
            data[0] == 0.toByte() && data[1] == 0x10.toByte() &&
            data[2] == 0x11.toByte() && data[3] == 0xb0.toByte()
        ) {
            data.decodeToString(4, data.size)
        } else textOf(frame)
        _hardwareInfo.value = _hardwareInfo.value.copy(serial = serial)
    }

    private suspend fun queryModel(io: FrameIo) {
        val frame = query(io, GattUuids.MODEL, "0x7A")
        if (frame != null) {
            _hardwareInfo.value = _hardwareInfo.value.copy(model = textOf(frame))
        }
    }

    private suspend fun queryConfig(io: FrameIo) {
        val frame = query(io, GattUuids.CONFIG, "0x62")
        if (frame != null && frame.payload.isNotEmpty()) {
            _hardwareInfo.value =
                _hardwareInfo.value.copy(configCode = frame.payload[0].toInt() and 0xFF)
        }
    }

    private suspend fun queryHistory(io: FrameIo) {
        val frame = query(io, GattUuids.OFFLINE_HISTORY, "0x8F")
        if (frame != null) {
            _hardwareInfo.value = _hardwareInfo.value.copy(historyRaw = frame.payload.toHex())
        }
    }

    private suspend fun query(io: FrameIo, uuid: String, step: String): Frame? {
        io.writeRaw(uuid, ProtocolConstants.QUERY_ARM)
        return io.awaitSoft(uuid, step, options.timing.query)
    }

    // ---- helpers ----

    /** 0xCD -> AES(WorkKey) decrypt; 0xBD -> plaintext as-is (same rule for 0x97 and 0x2D). */
    private fun decryptBody(workKey: ByteArray, frame: Frame, step: String): ByteArray =
        when (frame.magic) {
            FrameMagic.EncryptedDownstream -> try {
                ScaleCrypto.decryptAesCtr(workKey, frame.payload)
            } catch (e: IllegalArgumentException) {
                throw SessionException(SessionError.UnexpectedReply(step), cause = e)
            }

            FrameMagic.PlainDownstream -> frame.payload
            else -> throw SessionException(
                SessionError.UnexpectedReply(step),
                "unexpected upstream magic ${frame.magic}"
            )
        }

    /** Short status reply `bd 04 00 XX ...` -> payload first byte is the status code. */
    private fun statusCode(frame: Frame, step: String): Int {
        if (frame.payload.isEmpty()) throw SessionException(SessionError.UnexpectedReply(step))
        return frame.payload[0].toInt() and 0xFF
    }

    private fun textOf(frame: Frame): String =
        frame.payload.decodeToString().trim(Char(0), ' ', '\n', '\r')

    /** Device timestamp text: `Y-m-d-h-m-s+dow` (Measurement.deviceTs). */
    private fun deviceTsOf(bia: BiaMeasurement): String {
        fun p2(v: Int) = v.toString().padStart(2, '0')
        // 26B 真机包不带星期（dayOfWeek=0）——按日期推算；38B 布局直接用包内值
        val dow = bia.dayOfWeek.takeIf { it in 1..7 }
            ?: runCatching { LocalDate(bia.year, bia.month, bia.day).dayOfWeek.isoDayNumber }
                .getOrDefault(0)
        return "${bia.year}-${p2(bia.month)}-${p2(bia.day)}-${p2(bia.hour)}-${p2(bia.minute)}-${
            p2(
                bia.second
            )
        }+$dow"
    }
}
