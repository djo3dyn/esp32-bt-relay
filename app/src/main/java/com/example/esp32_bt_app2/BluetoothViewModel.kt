package com.example.esp32_bt_app2

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.os.Handler
import android.os.Looper
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class BluetoothViewModel : ViewModel() {

    private val _isConnected = MutableLiveData<Boolean>(false)
    val isConnected: LiveData<Boolean> = _isConnected

    private val _deviceStatusData = MutableLiveData<Map<String, Any>?>(null)
    val deviceStatusData: LiveData<Map<String, Any>?> = _deviceStatusData

    private val _connectedDevice = MutableLiveData<BluetoothDevice?>(null)
    val connectedDevice: LiveData<BluetoothDevice?> = _connectedDevice

    private val _powerData = MutableLiveData<Map<String, String>?>(null)
    val powerData: LiveData<Map<String, String>?> = _powerData

    private var bluetoothSocket: BluetoothSocket? = null
    private var outputStream: OutputStream? = null
    private var inputStream: InputStream? = null

    private val handler = Handler(Looper.getMainLooper())
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private var isListening = false

    private val _isLoading = MutableLiveData<Boolean>(false)
    val isLoading: LiveData<Boolean> = _isLoading

    private val timeoutHandler = Handler(Looper.getMainLooper())
    private val timeoutRunnable = Runnable {
        if (_isLoading.value == true) {
            _isLoading.postValue(false)
            _toastMessage.postValue("Operation timed out: No reply from hardware")
        }
    }

    private val _currentDeviceTime = MutableLiveData<String>("00:00")
    val currentDeviceTime: LiveData<String> = _currentDeviceTime

    private val _timer1Data = MutableLiveData<Map<String, Any>?>(null)
    val timer1Data: LiveData<Map<String, Any>?> = _timer1Data

    private val _timer2Data = MutableLiveData<Map<String, Any>?>(null)
    val timer2Data: LiveData<Map<String, Any>?> = _timer2Data

    private val _timer3Data = MutableLiveData<Map<String, Any>?>(null)
    val timer3Data: LiveData<Map<String, Any>?> = _timer3Data

    private val _toastMessage = MutableLiveData<String?>(null)
    val toastMessage: LiveData<String?> = _toastMessage

    fun clearToastMessage() { _toastMessage.value = null }

    private val _networkConfigData = MutableLiveData<Map<String, Any>?>(null)
    val networkConfigData: LiveData<Map<String, Any>?> = _networkConfigData

    // Local Page Fragment handles this manually now to optimize bandwidth usage
    private val dataRequestRunnable = object : Runnable {
        override fun run() {
            sendSerialPayload("{\"getData\" : \"pm\"}")
            handler.postDelayed(this, 5000)
        }
    }

    fun setConnected(device: BluetoothDevice) {
        _connectedDevice.value = device
        _isConnected.value = true

        Thread {
            try {
                bluetoothSocket = device.createRfcommSocketToServiceRecord(SPP_UUID)
                bluetoothSocket?.connect()
                outputStream = bluetoothSocket?.outputStream
                inputStream = bluetoothSocket?.inputStream

                startListeningForSerialData()

                // Fetch initial network diagnostics 1 second after connection succeeds
                handler.postDelayed({
                    readDeviceStatus()
                }, 1000)
            } catch (e: SecurityException) {
                e.printStackTrace()
                setDisconnected()
            } catch (e: IOException) {
                e.printStackTrace()
                setDisconnected()
            }
        }.start()
    }

    fun setDisconnected() {
        handler.removeCallbacks(dataRequestRunnable)
        timeoutHandler.removeCallbacks(timeoutRunnable)
        isListening = false
        try {
            inputStream?.close()
            outputStream?.close()
            bluetoothSocket?.close()
        } catch (e: IOException) {
            e.printStackTrace()
        }

        bluetoothSocket = null
        inputStream = null
        outputStream = null
        _connectedDevice.postValue(null)
        _isConnected.postValue(false)
        _powerData.postValue(null)
        _isLoading.postValue(false)
    }

    private fun sendSerialPayload(message: String) {
        if (outputStream == null) return
        Thread {
            try {
                outputStream?.write(message.toByteArray())
                outputStream?.flush()
            } catch (e: IOException) {
                e.printStackTrace()
            }
        }.start()
    }

    private fun startListeningForSerialData() {
        isListening = true
        Thread {
            val buffer = ByteArray(1024)
            var bytes: Int

            while (isListening) {
                try {
                    bytes = inputStream?.read(buffer) ?: 0
                    if (bytes > 0) {
                        val incomingMessage = String(buffer, 0, bytes).trim()
                        parseIncomingJson(incomingMessage)
                    }
                } catch (e: IOException) {
                    break
                }
            }
        }.start()
    }

    private fun parseIncomingJson(jsonString: String) {
        try {
            // Check if string contains standard layout parameters
            if (jsonString.contains("\"pm\"")) {
                stopLoading()
                val root = JSONObject(jsonString)
                val pm = root.getJSONObject("pm")
                val errorCode = pm.optInt("errorCode", -1)

                val parsedMap = mapOf(
                    "voltage" to "${pm.optDouble("voltage", 0.0)} V",
                    "current" to "${pm.optDouble("current", 0.0)} A",
                    "power" to "${pm.optDouble("power", 0.0)} W",
                    "powerFactor" to "${pm.optDouble("powerFactor", 0.0)}",
                    "frequency" to "${pm.optDouble("frequency", 0.0)} Hz",
                    "energy" to "${pm.optDouble("energy", 0.0)} kWh",
                    "temperature" to "${pm.optDouble("temperature", 0.0)} °C",
                    "errorCode" to errorCode.toString()
                )
                _powerData.postValue(parsedMap)
            }

            // Check if it's the Read All configuration response
            if (jsonString.contains("\"timer1Start\"")) {
                stopLoading()
                val root = JSONObject(jsonString)

                _timer1Data.postValue(mapOf(
                    "start" to root.optString("timer1Start", "00:00"),
                    "stop" to root.optString("timer1Stop", "00:00"),
                    "enabled" to root.optBoolean("timer1Enabled", false),
                    "relay" to root.optBoolean("relayStatus1", false)
                ))
                _timer2Data.postValue(mapOf(
                    "start" to root.optString("timer2Start", "00:00"),
                    "stop" to root.optString("timer2Stop", "00:00"),
                    "enabled" to root.optBoolean("timer2Enabled", false),
                    "relay" to root.optBoolean("relayStatus2", false)
                ))
                _timer3Data.postValue(mapOf(
                    "start" to root.optString("timer3Start", "00:00"),
                    "stop" to root.optString("timer3Stop", "00:00"),
                    "enabled" to root.optBoolean("timer3Enabled", false),
                    "relay" to root.optBoolean("relayStatus3", false)
                ))
                _toastMessage.postValue("Configurations loaded successfully")
            }

            // Check if it is a general execution response message
            if (jsonString.contains("\"success\"")) {
                stopLoading()
                val root = JSONObject(jsonString)
                val msg = root.optString("message", "Action Executed")
                _toastMessage.postValue(msg)

                // Refresh values after individual adjustments
                sendSerialPayload("{\"getData\" : \"timer\"}")
            }

            if (jsonString.contains("\"config\"")) {
                stopLoading()
                val root = JSONObject(jsonString)
                val config = root.getJSONObject("config")

                _networkConfigData.postValue(mapOf(
                    "ssid" to config.optString("ssid", ""),
                    "pass" to config.optString("pass", ""),
                    "tb_host" to config.optString("tb_host", ""),
                    "port" to config.optInt("port", 1883),
                    "token" to config.optString("token", ""),
                    "ntp_server" to config.optString("ntp_server", "")
                ))
                _toastMessage.postValue("Network configuration loaded")
            }

            if (jsonString.contains("\"status\"")) {
                stopLoading()
                val root = JSONObject(jsonString)
                val status = root.getJSONObject("status")

                _deviceStatusData.postValue(mapOf(
                    "wifi_connected" to status.optBoolean("wifi_connected", false),
                    "ssid" to status.optString("ssid", "Not Connected"),
                    "srv_connected" to status.optBoolean("srv_connected", false),
                    "tb_host" to status.optString("tb_host", "-")
                ))
                _toastMessage.postValue("Device network status updated")
            }

            if (jsonString.contains("\"currentTime\"")) {
                stopLoading()
                val root = JSONObject(jsonString)
                val deviceTime = root.optString("currentTime", "00:00")
                _currentDeviceTime.postValue(deviceTime)
                _toastMessage.postValue("Device time synchronized")
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun onCleared() {
        super.onCleared()
        setDisconnected()
    }

    fun readPowerMonitoringData() {
        sendSerialPayload("{\"getData\" : \"pm\"}")
    }

    fun readAllConfigs() {
        startLoadingWithTimeout()
        sendSerialPayload("{\"getData\" : \"timer\"}")
    }

    fun saveTimerConfig(id: Int, start: String, stop: String, enabled: Boolean) {
        startLoadingWithTimeout()
        val payload = "{\"timer${id}Start\": \"$start\",\"timer${id}Stop\": \"$stop\",\"timer${id}Enabled\": $enabled}"
        sendSerialPayload(payload)
    }

    fun setManualRelay(id: Int, status: Boolean) {
        startLoadingWithTimeout()
        val payload = "{\"method\": \"setRelay$id\",\"params\": {\"status\": $status}}"
        sendSerialPayload(payload)
    }

    fun readNetworkConfig() {
        startLoadingWithTimeout()
        sendSerialPayload("{\"getData\" : \"config\"}")
    }

    fun saveNetworkConfig(ssid: String, pass: String, host: String, port: Int, token: String, ntp: String) {
        startLoadingWithTimeout()
        val payload = "{\"config\":{\"ssid\":\"$ssid\",\"pass\":\"$pass\",\"tb_host\":\"$host\",\"port\":$port,\"token\":\"$token\",\"ntp_server\":\"$ntp\"}}"
        sendSerialPayload(payload)
    }

    fun readDeviceStatus() {
        startLoadingWithTimeout()
        sendSerialPayload("{\"getData\" : \"status\"}")
    }

    fun readDeviceTime() {
        startLoadingWithTimeout()
        sendSerialPayload("{\"getData\" : \"time\"}")
    }

    fun writeDeviceTime(formattedTime: String) {
        startLoadingWithTimeout()
        val payload = "{\"set_time\" : \"$formattedTime\"}"
        sendSerialPayload(payload)
    }

    fun startLoadingWithTimeout() {
        timeoutHandler.removeCallbacks(timeoutRunnable)
        _isLoading.value = true
        timeoutHandler.postDelayed(timeoutRunnable, 5000)
    }

    fun stopLoading() {
        timeoutHandler.removeCallbacks(timeoutRunnable)
        _isLoading.postValue(false)
    }
}