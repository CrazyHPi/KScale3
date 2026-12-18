package xyz.crazyh.kscale3.ui.i18n

import xyz.crazyh.kscale3.domain.ThemePreset

/** English strings. */
object EnStrings : AppStrings {

    // ---- Bottom tabs / profile tabs ----
    override val tabProfile: String = "Profile"
    override val tabWeighIn: String = "Weigh"
    override val tabUsers: String = "Users"
    override val tabHistory: String = "History"
    override val tabMembers: String = "Members"
    override val tabSettings: String = "Settings"

    // ---- Common buttons ----
    override val commonCancel: String = "Cancel"
    override val commonClose: String = "Close"
    override val commonHide: String = "Hide"
    override val commonRetry: String = "Retry"
    override val commonDelete: String = "Delete"
    override val commonEdit: String = "Edit"
    override val commonSave: String = "Save"
    override val commonBack: String = "Back"

    // ---- Session state ----
    override val sessionIdle: String = "Ready"
    override val sessionConnecting: String = "Connecting to scale…"
    override val sessionHandshaking: String = "Authenticating…"
    override val sessionAwaitingTare: String =
        "Step on the scale and stand still (verification weigh-in, barefoot)"

    override val sessionSyncingTime: String = "Syncing time…"
    override val sessionSendingProfile: String = "Confirming user…"
    override val sessionProfileRecognized: String = "User recognised"
    override val sessionProfileMissingTare: String = "Verification weigh-in missing"
    override val sessionProfileMismatch: String = "User mismatch"
    override fun sessionProfileUnknownCode(code: Int): String = "Device response code $code"
    override val sessionAwaitingMeasurement: String =
        "Step on the scale and stand still\nWaiting for weight / body fat / heart rate"

    override val sessionCommitting: String = "Finishing…"
    override val sessionDone: String = "Weigh-in complete"
    override val sessionPaired: String = "Registration successful"
    override val sessionFailedPrefix: String = "Failed: "
    override val sessionDialogTitle: String = "Weigh-in / registration"

    // ---- Session errors ----
    override val errorTokenMismatch: String = "Authentication failed (verification failed)"
    override val errorUserNotRecognised: String =
        "The scale cannot identify the user — switch user or re-register"

    override val errorMissingTare: String =
        "Verification weigh-in missing — please re-register"

    override fun errorTimeout(step: String): String =
        "Timed out waiting for $step — move closer to the scale and try again"

    override val errorUnsupportedFeature: String = "This scale does not support this feature."
    override val errorWriteFailed: String = "Bluetooth write failed. Please try again."
    override val errorRegistrationSaveFailed: String =
        "The scale accepted registration, but saving it locally failed. Please register again."
    override val errorDisconnected: String =
        "Connection lost — move closer to the scale and try again"

    override val errorCrc: String = "Communication checksum failed — please retry"
    override val errorMacInvalid: String =
        "MAC may be incorrect — check the label on the scale"

    override fun errorUnexpectedReply(step: String, code: Int?): String =
        "Unexpected device response ($step${code?.let { ", code $it" } ?: ""})"

    override fun scanFailed(detail: String?): String =
        detail ?: "Scan failed. Check Bluetooth permission and that Bluetooth is on."

    // ---- Measurement details ----
    override val measurementTrueSection: String = "Measured (directly from scale)"
    override val measurementBodyCard: String = "Body data"
    override val metricWeight: String = "Weight"
    override val metricFatPct: String = "Body fat"
    override val metricHeartRate: String = "Heart rate"
    override val measurementEstimatesSection: String =
        "Estimates (empirical formulas, for reference only)"

    override val measurementCompositionCard: String = "Body composition"
    override val estimateBadge: String = "estimate"
    override val metricFatFreeMass: String = "Fat-free mass"
    override val metricFatMass: String = "Fat mass"
    override val metricBodyWater: String = "Body water"
    override val metricMuscleMass: String = "Muscle mass"
    override val metricBoneMass: String = "Bone mass"
    override val measurementOtherCard: String = "Other"
    override val metricBmi: String = "BMI"
    override val metricBmr: String = "Basal metabolic rate"
    override fun deviceTime(deviceTs: String): String = "Device time: $deviceTs"

    // ---- Device scan / pairing ----
    override val scanTitle: String = "Add a scale"
    override val scanSavedDevice: String = "Saved device"
    override val scanUseSavedDevice: String = "Use saved device"
    override val scanPermissionRequired: String =
        "Bluetooth permission is required to scan and connect — tap “Grant” and allow it in the system dialog."

    override val scanGrantPermission: String = "Grant Bluetooth permission"
    override val scanMacSection: String = "Device MAC address"
    override val scanMacLabelIos: String = "MAC (auto-detected, editable)"
    override val scanMacLabelAndroid: String =
        "MAC (leave blank to use scanned address; can override)"

    override val scanChooseSection: String = "Scan / select device"
    override val scanScanning: String = "Searching for scales…"
    override val scanStart: String = "Find nearby scales"
    override val scanStop: String = "Stop search"
    override fun scanBroadcastCount(count: Int): String = "$count advertisements received"
    override val scanBroadcastWakeHint: String =
        " — if it stays 0: step on the scale to wake it (it does not advertise while idle), and make sure Bluetooth is on"

    override val scanOnlyLikelyScales: String = "Show likely scales only"
    override val scanNoLikelyScales: String = "No likely scales found. Turn off the filter to see all devices."
    override val scanUnknownDevice: String = "(unknown device)"
    override val scanLikelyScale: String = "Likely scale"
    override val scanIosHint: String =
        "Scan and select your scale to look for its MAC address in the advertisement."

    override val scanIosMacHint: String =
        "If the MAC isn't filled in automatically, enter it from the scale label."
    override val scanSaveErrorIosSelection: String =
        "Select a scanned device and check the MAC address"

    override val scanSaveErrorInvalidMac: String = "Invalid MAC format (expected XX:XX:XX:XX:XX:XX)"
    override val scanSaveUpdate: String = "Save and update device"
    override val scanSaveAndContinue: String = "Save device and continue"

    // ---- Users ----
    override val usersTitle: String = "Members"
    override val usersAdd: String = "Add member"
    override val usersNoDevice: String =
        "No scale paired — scan and pair on the Device page first (registration requires a connection)."

    override val usersEmpty: String =
        "No users yet. Tap “Add user” in the top-right corner to create a profile."

    override val usersRegistered: String = "Registered"
    override val usersUnregistered: String = "Not registered"
    override fun usersCardSummary(
        age: Int,
        heightCm: Int,
        goalKg: Double?,
        lastKg: Double?,
    ): String =
        "$age y · $heightCm cm" +
                (goalKg?.let { " · Goal $it kg" } ?: "") +
                (lastKg?.let { " · Last $it kg" } ?: "")

    override val usersReRegister: String = "Re-register on scale"
    override val usersRegister: String = "Register on scale"
    override fun usersDeleteTitle(name: String): String = "Delete user “$name”?"
    override val usersDeleteMessage: String =
        "This deletes the local profile and all history for this user. This cannot be undone.\n" +
                "The HUID registered on the scale is not affected."

    // ---- User edit ----
    override val editNewTitle: String = "New member"
    override val editTitle: String = "Edit member"
    override val editName: String = "Name"
    override val editMale: String = "Male"
    override val editFemale: String = "Female"
    override val editAge: String = "Age"
    override val editHeight: String = "Height (cm)"
    override val editGoal: String = "Goal weight (kg, optional)"
    override val editErrorNameRequired: String = "Enter a name"
    override val editErrorAgeRange: String = "Age must be between 10 and 120"
    override val editErrorHeightRange: String = "Height must be between 80 and 230 cm"
    override val editErrorGoalFormat: String = "Invalid goal weight"
    override fun editHuidLine(maskedHuid: String): String = "HUID: $maskedHuid (registered)"
    override val editReRegisterNewHuid: String = "Re-register on scale (new HUID)"
    override val editRegisterMode1: String = "Register on scale (Mode 1)"

    // ---- Weigh-in ----
    override val weighTitle: String = "Weigh"
    override fun weighCurrentDevice(name: String): String = "Paired device: $name"
    override val weighNoDevice: String = "No scale paired — scan and pair on the Device page first."
    override val weighGoPair: String = "Pair a device"
    override val weighSelectUser: String = "Select user"
    override val weighUnregistered: String = "Not registered (register on the scale first)"
    override val weighStart: String = "Start weighing"
    override val weighRecoveryGoRegister: String = "Register (finish verification)"
    override val weighRecoveryReRegister: String = "Re-register"
    override val weighRecoveryChangeUser: String = "Change user"
    override val weighRecoveryEditMac: String = "Edit MAC"

    // ---- Result ----
    override val resultTitle: String = "Measurement result"
    override val resultSave: String = "Save to history"

    // ---- History ----
    override val historyTitle: String = "History & trends"
    override val historyAll: String = "All"
    override val historyWeightTrend: String = "Weight trend"
    override val historyEmpty: String = "No measurements yet"
    override val historyList: String = "Measurements"
    override val historyTapHint: String = "Tap a card to see details"

    // ---- Settings ----
    override val settingsTitle: String = "Settings"
    override val settingsDeviceInfo: String = "Device info"
    override val settingsNoDevice: String = "No device paired."
    override val settingsName: String = "Name"
    override val settingsMac: String = "MAC address"
    override val settingsBleId: String = "BLE identifier"
    override val settingsWeightUnit: String = "Scale display unit"
    override val settingsConnectingScale: String = "Connecting to scale…"
    override val settingsRegisteredUsers: String = "Registered members"
    override val settingsNoRegisteredUsers: String = "None — register on Profile · Members."
    override val settingsForgetDevice: String = "Delete scale"
    override val settingsFactoryResetting: String = "Restoring factory settings…"
    override val settingsFactoryReset: String = "Restore scale factory settings"
    override val settingsLanguage: String = "Language"
    override val settingsDebugMode: String = "Debug mode"
    override val settingsLogFramesOnly: String = "Log communication steps and frame lengths only"
    override val settingsLogEmpty: String = "(none — start a weigh-in/registration to see frames)"
    override val settingsForgetDeviceTitle: String = "Delete the scale?"
    override val settingsForgetDeviceMessage: String =
        "This clears the pairing saved on this device. Member profiles and weigh-in history are kept; scan and pair again to use the scale."

    override val settingsForgetConfirm: String = "Delete"
    override val settingsFactoryResetTitle: String = "Reset the scale?"
    override val settingsFactoryResetMessage: String =
        "This clears all users and bonds on the scale and removes the local pairing. Member profiles and weigh-in history are kept."

    override val settingsFactoryResetConfirm: String = "Reset"

    // ---- Scale display units ----
    override val unitKg: String = "Kilograms"
    override val unitJin: String = "Jin"
    override val unitLb: String = "Pounds"

    // ---- Language options ----
    override val languageFollowSystem: String = "Follow system"
    override val languageChinese: String = "中文（简体）"
    override val languageEnglish: String = "English"
    override fun languageFollowSystemValue(effectiveName: String): String =
        "Follow system ($effectiveName)"

    // ================= New copy for the redesigned screens (01–07) =================

    override val profileAddMember: String = "Add member"
    override val profileNoDeviceBanner: String = "No scale paired yet. Pair one to start weighing."
    override val profileGoPair: String = "Pair"
    override val statusHigh: String = "Above range"
    override val statusNormal: String = "Normal"

    override val historyLatest: String = "Latest measurement"
    override val historyComparedLast: String = "vs. last"
    override val currentHeartRate: String = "Heart rate"
    override val historyMetricWeight: String = "Weight"
    override val historyMetricFat: String = "Body fat"
    override val historyFatTrend: String = "Body fat trend"
    override val historyRange30: String = "Last 30 days"
    override val historyRange90: String = "Last 90 days"
    override val historyRangeAll: String = "All"
    override val historyRecords: String = "Weigh-in records"
    override fun historyAllCount(count: Int): String = "All $count"
    override val historyEmptyAction: String = "Weigh now"
    override val historyEmptyBody: String =
        "Complete a weigh-in to see the latest data, trends and records here."
    override val historyNoMembers: String = "No members yet"
    override val historyAddMemberAction: String = "Add member"
    override fun historyHealthyRange(minPct: Int, maxPct: Int): String =
        "Reference $minPct–$maxPct%"

    override fun historyFatStatusLine(status: String, minPct: Int, maxPct: Int): String =
        "$status · healthy $minPct–$maxPct%"

    override fun membersCount(count: Int): String = "$count member${if (count == 1) "" else "s"}"
    override fun membersRegisteredCount(count: Int): String =
        "$count registered on scale"

    override val membersRegisterHint: String =
        "Only members registered on the scale can start a weigh-in"
    override val membersRegisteredOnScale: String = "Registered on scale"
    override val membersLastWeigh: String = "Last weigh-in"
    override val membersNoMeasurements: String = "No weigh-ins yet"
    override val membersRegisterFirst: String = "Register to start weighing"
    override val membersRegisterFooter: String =
        "Once registered, the scale recognises the member and attributes measurements automatically."
    override val membersNew: String = "New member"
    override fun membersProfileLine(male: Boolean, age: Int, heightCm: Int): String =
        "${if (male) editMale else editFemale} · $age y · $heightCm cm"

    override fun membersLastWeighLine(weight: String, monthDay: String): String =
        "$weight · $monthDay"

    override fun membersDeleteTitle(name: String): String = "Delete member “$name”?"
    override val membersDeleteMessage: String =
        "This also deletes this member's weigh-in history. This cannot be undone."
    override val membersEmpty: String = "Each member has a separate profile and history"

    override val weighDevicePaired: String = "Paired"
    override val weighDeviceUnpaired: String = "Not paired"
    override val weighDeviceConnecting: String = "Connecting…"
    override val weighMembers: String = "Weigh-in member"
    override val weighRegisteredShort: String = "Registered"
    override val weighAdd: String = "Add"
    override val weighNewMember: String = "New member"
    override val weighGuideTitle: String = "Step on the scale barefoot"
    override val weighGuideSubtitle: String = "Place both feet on the electrodes and stand still for about 10 seconds"
    override fun weighLastWeigh(monthDay: String, weight: String): String =
        "Last weigh-in $monthDay · $weight"

    override val weighCancelOperation: String = "Cancel weighing"
    override val weighStateConnecting: String = "Connecting to the scale…"
    override val weighStateAwaitingTare: String = "Step on for verification"
    override val weighStateSyncing: String = "Syncing profile…"
    override val weighStateMeasuring: String = "Measuring…"
    override val weighStateSaving: String = "Getting your results…"
    override val weighStateFailed: String = "Weigh-in not completed"
    override val weighStatePaired: String = "Registration successful"
    override val weighNoMembers: String = "No members yet. Add one first."
    override val weighAddMemberAction: String = "Add member"

    override val resultCompleted: String = "Measurement complete"
    override fun resultSavedTo(name: String): String = "Will be saved to $name's profile"
    override val resultBodyComposition: String = "Body composition"
    override val resultReferenceOnly: String = "For reference only"
    override val resultSaving: String = "Saving…"
    override val resultSaveDone: String = "Save and finish"
    override val resultDiscard: String = "Discard this result"
    override val resultDiscardTitle: String = "Discard this result?"
    override val resultDiscardMessage: String =
        "This measurement has not been saved. Discarding it cannot be undone."
    override val resultSaveFailed: String = "Save failed. Your result is still available here."

    override val detailTitle: String = "Measurement details"
    override val detailThisWeight: String = "This weigh-in"
    override fun detailComparedLast(delta: String): String = "vs. last $delta"
    override fun detailGoalLine(goalKg: String, diffKg: String): String =
        "Goal $goalKg · Difference $diffKg"

    override fun detailGoalExceededLine(goalKg: String, extraKg: String): String =
        "Goal $goalKg · $extraKg over"

    override fun detailGoalReached(goalKg: String): String = "Goal $goalKg · reached"
    override val detailRawData: String = "Raw data"
    override val detailRawDataHint: String = "Device time · foot/hand impedance · heart rate"
    override val detailDeviceTime: String = "Device time"
    override val detailFeetImp: String = "Foot impedance"
    override val detailHandsImp: String = "Hand impedance"
    override val detailFootnote: String =
        "Estimates are calculated from empirical formulas and are for reference only."
    override val detailDelete: String = "Delete record"
    override val detailDeleteTitle: String = "Delete this record?"
    override val detailDeleteMessage: String = "This cannot be undone."
    override val detailMore: String = "More"

    override val settingsMyScale: String = "My scale"
    override val settingsPreferences: String = "Preferences"
    override val settingsColors: String = "Color settings"
    override val themeAppearance: String = "Appearance"
    override val themeLight: String = "Light"
    override val themeDark: String = "Dark"
    override val themeDynamic: String = "Dynamic color"
    override val themeUseSystem: String = "Use system colors"
    override val themeUnavailable: String = "System colors are unavailable on this platform"
    override val themePalette: String = "Theme color"
    override val themeBlack: String = "Pure black background"
    override val themeBlackHint: String = "Use a black background in dark mode for OLED screens"
    override fun themeColorName(preset: ThemePreset): String = when (preset) {
        ThemePreset.Default -> "Default"
        ThemePreset.Indigo -> "Indigo"
        ThemePreset.Blue -> "Blue"
        ThemePreset.Cyan -> "Cyan"
        ThemePreset.Teal -> "Teal"
        ThemePreset.Green -> "Green"
        ThemePreset.Amber -> "Amber"
        ThemePreset.Orange -> "Orange"
        ThemePreset.Red -> "Red"
        ThemePreset.Rose -> "Rose"
        ThemePreset.Orchid -> "Orchid"
    }
    override val settingsMaintenance: String = "Device maintenance"
    override val settingsAdvanced: String = "Advanced"
    override val settingsDeleteScale: String = "Delete scale"
    override val settingsDeleteScaleSubtitle: String =
        "Clear local pairing; keep profiles and history"
    override val settingsResetScale: String = "Reset scale"
    override val settingsResetScaleSubtitle: String =
        "Clear all users and bonds on the scale"
    override val settingsPaired: String = "Paired"
    override val settingsConnected: String = "Connected"
    override val settingsUnpaired: String = "Not paired"
    override val settingsGoPair: String = "Pair"
    override val settingsNoDeviceShort: String = "No scale paired"
    override val settingsDebugInfo: String = "Debug info"
    override val settingsModel: String = "Model"
    override val settingsSerial: String = "Serial"
    override val settingsConfigState: String = "Config state"
    override val settingsRegisteredHuid: String = "Registered HUID"
    override val settingsViewFrameLog: String = "View frame log"
    override val settingsFrameLogTitle: String = "Frame log"

    override val scanPrepare: String = "Prepare"
    override val scanFind: String = "Search"
    override val scanConfirm: String = "Confirm"
    override val scanWelcome: String = "Find your scale"
    override val scanWake: String =
        "Turn on Bluetooth and step lightly on the scale to wake it. Keep your phone nearby."
    override val scanAllowed: String = "Bluetooth permission granted"
    override val scanChoose: String = "Choose your scale"
    override val scanCheckLabel: String = "Check the MAC address on the scale label."
    override val scanNoResults: String = "No scales found"
    override val scanCheckBluetooth: String = "Check Bluetooth and nearby device permissions."
    override val scanFailedTitle: String = "Unable to search"
    override val scanShowAll: String = "Show all devices"
    override val scanManual: String = "Add manually"
    override val scanUnknownMac: String = "Address unavailable. Check the scale label."
    override val scanConfirmDevice: String = "Confirm device"
    override val scanSelected: String = "Confirm selection"
    override val scanFinish: String = "Save device"
    override val scanDone: String = "Device saved"
    override val scanDoneHint: String =
        "Next, add your first member and register them on the scale."
    override val scanContinue: String = "Add a member"
    override val scanSavedHint: String =
        "Existing registrations work with the same scale. Register members again if you switch scales."
    override val scanOther: String = "Find another device"
    override val scanRescan: String = "Search again"
    override val scanDebug: String = "Scan diagnostics"
    override val weighReady: String = "Ready to weigh"
    override val weighReadyHint: String =
        "Confirm the member and start. Wait for the prompt to step on."
    override val weighManage: String = "Manage members"
    override val weighConnectHint: String = "Stay near the scale with Bluetooth on"
    override val weighKeepConnected: String = "Keep Bluetooth connected"
    override val weighFirst: String = "Add your first member"
    override val weighFirstHint: String = "Create a profile to keep each member’s records separate"
    override val weighRegisterFirst: String = "Register on the scale first"
    override val weighRegisterHint: String = "You can weigh in once registered"
    override val weighMismatch: String = "Member not recognized"
    override val weighDisconnected: String = "Scale disconnected"
    override val weighReconnect: String = "Reconnect and weigh"
    override val weighCheck: String = "Check device"
    override val weighVerify: String = "Select a member"
    override val weighLocked: String = "Weighing"
    override val editSex: String = "Sex"
    override val editHeightShort: String = "Height"
    override val editGoalShort: String = "Goal weight (optional)"
    override val editYears: String = "yr"
    override val editSaveProfile: String = "Save profile"
    override val editSaveChange: String = "Save changes"
    override val editSaveRegister: String = "Save and register"
    override val editSaveReRegister: String = "Save and re-register"
    override val editSaveHint: String =
        "After saving, register on the scale. The member must step on for verification."
    override val editSyncHint: String = "Changes will be saved before re-registration."
    override val registerContinue: String = "Register now"
    override val registerLater: String = "Maybe later"
    override val registerTitle: String = "Member profile"
    override val registerEnd: String = "End measurement"
    override val registerRemaining: String = "Registered. You can continue measuring body fat."
    override val registerCancel: String = "Cancel registration"
    override val registerFailed: String = "Registration incomplete"
    override val saveProblem: String = "Failed to save. Please retry."
    override val statusLow: String = "Below range"
    override val noReading: String = "No reading"
    override val missingHint: String = "Try again later"
    override val percentagePoints: String = "pp"
    override val keepResult: String = "Keep result"
    override fun weighFor(name: String): String = "Weigh $name"
    override fun registerFor(name: String): String = "Register $name"
    override fun reRegisterFor(name: String): String = "Re-register $name"
    override fun saveFor(name: String): String = "Save to $name’s profile"
    override fun retryFor(name: String): String = "Retry saving to $name’s profile"
    override fun profileSaved(name: String): String = "Profile saved for $name"
    override fun registerOn(name: String): String = "Register on $name to weigh in"
    override fun registerVerify(name: String): String = "Ask $name to step on for verification"
    override fun registeredOn(name: String): String = "Registered on $name"
    override fun heartDifference(value: Int): String = "Difference from last time: $value bpm"
}
