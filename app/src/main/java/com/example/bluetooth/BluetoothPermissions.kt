package com.example.bluetooth

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import androidx.core.content.ContextCompat

class BluetoothPermissions(
    context: Context,
    private val sdkIntProvider: () -> Int = { Build.VERSION.SDK_INT }
) {
    private val appContext = context.applicationContext

    fun hasConnectPermission(): Boolean {
        return if (sdkIntProvider() >= Build.VERSION_CODES.S) {
            isGranted(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            isGranted(Manifest.permission.BLUETOOTH)
        }
    }

    fun hasScanPermission(): Boolean {
        return if (sdkIntProvider() >= Build.VERSION_CODES.S) {
            isGranted(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            isGranted(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun requiresLocationServiceForScan(): Boolean = sdkIntProvider() < Build.VERSION_CODES.S

    fun isLocationServiceEnabled(): Boolean {
        if (!requiresLocationServiceForScan()) return true
        val lm = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lm.isLocationEnabled
            } else {
                lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
            }
        } catch (_: Exception) {
            false
        }
    }

    fun requiredRuntimePermissions(): Array<String> {
        return if (sdkIntProvider() >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    fun getPermissionState(): BluetoothPermissionState {
        val sdk = sdkIntProvider()
        val connect = hasConnectPermission()
        val scan = hasScanPermission()
        val missing = buildList {
            if (sdk >= Build.VERSION_CODES.S) {
                if (!connect) add(Manifest.permission.BLUETOOTH_CONNECT)
                if (!scan) add(Manifest.permission.BLUETOOTH_SCAN)
            } else {
                if (!scan) add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
        }
        return BluetoothPermissionState(
            sdkInt = sdk,
            hasConnectPermission = connect,
            hasScanPermission = scan,
            requiresLocationForScan = requiresLocationServiceForScan(),
            isLocationEnabled = isLocationServiceEnabled(),
            missingPermissions = missing
        )
    }

    private fun isGranted(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(appContext, permission) ==
            PackageManager.PERMISSION_GRANTED
    }
}
