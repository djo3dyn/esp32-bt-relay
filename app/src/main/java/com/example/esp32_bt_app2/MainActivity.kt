package com.example.esp32_bt_app2

import android.content.ContentValues.TAG
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupWithNavController
import com.example.esp32_bt_app2.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.util.Log
import androidx.core.graphics.toColorInt
import androidx.activity.enableEdgeToEdge

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var appBarConfiguration: AppBarConfiguration

    private val bluetoothViewModel: BluetoothViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // FORCE LIGHT MODE (Disables auto dark theme color modifications completely)
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
        )

        // Initialize View Binding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // --- ADD THIS ANDROID 16 STATUS BAR FIX BLOCK ---
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(binding.toolbar) { view, insets ->
            val statusBarInsets = insets.getInsets(androidx.core.view.WindowInsetsCompat.Type.statusBars())

            // Dynamically assign the top margin to match the exact size of the status bar
            val params = view.layoutParams as android.view.ViewGroup.MarginLayoutParams
            params.topMargin = statusBarInsets.top
            view.layoutParams = params

            insets
        }

        // Set up the custom toolbar header
        setSupportActionBar(binding.toolbar)

        // Find the Navigation Controller
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.navHostFragment) as NavHostFragment
        val navController = navHostFragment.navController

        // Configure AppBar top-level destinations (No drawer layout parameter used here)
        appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.pageOneFragment,
                R.id.pageTwoFragment,
                R.id.pageThreeFragment,
                R.id.pageFourFragment
            )
        )

        // Connect the top Toolbar title synchronization
        binding.toolbar.setupWithNavController(navController, appBarConfiguration)

        // CONNECT THE BOTTOM NAVIGATION BAR DIRECTLY TO NAVCONTROLLER
        // Jetpack components match click item IDs directly to fragment layouts automatically!
        binding.bottomNavView.setupWithNavController(navController)

        // Update the addOnDestinationChangedListener inside MainActivity.kt -> onCreate
        navController.addOnDestinationChangedListener { _, destination, _ ->
            supportActionBar?.title = "  " + destination.label
            supportActionBar?.setDisplayShowHomeEnabled(true)

            // 1. Point directly to your custom drawable vector file names
            val iconRes = when (destination.id) {
                R.id.pageOneFragment -> R.drawable.ic_device      // Your status icon file
                R.id.pageTwoFragment -> R.drawable.ic_power    // Your telemetry icon file
                R.id.pageThreeFragment -> R.drawable.ic_timer      // Your custom timer icon file
                R.id.pageFourFragment -> R.drawable.ic_network     // Your network icon file
                else -> R.drawable.ic_dialog_info
            }

            // 2. Fetch your custom vector asset
            val drawable = androidx.core.content.ContextCompat.getDrawable(this, iconRes)

            if (drawable != null) {
                // 3. Mutate the vector layer wrapper so it accepts changes safely
                val wrappedDrawable = androidx.core.graphics.drawable.DrawableCompat.wrap(drawable).mutate()

                // 4. Force tint the vector lines to solid White
                androidx.core.graphics.drawable.DrawableCompat.setTint(
                    wrappedDrawable,
                    android.graphics.Color.WHITE
                )

                // 5. Render the white icon to the action header
                supportActionBar?.setIcon(wrappedDrawable)
            }
        }

        // Observe global loading status flags
        bluetoothViewModel.isLoading.observe(this) { loading ->
            if (loading) {
                binding.loadingOverlay.visibility = android.view.View.VISIBLE
                binding.loadingOverlay.isClickable = true
                binding.loadingOverlay.isFocusable = true
            } else {
                binding.loadingOverlay.visibility = android.view.View.GONE
                binding.loadingOverlay.isClickable = false
                binding.loadingOverlay.isFocusable = false
                binding.loadingOverlay.clearFocus()
            }
        }

        // Emergency manual cancel: Tap dark screen overlay during active loading to clear it manually
        binding.loadingOverlay.setOnClickListener {
            if (bluetoothViewModel.isLoading.value == true) {
                bluetoothViewModel.stopLoading()
            }
        }
    }

    // Inflate the top right action bar menu options layout (Exit & About Actions)
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    // Intercept Top-Right Toolbar Option Action clicks
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_exit -> {
                showExitConfirmationDialog()
                true
            }
            // Optional: If you want to place your "About" dialog on the top action bar instead,
            // simply add an item with this ID into main_menu.xml and it will trigger cleanly right here!
            R.id.action_about -> {
                showAboutPopupDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun showAboutPopupDialog() {
        val aboutText = """
            📦 App Name: Bluetooth IoT Relay
            ⚙️ Version: 1.0.2 (Production Stable)
            
            This application provides full serial hardware instrumentation telemetry and industrial automated control configurations for linked smart infrastructure.
            
            Key Systems:
            • Low-latency Bluetooth RFCOMM Client Engine
            • Live Power Monitoring (PM) Analysis Grid
            • Multi-Channel Relational Timer Schedulers
            • ThingsBoard MQTT & Network Configuration Provisioning
            
            © 2026 Abadi IoT All Rights Reserved.
        """.trimIndent()

        MaterialAlertDialogBuilder(this)
            .setTitle("About Application")
            .setMessage(aboutText)
            .setIcon(R.mipmap.ic_launcher)
            .setPositiveButton("Dismiss") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun showExitConfirmationDialog() {
        MaterialAlertDialogBuilder(this)
            .setTitle("Exit Application")
            .setMessage("Are you sure you want to terminate the management dashboard and close the application?")
            .setPositiveButton("Exit App") { _, _ ->
                finishAffinity()
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }
}