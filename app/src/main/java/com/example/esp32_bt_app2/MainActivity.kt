package com.example.esp32_bt_app2

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.setupWithNavController
import com.example.esp32_bt_app2.databinding.ActivityMainBinding
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.navigation.NavigationView

class MainActivity : AppCompatActivity(), NavigationView.OnNavigationItemSelectedListener {

    private lateinit var binding: ActivityMainBinding
    private lateinit var appBarConfiguration: AppBarConfiguration

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // FORCE LIGHT MODE (Disables auto dark theme color modifications completely)
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
        )

        // Initialize View Binding
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Set up the custom toolbar
        setSupportActionBar(binding.toolbar)

        // Find the Navigation Controller
        val navHostFragment = supportFragmentManager
            .findFragmentById(R.id.navHostFragment) as NavHostFragment
        val navController = navHostFragment.navController

        // Link the Drawer Layout to the Top-Level App Bar Destinations
        appBarConfiguration = AppBarConfiguration(
            setOf(
                R.id.pageOneFragment,
                R.id.pageTwoFragment,
                R.id.pageThreeFragment,
                R.id.pageFourFragment
            ),
            binding.drawerLayout
        )

        // Connect everything smoothly
        binding.toolbar.setupWithNavController(navController, appBarConfiguration)

        // FORCING THE NAVIGATION ICON TINT (Hamburger Menu)
        // This grabs the navigation toggle icon and tints it to solid white explicitly
        binding.toolbar.navigationIcon?.setTint(resources.getColor(android.R.color.white, theme))

        // Setup default page switching navigation hooks
        binding.navView.setupWithNavController(navController)

        // Register our custom interception click interface for custom menu items like 'About'
        binding.navView.setNavigationItemSelectedListener(this)

        // Fix the startup title lag by observing destination changes
        navController.addOnDestinationChangedListener { _, destination, _ ->
            supportActionBar?.title = destination.label
        }
    }

    // Inflate the top right action bar menu options layout
    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    // Intercept Top-Right Action Toolbar clicks (Exit Button)
    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_exit -> {
                showExitConfirmationDialog()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    // Intercept Sidebar Navigation Drawer element selections (About Button)
    override fun onNavigationItemSelected(item: MenuItem): Boolean {
        when (item.itemId) {
            R.id.nav_about -> {
                showAboutPopupDialog()
            }
            else -> {
                // For regular page fragments (1, 2, 3, 4), hand navigation back to standard NavController
                val navHostFragment = supportFragmentManager.findFragmentById(R.id.navHostFragment) as NavHostFragment
                val handled = androidx.navigation.ui.NavigationUI.onNavDestinationSelected(item, navHostFragment.navController)
                if (handled) {
                    binding.drawerLayout.closeDrawer(GravityCompat.START)
                }
            }
        }
        // Automatically close the sidebar when an action completes
        binding.drawerLayout.closeDrawer(GravityCompat.START)
        return true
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
                finishAffinity() // Safely exits the runtime engine loop and shuts down background streams
            }
            .setNegativeButton("Cancel") { dialog, _ -> dialog.dismiss() }
            .show()
    }
}