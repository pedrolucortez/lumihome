package com.personalcontrol.center.integrations.muse.gadget

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import java.util.concurrent.ConcurrentHashMap

/**
 * Safely lends the device Bluetooth adapter a name recognized by the Muse app
 * during BLE setup and restores the original name afterward (even across crashes).
 * Port of `hypery11/muse-gadget-everywhere` `BluetoothName.kt`, without static Context leaks.
 */
object MuseBluetoothName {
    const val MAX_BYTES = 24
    private const val PREFS_NAME = "muse_bluetooth_name"
    private const val KEY_OWN = "own"
    private const val KEY_LENT = "lent"
    private const val CONFIRM_MS = 5000L
    private const val POLL_MS = 50L
    private val PREFIXES = listOf("MuseGadget", "Muse Gadget", "MG-")

    private val lock = Any()
    private val borrowers = ConcurrentHashMap.newKeySet<Any>()
    @Volatile private var bluetoothOnReceiver: BroadcastReceiver? = null

    fun listed(name: String?): Boolean = PREFIXES.any { prefix ->
        name != null &&
            name.startsWith(prefix, ignoreCase = true) &&
            name.drop(prefix.length).trimStart('-', ' ').isNotEmpty()
    }

    fun fits(name: String): Boolean = name.toByteArray().size <= MAX_BYTES

    private fun works(name: String?): Boolean = name != null && listed(name) && fits(name)

    private fun isLent(now: String, lent: String?): Boolean =
        lent != null && lent.startsWith(now, ignoreCase = true)

    @SuppressLint("MissingPermission")
    fun lend(context: Context, name: String, owner: Any): Boolean {
        val appContext = context.applicationContext
        borrowers += owner
        return synchronized(lock) {
            try {
                if (owner !in borrowers) return@synchronized false
                val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
                    ?: return@synchronized false
                lendLocked(appContext, adapter, name)
            } catch (_: SecurityException) {
                false
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun lendLocked(appContext: Context, adapter: BluetoothAdapter, name: String): Boolean {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = adapter.name ?: return false
        val lent = prefs.getString(KEY_LENT, null)
        val own = prefs.getString(KEY_OWN, null)?.takeIf { now == it || isLent(now, lent) }
        if (own == null && works(now)) {
            forget(appContext)
            return true
        }
        if (!prefs.edit().putString(KEY_OWN, own ?: now).putString(KEY_LENT, name).commit()) {
            return works(now)
        }
        if (!adapter.setName(name)) {
            if (own == null || lent == null) {
                forget(appContext)
            } else {
                prefs.edit().putString(KEY_OWN, own).putString(KEY_LENT, lent).commit()
            }
            return works(adapter.name)
        }
        if (confirmName(adapter, name)) return works(name)
        val actual = adapter.name
        if (actual != null && actual != (own ?: now) && listed(actual)) {
            prefs.edit().putString(KEY_OWN, own ?: now).putString(KEY_LENT, actual).commit()
        }
        return works(actual)
    }

    fun giveBack(context: Context, owner: Any = this) {
        val appContext = context.applicationContext
        val had = borrowers.remove(owner)
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (borrowers.isEmpty() && (had || prefs.contains(KEY_OWN))) {
            Thread({ restore(appContext) }, "muse-bt-name-restore").start()
        }
    }

    @SuppressLint("MissingPermission")
    private fun restore(appContext: Context): Boolean = synchronized(lock) {
        val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val own = prefs.getString(KEY_OWN, null) ?: return true
        if (borrowers.isNotEmpty()) return false
        try {
            val adapter = appContext.getSystemService(BluetoothManager::class.java)?.adapter
                ?: return false
            if (!adapter.isEnabled) {
                registerBluetoothOnReceiver(appContext)
                if (!adapter.isEnabled) return false
            }
            val now = adapter.name
            val userRenamed = now != null && now != own && !isLent(now, prefs.getString(KEY_LENT, null))
            val restored = userRenamed || (adapter.setName(own) && confirmName(adapter, own))
            if (restored) {
                forget(appContext)
            } else {
                registerBluetoothOnReceiver(appContext)
            }
            restored
        } catch (_: SecurityException) {
            false
        }
    }

    @SuppressLint("MissingPermission")
    private fun confirmName(adapter: BluetoothAdapter, expected: String): Boolean {
        val deadline = SystemClock.elapsedRealtime() + CONFIRM_MS
        while (adapter.name != expected) {
            if (SystemClock.elapsedRealtime() >= deadline) return false
            Thread.sleep(POLL_MS)
        }
        return true
    }

    private fun forget(appContext: Context) {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .remove(KEY_OWN)
            .remove(KEY_LENT)
            .commit()
        synchronized(this) {
            bluetoothOnReceiver?.let { receiver ->
                runCatching { appContext.unregisterReceiver(receiver) }
            }
            bluetoothOnReceiver = null
        }
    }

    private fun registerBluetoothOnReceiver(appContext: Context) {
        synchronized(this) {
            if (bluetoothOnReceiver != null) return
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(context: Context, intent: Intent) {
                    if (intent.getIntExtra(BluetoothAdapter.EXTRA_STATE, -1) == BluetoothAdapter.STATE_ON) {
                        Thread({ restore(appContext) }, "muse-bt-name-restore").start()
                    }
                }
            }
            bluetoothOnReceiver = receiver
            appContext.registerReceiver(receiver, IntentFilter(BluetoothAdapter.ACTION_STATE_CHANGED))
        }
    }
}
