package com.example.esp32_bt_app2

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.esp32_bt_app2.databinding.FragmentPowerMonBinding

class PowerMonitoringFragment : Fragment() {

    private var _binding: FragmentPowerMonBinding? = null
    private val binding get() = _binding!!

    // Hook onto the global ViewModel handling the continuous background Bluetooth polling loop
    private val bluetoothViewModel: BluetoothViewModel by activityViewModels()

    // Localized polling handler bound directly to the Main UI Thread loop
    private val pollingHandler = Handler(Looper.getMainLooper())

    // Serial execution task
    private val pmRequestRunnable = object : Runnable {
        override fun run() {
            // Only request data if the device is actively connected
            if (bluetoothViewModel.isConnected.value == true) {
                bluetoothViewModel.readPowerMonitoringData()

                // Schedule the next serial poll check in 2 seconds (2000ms)
                pollingHandler.postDelayed(this, 2000)
            }
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPowerMonBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Observe continuous telemetry updates coming from the background thread loop
        bluetoothViewModel.powerData.observe(viewLifecycleOwner) { metricsMap ->
            if (metricsMap != null) {
                binding.tvTableStatus.text = "Device Online (Auto Updates Every 5s)"
                binding.tvVoltage.text = metricsMap["voltage"]
                binding.tvCurrent.text = metricsMap["current"]
                binding.tvPower.text = metricsMap["power"]
                binding.tvPowerFactor.text = metricsMap["powerFactor"]
                binding.tvFrequency.text = metricsMap["frequency"]
                binding.tvEnergy.text = metricsMap["energy"]
                binding.tvTemperature.text = metricsMap["temperature"]
                // Check Error Code map state conditions
                val errorCode = metricsMap["errorCode"]
                if (errorCode == "0") {
                    binding.tvModuleStatus.text = "Status: PM Module OK"
                    binding.tvModuleStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_green_dark))
                } else if (errorCode == "1") {
                    binding.tvModuleStatus.text = "Status: PM Module Error"
                    binding.tvModuleStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.holo_red_dark))
                } else {
                    binding.tvModuleStatus.text = "Status: Unknown Error Flag"
                    binding.tvModuleStatus.setTextColor(ContextCompat.getColor(requireContext(), android.R.color.darker_gray))
                }
            } else {
                binding.tvTableStatus.text = "Device Offline - No Data Available"
                clearTableValues()
            }
        }
    }

    private fun clearTableValues() {
        binding.tvVoltage.text = "--- V"
        binding.tvCurrent.text = "--- A"
        binding.tvPower.text = "--- W"
        binding.tvPowerFactor.text = "---"
        binding.tvFrequency.text = "--- Hz"
        binding.tvEnergy.text = "--- kWh"
        binding.tvTemperature.text = "--- °C"
    }

    // --- CRITICAL LIFE CYCLE HOOKS ---

    override fun onResume() {
        super.onResume()
        // The moment the user opens this page, kick off the loop instantly
        if (bluetoothViewModel.isConnected.value == true) {
            pollingHandler.post(pmRequestRunnable)
        } else {
            Toast.makeText(context, "Connect via Device Status to stream telemetry data", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onPause() {
        super.onPause()
        // The moment the user slides the menu away or clicks another page, kill the loop!
        pollingHandler.removeCallbacks(pmRequestRunnable)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Extra fail-safe cleanup to prevent memory leaks
        pollingHandler.removeCallbacks(pmRequestRunnable)
        _binding = null
    }
}