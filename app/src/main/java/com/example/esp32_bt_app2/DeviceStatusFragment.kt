package com.example.esp32_bt_app2

import android.Manifest
import android.app.AlertDialog
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.esp32_bt_app2.databinding.FragmentDeviceStatusBinding

class DeviceStatusFragment : Fragment() {

    private var _binding: FragmentDeviceStatusBinding? = null
    private val binding get() = _binding!!

    private var bluetoothAdapter: BluetoothAdapter? = null

    // Bind to the shared Activity-level ViewModel
    private val bluetoothViewModel: BluetoothViewModel by activityViewModels()

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.all { it.value }) {
            showBluetoothDeviceDialog()
        } else {
            Toast.makeText(context, "Bluetooth permissions required.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDeviceStatusBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val bluetoothManager = requireContext().getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
        bluetoothAdapter = bluetoothManager.adapter

        // Observe main Bluetooth RFCOMM link state
        bluetoothViewModel.isConnected.observe(viewLifecycleOwner) { isConnected ->
            if (isConnected) {
                val device = bluetoothViewModel.connectedDevice.value
                val deviceName = try { device?.name ?: "Unknown Device" } catch (e: SecurityException) { "Unknown Device" }

                binding.tvConnectionStatus.text = "Status: Connected to $deviceName"
                binding.tvConnectionStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_green_dark))
                binding.btnConnect.text = "Disconnect Device"
                binding.btnUpdateStatus.isEnabled = true
            } else {
                binding.tvConnectionStatus.text = "Status: Disconnected"
                binding.tvConnectionStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark))
                binding.btnConnect.text = "Connect Device"
                binding.btnUpdateStatus.isEnabled = false
                clearStatusTable()
            }
        }

        // Manual network status update click listener
        binding.btnUpdateStatus.setOnClickListener {
            if (bluetoothViewModel.isConnected.value == true) {
                bluetoothViewModel.readDeviceStatus()
            } else {
                Toast.makeText(context, "Please connect to Bluetooth device first", Toast.LENGTH_SHORT).show()
            }
        }

        binding.btnConnect.setOnClickListener {
            if (bluetoothViewModel.isConnected.value == true) {
                disconnectDevice()
            } else {
                checkPermissionsAndProceed()
            }
        }

        // Listen for internal system diagnostic payloads
        observeDeviceNetworkDiagnostics()
    }

    private fun observeDeviceNetworkDiagnostics() {
        bluetoothViewModel.deviceStatusData.observe(viewLifecycleOwner) { statusMap ->
            if (statusMap != null) {
                // Parse Wi-Fi Status flag
                val isWifiConnected = statusMap["wifi_connected"] as? Boolean ?: false
                if (isWifiConnected) {
                    binding.tvWifiStatus.text = "Connected"
                    binding.tvWifiStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_green_dark))
                } else {
                    binding.tvWifiStatus.text = "Disconnected"
                    binding.tvWifiStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark))
                }

                // Parse Connected Network Name
                binding.tvConnectedSsid.text = statusMap["ssid"].toString()

                // Parse MQTT Server Broker Connection Flag
                val isSrvConnected = statusMap["srv_connected"] as? Boolean ?: false
                if (isSrvConnected) {
                    binding.tvMqttStatus.text = "Online"
                    binding.tvMqttStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_green_dark))
                } else {
                    binding.tvMqttStatus.text = "Offline"
                    binding.tvMqttStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark))
                }

                // Parse Host Endpoint Address
                binding.tvTbHostAddress.text = statusMap["tb_host"].toString()
            }
        }
    }

    private fun clearStatusTable() {
        binding.tvWifiStatus.text = "Disconnected"
        binding.tvWifiStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark))
        binding.tvConnectedSsid.text = "-"
        binding.tvMqttStatus.text = "Offline"
        binding.tvMqttStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark))
        binding.tvTbHostAddress.text = "-"
    }

    private fun checkPermissionsAndProceed() {
        val requiredPermissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

        val missingPermissions = requiredPermissions.filter {
            ContextCompat.checkSelfPermission(requireContext(), it) != PackageManager.PERMISSION_GRANTED
        }

        if (missingPermissions.isEmpty()) {
            showBluetoothDeviceDialog()
        } else {
            requestPermissionLauncher.launch(missingPermissions.toTypedArray())
        }
    }

    private fun showBluetoothDeviceDialog() {
        if (bluetoothAdapter == null) {
            Toast.makeText(context, "Bluetooth not supported on this device", Toast.LENGTH_SHORT).show()
            return
        }

        if (!bluetoothAdapter!!.isEnabled) {
            Toast.makeText(context, "Please turn on Bluetooth first", Toast.LENGTH_SHORT).show()
            return
        }

        val pairedDevices: Set<BluetoothDevice>? = try {
            bluetoothAdapter!!.bondedDevices
        } catch (e: SecurityException) {
            null
        }

        val deviceList = pairedDevices?.toList() ?: emptyList()

        if (deviceList.isEmpty()) {
            Toast.makeText(context, "No paired devices found. Pair via Settings first.", Toast.LENGTH_LONG).show()
            return
        }

        val deviceNames = deviceList.map { device ->
            val name = try { device.name ?: "Unknown Device" } catch (e: SecurityException) { "Unknown Device" }
            "$name\n(${device.address})"
        }.toTypedArray()

        AlertDialog.Builder(requireContext())
            .setTitle("Select BT IoT Device")
            .setItems(deviceNames) { _, which ->
                connectToDevice(deviceList[which])
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun connectToDevice(device: BluetoothDevice) {
        // Update data in your global background viewmodel state
        bluetoothViewModel.setConnected(device)

        val deviceName = try { device.name ?: "Unknown Device" } catch (e: SecurityException) { "Unknown Device" }
        Toast.makeText(context, "Connected to $deviceName", Toast.LENGTH_SHORT).show()
    }

    private fun disconnectDevice() {
        // Reset the background viewmodel state
        bluetoothViewModel.setDisconnected()
        Toast.makeText(context, "Device Disconnected", Toast.LENGTH_SHORT).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}