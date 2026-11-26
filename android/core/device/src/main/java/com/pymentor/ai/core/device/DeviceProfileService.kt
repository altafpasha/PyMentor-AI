package com.pymentor.ai.core.device

import android.content.Context
import com.pymentor.ai.core.model.DeviceProfile
import com.pymentor.ai.core.model.MemoryState
import com.pymentor.ai.core.model.ThermalState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

interface DeviceProfileService {
    val cachedProfile: StateFlow<DeviceProfile?>
    val currentMemoryState: StateFlow<MemoryState?>
    val currentThermalState: StateFlow<ThermalState>
    
    suspend fun scanDevice(): DeviceProfile
    fun refreshDynamicState()
}

class DefaultDeviceProfileService(
    context: Context
) : DeviceProfileService {

    private val scanner = HardwareScanner(context.applicationContext)

    private val _cachedProfile = MutableStateFlow<DeviceProfile?>(null)
    override val cachedProfile: StateFlow<DeviceProfile?> = _cachedProfile.asStateFlow()

    private val _currentMemoryState = MutableStateFlow<MemoryState?>(null)
    override val currentMemoryState: StateFlow<MemoryState?> = _currentMemoryState.asStateFlow()

    private val _currentThermalState = MutableStateFlow(ThermalState.NOMINAL)
    override val currentThermalState: StateFlow<ThermalState> = _currentThermalState.asStateFlow()

    override suspend fun scanDevice(): DeviceProfile {
        val profile = scanner.scanFullProfile()
        _cachedProfile.value = profile
        _currentMemoryState.value = scanner.getMemoryState()
        _currentThermalState.value = scanner.getThermalState()
        return profile
    }

    override fun refreshDynamicState() {
        _currentMemoryState.value = scanner.getMemoryState()
        _currentThermalState.value = scanner.getThermalState()
        val existing = _cachedProfile.value
        if (existing != null) {
            val mem = scanner.getMemoryState()
            _cachedProfile.value = existing.copy(
                availableRamBytes = mem.availableRamBytes,
                thermalState = scanner.getThermalState()
            )
        }
    }
}
