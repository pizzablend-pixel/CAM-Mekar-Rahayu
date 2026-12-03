package com.example.service

import android.annotation.SuppressLint
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Looper
import com.example.data.model.CompassFormatter
import com.example.data.model.GpsLockState
import com.example.data.model.TelemetryState
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

data class SimulationPreset(
    val name: String,
    val latitude: Double,
    val longitude: Double,
    val fallbackAddress: String
)

class SensorTelemetryManager(
    private val context: Context,
    private val scope: CoroutineScope
) : SensorEventListener {

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val fusedLocationClient: FusedLocationProviderClient =
        LocationServices.getFusedLocationProviderClient(context)
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    private val geocoder = NominatimGeocoder()
    val tileLoader = OsmTileLoader()

    private val _telemetry = MutableStateFlow(
        TelemetryState(
            formattedDateTime = IndonesianDateFormatter.formatTimestamp(),
            miniMapBitmap = tileLoader.renderVectorFallbackMap(null, null, 16)
        )
    )
    val telemetry: StateFlow<TelemetryState> = _telemetry.asStateFlow()

    private var smoothedSin = 0.0
    private var smoothedCos = 1.0
    private var accelReading = FloatArray(3)
    private var magnetReading = FloatArray(3)
    private var hasAccel = false
    private var hasMagnet = false

    private var simulationEnabled = false
    private var simulatedAzimuth = 135f
    private var simulatedLat = -6.175392
    private var simulatedLon = 106.827153
    private var simulatedFallbackAddress = "Jl. Medan Merdeka Utara, Gambir, Jakarta Pusat, DKI Jakarta"
    private var currentZoom = 16
    private var hasLocationPermission = false

    private var lastGeocodedLat: Double? = null
    private var lastGeocodedLon: Double? = null
    private var lastMapLat: Double? = null
    private var lastMapLon: Double? = null
    private var lastMapZoom: Int = -1
    private var lastMapAttemptMs: Long = 0L

    private var clockJob: Job? = null
    private var geocodeJob: Job? = null
    private var mapJob: Job? = null
    private var isLocationActive = false

    private val locationCallback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            if (simulationEnabled) return
            val loc = result.lastLocation ?: return
            handleRealLocation(loc)
        }
    }

    private val legacyLocationListener = object : LocationListener {
        override fun onLocationChanged(location: Location) {
            if (simulationEnabled) return
            handleRealLocation(location)
        }

        @Deprecated("Deprecated in Android API")
        override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            _telemetry.update { it.copy(isOffline = false) }
            refreshGeocodeAndMap(force = true)
        }

        override fun onLost(network: Network) {
            _telemetry.update { it.copy(isOffline = !checkIsOnline()) }
        }
    }

    fun start() {
        _telemetry.update { it.copy(isOffline = !checkIsOnline()) }
        runCatching { connectivityManager.registerDefaultNetworkCallback(networkCallback) }

        startCompassSensors()
        startClockLoop()
        if (simulationEnabled) {
            applySimulationTelemetry()
        } else if (hasLocationPermission) {
            startRealLocationUpdates()
        }
    }

    fun stop() {
        sensorManager.unregisterListener(this)
        stopRealLocationUpdates()
        runCatching { connectivityManager.unregisterNetworkCallback(networkCallback) }
        clockJob?.cancel()
        clockJob = null
    }

    fun onLocationPermissionChanged(granted: Boolean) {
        hasLocationPermission = granted
        if (simulationEnabled) return
        if (granted) {
            _telemetry.update { it.copy(gpsLockState = GpsLockState.SEARCHING) }
            startRealLocationUpdates()
        } else {
            stopRealLocationUpdates()
            _telemetry.update {
                it.copy(
                    gpsLockState = GpsLockState.PERMISSION_DENIED,
                    autoAddress = "Izin GPS ditolak — aktifkan lokasi atau edit alamat manual"
                )
            }
        }
    }

    fun setMiniMapZoom(zoom: Int) {
        val clamped = zoom.coerceIn(13, 18)
        if (currentZoom != clamped) {
            currentZoom = clamped
            refreshMapIfNeeded(force = true)
        }
    }

    fun setSimulationMode(enabled: Boolean) {
        simulationEnabled = enabled
        if (enabled) {
            stopRealLocationUpdates()
            applySimulationTelemetry()
        } else {
            _telemetry.update {
                it.copy(
                    isSimulated = false,
                    gpsLockState = if (hasLocationPermission) GpsLockState.SEARCHING else GpsLockState.PERMISSION_DENIED
                )
            }
            if (hasLocationPermission) {
                startRealLocationUpdates()
            }
        }
    }

    fun updateSimulatedAzimuth(degrees: Float) {
        simulatedAzimuth = ((degrees % 360f) + 360f) % 360f
        if (simulationEnabled) {
            val cardinal = CompassFormatter.fromAzimuth(simulatedAzimuth)
            _telemetry.update {
                it.copy(
                    azimuthDegrees = simulatedAzimuth,
                    cardinalShort = cardinal.shortCode,
                    cardinalIndonesian = cardinal.indonesian
                )
            }
        }
    }

    fun applySimulationPreset(preset: SimulationPreset) {
        simulatedLat = preset.latitude
        simulatedLon = preset.longitude
        simulatedFallbackAddress = preset.fallbackAddress
        if (simulationEnabled) {
            applySimulationTelemetry()
        }
    }

    fun setManualAddressOverride(address: String?) {
        _telemetry.update {
            it.copy(manualAddressOverride = address?.trim()?.takeIf { str -> str.isNotEmpty() })
        }
    }

    fun forceRefreshLocationAndAddress() {
        refreshGeocodeAndMap(force = true)
    }

    private fun applySimulationTelemetry() {
        val cardinal = CompassFormatter.fromAzimuth(simulatedAzimuth)
        _telemetry.update {
            it.copy(
                azimuthDegrees = simulatedAzimuth,
                cardinalShort = cardinal.shortCode,
                cardinalIndonesian = cardinal.indonesian,
                latitude = simulatedLat,
                longitude = simulatedLon,
                accuracyMeters = 4.2f,
                gpsLockState = GpsLockState.SIMULATED,
                isSimulated = true,
                autoAddress = simulatedFallbackAddress
            )
        }
        refreshGeocodeAndMap(force = true)
    }

    private fun startClockLoop() {
        clockJob?.cancel()
        clockJob = scope.launch {
            while (isActive) {
                _telemetry.update {
                    it.copy(formattedDateTime = IndonesianDateFormatter.formatTimestamp())
                }
                delay(1000L)
            }
        }
    }

    private fun startCompassSensors() {
        val rotationVector = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        if (rotationVector != null) {
            sensorManager.registerListener(this, rotationVector, SensorManager.SENSOR_DELAY_UI)
            _telemetry.update { it.copy(hasCompassSensor = true) }
        } else {
            val accel = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
            val magnet = sensorManager.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
            if (accel != null && magnet != null) {
                sensorManager.registerListener(this, accel, SensorManager.SENSOR_DELAY_UI)
                sensorManager.registerListener(this, magnet, SensorManager.SENSOR_DELAY_UI)
                _telemetry.update { it.copy(hasCompassSensor = true) }
            } else {
                _telemetry.update { it.copy(hasCompassSensor = false) }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startRealLocationUpdates() {
        if (!hasLocationPermission || isLocationActive) return
        isLocationActive = true

        runCatching {
            fusedLocationClient.lastLocation.addOnSuccessListener { loc ->
                if (loc != null && !simulationEnabled) {
                    handleRealLocation(loc)
                }
            }

            val req = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3000L)
                .setMinUpdateIntervalMillis(1500L)
                .build()
            fusedLocationClient.requestLocationUpdates(req, locationCallback, Looper.getMainLooper())
        }

        // Also register LocationManager GPS/Network fallback
        runCatching {
            if (locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.GPS_PROVIDER,
                    3000L,
                    2f,
                    legacyLocationListener,
                    Looper.getMainLooper()
                )
            }
            if (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                locationManager.requestLocationUpdates(
                    LocationManager.NETWORK_PROVIDER,
                    5000L,
                    5f,
                    legacyLocationListener,
                    Looper.getMainLooper()
                )
            }
        }
    }

    private fun stopRealLocationUpdates() {
        if (!isLocationActive) return
        isLocationActive = false
        runCatching { fusedLocationClient.removeLocationUpdates(locationCallback) }
        runCatching { locationManager.removeUpdates(legacyLocationListener) }
    }

    private fun handleRealLocation(location: Location) {
        _telemetry.update {
            it.copy(
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                gpsLockState = GpsLockState.LOCKED,
                isSimulated = false
            )
        }
        refreshGeocodeAndMap(force = false)
    }

    private fun refreshGeocodeAndMap(force: Boolean) {
        val state = _telemetry.value
        val lat = state.latitude ?: return
        val lon = state.longitude ?: return

        val shouldGeocode = force ||
            lastGeocodedLat == null ||
            lastGeocodedLon == null ||
            distanceMeters(lastGeocodedLat!!, lastGeocodedLon!!, lat, lon) > 25f

        if (shouldGeocode) {
            lastGeocodedLat = lat
            lastGeocodedLon = lon
            geocodeJob?.cancel()
            geocodeJob = scope.launch {
                val online = checkIsOnline()
                _telemetry.update { it.copy(isOffline = !online, isGeocoding = online) }
                if (!online) {
                    val offlineText = if (simulationEnabled) {
                        simulatedFallbackAddress
                    } else {
                        "Mode Offline • GPS: ${String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon)}"
                    }
                    _telemetry.update { it.copy(autoAddress = offlineText, isGeocoding = false) }
                } else {
                    val resolved = geocoder.reverseGeocode(lat, lon)
                    _telemetry.update {
                        it.copy(
                            autoAddress = resolved
                                ?: if (simulationEnabled) simulatedFallbackAddress
                                else "GPS: ${String.format(java.util.Locale.US, "%.5f, %.5f", lat, lon)}",
                            isGeocoding = false
                        )
                    }
                }
            }
        }

        refreshMapIfNeeded(force)
    }

    private fun refreshMapIfNeeded(force: Boolean) {
        val state = _telemetry.value
        val lat = state.latitude ?: return
        val lon = state.longitude ?: return

        val now = System.currentTimeMillis()
        val retryAfterFailure = !state.miniMapIsTileBacked && (now - lastMapAttemptMs > 8_000L)
        val shouldLoadMap = force ||
            retryAfterFailure ||
            lastMapLat == null ||
            lastMapLon == null ||
            lastMapZoom != currentZoom ||
            distanceMeters(lastMapLat!!, lastMapLon!!, lat, lon) > 15f

        if (!shouldLoadMap) return

        val targetZoom = currentZoom
        lastMapAttemptMs = now

        mapJob?.cancel()
        mapJob = scope.launch(Dispatchers.IO) {
            val result = tileLoader.loadCenteredMiniMap(lat, lon, targetZoom, 256)
            if (result.isTileBacked) {
                lastMapLat = lat
                lastMapLon = lon
                lastMapZoom = targetZoom
            }
            _telemetry.update {
                it.copy(
                    miniMapBitmap = result.bitmap,
                    miniMapIsTileBacked = result.isTileBacked
                )
            }
        }
    }

    override fun onSensorChanged(event: SensorEvent) {
        if (simulationEnabled) return

        var azimuthDeg: Float? = null
        when (event.sensor.type) {
            Sensor.TYPE_ROTATION_VECTOR -> {
                val rotationMatrix = FloatArray(9)
                val orientation = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values)
                SensorManager.getOrientation(rotationMatrix, orientation)
                azimuthDeg = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
            }

            Sensor.TYPE_ACCELEROMETER -> {
                System.arraycopy(event.values, 0, accelReading, 0, 3)
                hasAccel = true
            }

            Sensor.TYPE_MAGNETIC_FIELD -> {
                System.arraycopy(event.values, 0, magnetReading, 0, 3)
                hasMagnet = true
            }
        }

        if (azimuthDeg == null && hasAccel && hasMagnet) {
            val rotationMatrix = FloatArray(9)
            val orientation = FloatArray(3)
            if (SensorManager.getRotationMatrix(rotationMatrix, null, accelReading, magnetReading)) {
                SensorManager.getOrientation(rotationMatrix, orientation)
                azimuthDeg = ((Math.toDegrees(orientation[0].toDouble()).toFloat()) + 360f) % 360f
            }
        }

        if (azimuthDeg != null) {
            val rad = Math.toRadians(azimuthDeg.toDouble())
            val alpha = 0.18
            smoothedSin = smoothedSin * (1.0 - alpha) + sin(rad) * alpha
            smoothedCos = smoothedCos * (1.0 - alpha) + cos(rad) * alpha
            val smoothDeg = ((Math.toDegrees(atan2(smoothedSin, smoothedCos)).toFloat()) + 360f) % 360f
            val cardinal = CompassFormatter.fromAzimuth(smoothDeg)
            _telemetry.update {
                it.copy(
                    azimuthDegrees = smoothDeg,
                    cardinalShort = cardinal.shortCode,
                    cardinalIndonesian = cardinal.indonesian
                )
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    private fun checkIsOnline(): Boolean {
        val activeNetwork = connectivityManager.activeNetwork ?: return false
        val caps = connectivityManager.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun distanceMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Float {
        val result = FloatArray(1)
        Location.distanceBetween(lat1, lon1, lat2, lon2, result)
        return result[0]
    }

    companion object {
        val defaultSimulationPresets = listOf(
            SimulationPreset(
                name = "Jakarta (Monas)",
                latitude = -6.175392,
                longitude = 106.827153,
                fallbackAddress = "Jl. Medan Merdeka Utara, Gambir, Jakarta Pusat, DKI Jakarta"
            ),
            SimulationPreset(
                name = "Bandung (Gedung Sate)",
                latitude = -6.902481,
                longitude = 107.618810,
                fallbackAddress = "Jl. Diponegoro No. 22, Citarum, Bandung Wetan, Kota Bandung, Jawa Barat"
            ),
            SimulationPreset(
                name = "Surabaya (Tunjungan)",
                latitude = -7.257472,
                longitude = 112.752090,
                fallbackAddress = "Jl. Tunjungan, Genteng, Kota Surabaya, Jawa Timur"
            ),
            SimulationPreset(
                name = "IKN Nusantara",
                latitude = -0.962800,
                longitude = 116.704200,
                fallbackAddress = "Kawasan Inti Pusat Pemerintahan, Sepaku, Penajam Paser Utara, Kalimantan Timur"
            )
        )
    }
}
