package com.music.bitchord.pioneer.context

import android.Manifest
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import com.music.bitchord.data.DebugLog
import com.music.bitchord.data.settings.AppSettings
import com.music.bitchord.playback.EqualizerPreset
import com.music.bitchord.pioneer.PioneerFlags
import com.music.bitchord.pioneer.dsp.AutoEqProfiles
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Monitors connected audio output endpoints (Bluetooth, USB DAC, wired) and matches
 * them against [ContextProfileStore.profiles].
 *
 * When a connected endpoint matches an enabled [ContextProfile], its audio preferences
 * (crossfade, EQ preset) are applied and [ContextPrewarmWorker] is enqueued to warm
 * the top tracks and artwork.
 */
object AudioContextMonitor {

    private const val TAG = "AudioContextMonitor"

    private val initialized = AtomicBoolean(false)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var appContext: Context? = null

    @Volatile
    private var audioManager: AudioManager? = null

    @Volatile
    private var bluetoothHintEndpoint: AudioEndpoint? = null

    @Volatile
    private var lastTriggeredMatchKey: String? = null

    private val _connectedEndpoints = MutableStateFlow<List<AudioEndpoint>>(emptyList())
    val connectedEndpoints: StateFlow<List<AudioEndpoint>> = _connectedEndpoints.asStateFlow()

    private val _activeEndpoint = MutableStateFlow<AudioEndpoint?>(null)
    val activeEndpoint: StateFlow<AudioEndpoint?> = _activeEndpoint.asStateFlow()

    private val _activeProfile = MutableStateFlow<ContextProfile?>(null)
    val activeProfile: StateFlow<ContextProfile?> = _activeProfile.asStateFlow()

    private val _isPrewarming = MutableStateFlow(false)
    val isPrewarming: StateFlow<Boolean> = _isPrewarming.asStateFlow()

    private val _prewarmedProfileIds = MutableStateFlow<Set<String>>(emptySet())
    val prewarmedProfileIds: StateFlow<Set<String>> = _prewarmedProfileIds.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
            refreshEndpoints(triggerOnMatch = true)
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
            val removedAddresses = removedDevices.mapNotNull { info ->
                runCatching { info.address.takeIf { it.isNotBlank() } }.getOrNull()
            }.toSet()
            val hint = bluetoothHintEndpoint
            if (hint != null && hint.macAddress != null && hint.macAddress in removedAddresses) {
                bluetoothHintEndpoint = null
            }
            refreshEndpoints(triggerOnMatch = false)
        }
    }

    private val bluetoothReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(
                        BluetoothProfile.EXTRA_STATE,
                        BluetoothProfile.STATE_DISCONNECTED,
                    )
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java,
                    )
                    when (state) {
                        BluetoothProfile.STATE_CONNECTED -> {
                            bluetoothHintEndpoint = device?.let { toBluetoothEndpoint(context, it) }
                            refreshEndpoints(triggerOnMatch = true)
                        }
                        BluetoothProfile.STATE_DISCONNECTED -> {
                            clearBluetoothHintIfMatching(device)
                            refreshEndpoints(triggerOnMatch = false)
                        }
                    }
                }
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java,
                    )
                    bluetoothHintEndpoint = device?.let { toBluetoothEndpoint(context, it) }
                    refreshEndpoints(triggerOnMatch = true)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    val device = IntentCompat.getParcelableExtra(
                        intent,
                        BluetoothDevice.EXTRA_DEVICE,
                        BluetoothDevice::class.java,
                    )
                    clearBluetoothHintIfMatching(device)
                    refreshEndpoints(triggerOnMatch = false)
                }
            }
        }
    }

    /**
     * Starts monitoring audio device callbacks and Bluetooth connection broadcasts.
     * Safe to call from an IO thread; idempotent across repeated calls.
     */
    fun init(context: Context) {
        if (!initialized.compareAndSet(false, true)) return
        val ctx = context.applicationContext ?: context
        appContext = ctx
        val manager = ctx.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        audioManager = manager

        manager?.registerAudioDeviceCallback(
            deviceCallback,
            Handler(Looper.getMainLooper()),
        )

        val filter = IntentFilter().apply {
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ctx.registerReceiver(bluetoothReceiver, filter, Context.RECEIVER_EXPORTED)
            } else {
                ctx.registerReceiver(bluetoothReceiver, filter)
            }
        } catch (t: Throwable) {
            DebugLog.w(TAG, "Failed to register Bluetooth receiver: ${t.message}")
        }

        scope.launch {
            ContextProfileStore.profiles.collect {
                evaluateActiveProfile(triggerOnMatch = false)
            }
        }

        refreshEndpoints(triggerOnMatch = true)
    }

    /**
     * Triggers immediate pre-warming and preference application for [profile].
     */
    fun prewarmNow(profile: ContextProfile) {
        val ctx = appContext ?: return
        applyProfileAudioPreferences(profile)
        ContextPrewarmWorker.enqueue(ctx, profile)
    }

    internal fun setPrewarming(active: Boolean, profileId: String? = null) {
        _isPrewarming.value = active
        if (!active && profileId != null) {
            // Keep prewarmed state updated via markPrewarmed
        }
    }

    internal fun markPrewarmed(profileId: String) {
        if (profileId.isBlank()) return
        _prewarmedProfileIds.value = _prewarmedProfileIds.value + profileId
    }

    internal fun shutdown() {
        if (!initialized.compareAndSet(true, false)) return
        val ctx = appContext
        audioManager?.unregisterAudioDeviceCallback(deviceCallback)
        if (ctx != null) {
            runCatching { ctx.unregisterReceiver(bluetoothReceiver) }
        }
        bluetoothHintEndpoint = null
        lastTriggeredMatchKey = null
        appContext = null
        audioManager = null
    }

    private fun refreshEndpoints(triggerOnMatch: Boolean) {
        val manager = audioManager
        val infos = if (manager != null) {
            runCatching { manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull()
        } else {
            null
        }

        val mapped = infos
            ?.mapNotNull { toAudioEndpoint(it) }
            .orEmpty()

        val combined = buildList {
            addAll(mapped)
            val hint = bluetoothHintEndpoint
            if (hint != null && none { sameEndpoint(it, hint) }) {
                add(hint)
            }
        }
            .distinctBy { endpointKey(it) }
            .sortedBy { it.type.ordinal }

        _connectedEndpoints.value = combined
        _activeEndpoint.value = combined.firstOrNull()
        evaluateActiveProfile(triggerOnMatch = triggerOnMatch)
    }

    private fun evaluateActiveProfile(triggerOnMatch: Boolean) {
        if (!PioneerFlags.enableContextPrewarming) {
            _activeProfile.value = null
            lastTriggeredMatchKey = null
            return
        }

        val endpoint = _activeEndpoint.value
        val matched = ContextProfileMatcher.match(endpoint, ContextProfileStore.profiles.value)
        _activeProfile.value = matched

        if (endpoint == null || matched == null) {
            lastTriggeredMatchKey = null
            return
        }

        val matchKey = "${endpointKey(endpoint)}::${matched.id}"
        if (triggerOnMatch && matchKey != lastTriggeredMatchKey) {
            lastTriggeredMatchKey = matchKey
            applyProfileAudioPreferences(matched)
            appContext?.let { ContextPrewarmWorker.enqueue(it, matched) }
        }
    }

    private fun applyProfileAudioPreferences(profile: ContextProfile) {
        profile.crossfadeSeconds?.let { seconds ->
            AppSettings.setCrossfadeSeconds(seconds.coerceIn(0, 12))
        }
        profile.eqPresetName?.takeIf { it.isNotBlank() }?.let { presetName ->
            val preset = EqualizerPreset.entries.firstOrNull {
                it.name.equals(presetName.trim(), ignoreCase = true)
            }
            if (preset != null && preset != EqualizerPreset.CUSTOM) {
                AppSettings.setEqualizerPreset(preset)
            }
        }
        profile.autoEqProfileId?.takeIf { it.isNotBlank() }?.let { autoEqId ->
            AutoEqProfiles.applyById(autoEqId)
        }
    }

    private fun toAudioEndpoint(info: AudioDeviceInfo): AudioEndpoint? {
        val type = when (info.type) {
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET,
            AudioDeviceInfo.TYPE_BLE_SPEAKER,
            AudioDeviceInfo.TYPE_BLE_BROADCAST,
            AudioDeviceInfo.TYPE_HEARING_AID,
            -> EndpointType.BLUETOOTH

            AudioDeviceInfo.TYPE_USB_DEVICE,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_USB_ACCESSORY,
            -> EndpointType.USB_DAC

            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_LINE_ANALOG,
            AudioDeviceInfo.TYPE_AUX_LINE,
            -> EndpointType.WIRED

            else -> return null
        }

        val productName = runCatching {
            info.productName?.toString()?.trim().orEmpty()
        }.getOrDefault("")
        val resolvedName = productName.ifBlank {
            when (type) {
                EndpointType.BLUETOOTH -> "Bluetooth Audio"
                EndpointType.USB_DAC -> "USB DAC"
                EndpointType.WIRED -> "Wired Audio"
            }
        }

        val macAddress = if (type == EndpointType.BLUETOOTH && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                info.address.takeIf { BluetoothAdapter.checkBluetoothAddress(it) }
            } catch (_: SecurityException) {
                null
            } catch (_: Throwable) {
                null
            }
        } else {
            null
        }

        return AudioEndpoint(
            id = "audio:${info.id}",
            name = resolvedName,
            macAddress = macAddress,
            type = type,
        )
    }

    private fun toBluetoothEndpoint(context: Context, device: BluetoothDevice): AudioEndpoint {
        val canReadBt = hasBluetoothConnectPermission(context)
        val name = if (canReadBt) {
            try {
                device.name?.trim().orEmpty()
            } catch (_: SecurityException) {
                ""
            }
        } else {
            ""
        }.ifBlank { "Bluetooth Audio" }

        val mac = if (canReadBt) {
            try {
                device.address?.takeIf { BluetoothAdapter.checkBluetoothAddress(it) }
            } catch (_: SecurityException) {
                null
            }
        } else {
            null
        }

        return AudioEndpoint(
            id = "bt:${mac ?: name}",
            name = name,
            macAddress = mac,
            type = EndpointType.BLUETOOTH,
        )
    }

    private fun clearBluetoothHintIfMatching(device: BluetoothDevice?) {
        val hint = bluetoothHintEndpoint ?: return
        if (device == null) {
            bluetoothHintEndpoint = null
            return
        }
        val ctx = appContext ?: return
        val canReadBt = hasBluetoothConnectPermission(ctx)
        val address = if (canReadBt) {
            try {
                device.address
            } catch (_: SecurityException) {
                null
            }
        } else {
            null
        }
        if (address == null || address.equals(hint.macAddress, ignoreCase = true)) {
            bluetoothHintEndpoint = null
        }
    }

    private fun hasBluetoothConnectPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.BLUETOOTH_CONNECT,
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun sameEndpoint(a: AudioEndpoint, b: AudioEndpoint): Boolean {
        if (a.type != b.type) return false
        if (!a.macAddress.isNullOrBlank() && !b.macAddress.isNullOrBlank()) {
            return a.macAddress.equals(b.macAddress, ignoreCase = true)
        }
        return a.name.equals(b.name, ignoreCase = true)
    }

    private fun endpointKey(endpoint: AudioEndpoint): String {
        val identity = endpoint.macAddress?.trim()?.uppercase()?.takeIf { it.isNotEmpty() }
            ?: endpoint.name.trim().lowercase()
        return "${endpoint.type.name}:$identity"
    }
}
