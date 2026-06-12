package com.example.esp32_bt_app2

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.esp32_bt_app2.databinding.FragmentNetworkConfigBinding

class NetworkConfigFragment : Fragment() {

    private var _binding: FragmentNetworkConfigBinding? = null
    private val binding get() = _binding!!

    private val bluetoothViewModel: BluetoothViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentNetworkConfigBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Bind Read Click Event with validation guard
        binding.btnReadConfig.setOnClickListener {
            if (isDeviceConnected()) {
                bluetoothViewModel.readNetworkConfig()
            }
        }

        // Bind Save Click Event with form evaluation logic
        binding.btnSaveConfig.setOnClickListener {
            if (isDeviceConnected()) {
                val ssid = binding.etSsid.text.toString().trim()
                val pass = binding.etPass.text.toString().trim()
                val host = binding.etTbHost.text.toString().trim()
                val portStr = binding.etPort.text.toString().trim()
                val token = binding.etTbToken.text.toString().trim()
                val ntp = binding.etNtpServer.text.toString().trim()

                if (ssid.isEmpty() || host.isEmpty() || portStr.isEmpty() || token.isEmpty()) {
                    Toast.makeText(context, "Please fill in all network fields", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val port = portStr.toIntOrNull() ?: 1883
                bluetoothViewModel.saveNetworkConfig(ssid, pass, host, port, token, ntp)
            }
        }

        // Setup background data synchronization observers
        observeConfigStream()
    }

    private fun observeConfigStream() {
        // Observe status string confirmations mapped via serial pipeline responses
        bluetoothViewModel.toastMessage.observe(viewLifecycleOwner) { msg ->
            msg?.let {
                Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
                bluetoothViewModel.clearToastMessage()
            }
        }

        // Populate field states when payload resolves successfully
        bluetoothViewModel.networkConfigData.observe(viewLifecycleOwner) { configMap ->
            configMap?.let {
                binding.etSsid.setText(it["ssid"].toString())
                binding.etPass.setText(it["pass"].toString())
                binding.etTbHost.setText(it["tb_host"].toString())
                binding.etPort.setText(it["port"].toString())
                binding.etTbToken.setText(it["token"].toString())
                binding.etNtpServer.setText(it["ntp_server"].toString())
            }
        }
    }

    private fun isDeviceConnected(): Boolean {
        val connected = bluetoothViewModel.isConnected.value ?: false
        if (!connected) {
            Toast.makeText(context, "Device not connected. Please connect via Device Status page.", Toast.LENGTH_LONG).show()
        }
        return connected
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}