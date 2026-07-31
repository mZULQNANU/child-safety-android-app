package com.fyp.childsafety.ui

import android.content.pm.PackageManager
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.fyp.childsafety.R
import com.fyp.childsafety.databinding.ActivityMainBinding
import com.fyp.childsafety.utils.PermissionManager
import com.fyp.childsafety.utils.SharedPrefsHelper

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var permissionManager: PermissionManager

    // Which role is this device — "child" or "parent"
    private var userRole = "child"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Get role from intent (passed by RoleSelectionActivity)
        // or fall back to saved preference
        userRole = intent.getStringExtra("role")
            ?: SharedPrefsHelper.getRole(this)

        setupNavigation()
        setupPermissions()
    }

    private fun setupNavigation() {
        val navHost = supportFragmentManager
            .findFragmentById(binding.navHostFragment.id) as NavHostFragment
        val navController = navHost.navController

        // Load different navigation graph based on role
        val navGraph = if (userRole == "parent") {
            // Parent sees: Parent Dashboard, Logs, Recordings, Settings
            navController.navInflater.inflate(R.navigation.nav_graph_parent)
        } else {
            // Child sees: Dashboard, Logs, Recordings, Settings
            navController.navInflater.inflate(R.navigation.nav_graph_child)
        }
        navController.graph = navGraph

        // After setting the navGraph, switch bottom nav menu for parent
        if (userRole == "parent") {
            binding.bottomNav.menu.clear()
            binding.bottomNav.inflateMenu(R.menu.bottom_nav_parent)
        }

        // Link bottom nav to the correct graph
        binding.bottomNav.setupWithNavController(navController)

        // Update toolbar title when screen changes
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.toolbar.title = destination.label
        }
    }

    private fun setupPermissions() {
        permissionManager = PermissionManager(this)
        if (!permissionManager.allGranted()) {
            permissionManager.requestAll()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        permissionManager.handleResult(
            requestCode, permissions, grantResults,
            onAllGranted = {},
            onDenied = {}
        )
    }
}