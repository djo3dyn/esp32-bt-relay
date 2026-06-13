package com.example.esp32_bt_app2

import android.app.TimePickerDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.example.esp32_bt_app2.databinding.FragmentTimerConfigBinding
import java.util.Calendar

class TimerConfigFragment : Fragment() {

    private var _binding: FragmentTimerConfigBinding? = null
    private val binding get() = _binding!!

    private val bluetoothViewModel: BluetoothViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTimerConfigBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // Read Current Clock Time from hardware with guard logic
        binding.btnReadTime.setOnClickListener {
            if (isDeviceConnected()) {
                bluetoothViewModel.readDeviceTime()
            }
        }

        // Send current local Android system time to hardware
        binding.btnWriteTime.setOnClickListener {
            if (isDeviceConnected()) {
                val calendar = Calendar.getInstance()
                val currentFormattedTime = String.format(
                    java.util.Locale.US,
                    "%02d:%02d",
                    calendar.get(Calendar.HOUR_OF_DAY),
                    calendar.get(Calendar.MINUTE)
                )
                bluetoothViewModel.writeDeviceTime(currentFormattedTime)
            }
        }

        // Global Read All Configurations Button Click
        binding.btnReadAll.setOnClickListener {
            if (isDeviceConnected()) {
                // 1. Kick off the loading wheel animation locally
                //bluetoothViewModel.startLoadingWithTimeout()
                bluetoothViewModel.readAllConfigs()
            }
        }

        // Setup Time picker dialog listeners for each individual button
        setupTimePicker(binding.btnT1Start)
        setupTimePicker(binding.btnT1Stop)
        setupTimePicker(binding.btnT2Start)
        setupTimePicker(binding.btnT2Stop)
        setupTimePicker(binding.btnT3Start)
        setupTimePicker(binding.btnT3Stop)

        // Bind Save Config Execution Buttons
        binding.btnT1Save.setOnClickListener {
            if (isDeviceConnected()) {
                val start = binding.btnT1Start.text.toString().replace("Start: ", "")
                val stop = binding.btnT1Stop.text.toString().replace("Stop: ", "")
                bluetoothViewModel.saveTimerConfig(1, start, stop, binding.swT1Enabled.isChecked)
            }
        }
        binding.btnT2Save.setOnClickListener {
            if (isDeviceConnected()) {
                val start = binding.btnT2Start.text.toString().replace("Start: ", "")
                val stop = binding.btnT2Stop.text.toString().replace("Stop: ", "")
                bluetoothViewModel.saveTimerConfig(2, start, stop, binding.swT2Enabled.isChecked)
            }
        }
        binding.btnT3Save.setOnClickListener {
            if (isDeviceConnected()) {
                val start = binding.btnT3Start.text.toString().replace("Start: ", "")
                val stop = binding.btnT3Stop.text.toString().replace("Stop: ", "")
                bluetoothViewModel.saveTimerConfig(3, start, stop, binding.swT3Enabled.isChecked)
            }
        }

        // Bind Manual Relay Switch toggles
        binding.swT1Relay.setOnClickListener {
            if (isDeviceConnected()) {
                bluetoothViewModel.setManualRelay(1, binding.swT1Relay.isChecked)
            } else {
                binding.swT1Relay.isChecked = !binding.swT1Relay.isChecked
            }
        }
        binding.swT2Relay.setOnClickListener {
            if (isDeviceConnected()) {
                bluetoothViewModel.setManualRelay(2, binding.swT2Relay.isChecked)
            } else {
                binding.swT2Relay.isChecked = !binding.swT2Relay.isChecked
            }
        }
        binding.swT3Relay.setOnClickListener {
            if (isDeviceConnected()) {
                bluetoothViewModel.setManualRelay(3, binding.swT3Relay.isChecked)
            } else {
                binding.swT3Relay.isChecked = !binding.swT3Relay.isChecked
            }
        }

        // Observe incoming structural data values
        observeTimersData()
    }

    private fun setupTimePicker(button: Button) {
        button.setOnClickListener {
            val calendar = Calendar.getInstance()
            val hour = calendar.get(Calendar.HOUR_OF_DAY)
            val minute = calendar.get(Calendar.MINUTE)

            TimePickerDialog(requireContext(), { _, selectedHour, selectedMinute ->
                val prefix = if (button.id == R.id.btnT1Start || button.id == R.id.btnT2Start || button.id == R.id.btnT3Start) "Start: " else "Stop: "
                button.text = String.format("%s%02d:%02d", prefix, selectedHour, selectedMinute)
            }, hour, minute, true).show()
        }
    }

    private fun observeTimersData() {
        // Observe Responses for Notification Toast Events
        bluetoothViewModel.toastMessage.observe(viewLifecycleOwner) { msg ->
            if (msg != null) {
                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                bluetoothViewModel.clearToastMessage()
            }
        }

        // Observe the Device Clock Time stream data
        bluetoothViewModel.currentDeviceTime.observe(viewLifecycleOwner) { timeText ->
            binding.tvDeviceTime.text = timeText
        }

        // Map Timer 1 UI Elements
        bluetoothViewModel.timer1Data.observe(viewLifecycleOwner) { data ->
            data?.let {
                binding.btnT1Start.text = "Start: ${it["start"]}"
                binding.btnT1Stop.text = "Stop: ${it["stop"]}"
                binding.swT1Enabled.isChecked = it["enabled"] as Boolean
                binding.swT1Relay.isChecked = it["relay"] as Boolean
            }
        }

        // Map Timer 2 UI Elements
        bluetoothViewModel.timer2Data.observe(viewLifecycleOwner) { data ->
            data?.let {
                binding.btnT2Start.text = "Start: ${it["start"]}"
                binding.btnT2Stop.text = "Stop: ${it["stop"]}"
                binding.swT2Enabled.isChecked = it["enabled"] as Boolean
                binding.swT2Relay.isChecked = it["relay"] as Boolean
            }
        }

        // Map Timer 3 UI Elements
        bluetoothViewModel.timer3Data.observe(viewLifecycleOwner) { data ->
            data?.let {
                binding.btnT3Start.text = "Start: ${it["start"]}"
                binding.btnT3Stop.text = "Stop: ${it["stop"]}"
                binding.swT3Enabled.isChecked = it["enabled"] as Boolean
                binding.swT3Relay.isChecked = it["relay"] as Boolean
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