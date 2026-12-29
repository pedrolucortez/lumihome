package com.personalcontrol.center.integrations.muse.gadget

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.BluetoothLeAdvertiser
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import android.util.Log
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

interface MuseBleTransport {
    fun sendPackets(packets: List<ByteArray>): Boolean
    fun currentMtu(): Int
    fun disconnect(delayMs: Long)
}

/**
 * Android BLE GATT peripheral implementing meta/muse-gadget-sdk setup UUIDs
 * and framing so the official Muse app pairs unchanged.
 */
@SuppressLint("MissingPermission")
class MuseBlePeripheralTransport(private val appContext: Context) : MuseBleTransport {

    companion object {
        private const val TAG = "MuseBleTransport"
        val SERVICE_UUID: UUID = UUID.fromString("7fdd3d1c-38ea-46cf-8b46-314ecf5f240c")
        val RX_UUID: UUID = UUID.fromString("4d593029-28a2-4a6e-a1f0-3c2d5e8f9b01")
        val TX_UUID: UUID = UUID.fromString("d75dc4ca-7b2b-4e9c-8f0a-1d2e3f4a5b6c")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
        private const val PAIRED_FLAG_COMPANY_ID = 0xFFFF
        private const val DEFAULT_MTU = 23
        private const val NOTIFY_TIMEOUT_S = 5L
    }

    @Volatile private var listener: MuseBleSetupController? = null
    private val pendingWrites = ConcurrentLinkedQueue<ByteArray>()
    private val peers = ConcurrentHashMap<String, Int>()

    @Volatile private var mtuValue = DEFAULT_MTU
    @Volatile private var device: BluetoothDevice? = null
    @Volatile private var notifying = false
    @Volatile private var notifyLatch: CountDownLatch? = null
    @Volatile private var lastNotifyStatus = BluetoothGatt.GATT_SUCCESS
    @Volatile private var opened = false
    @Volatile private var closed = false
    @Volatile var listed: Boolean = false
        private set

    private val serviceLatch = CountDownLatch(1)
    private val advertiseLatch = CountDownLatch(1)
    @Volatile private var serviceStatus = -1
    @Volatile private var advertiseStatus = -1

    @Volatile private var gattServer: BluetoothGattServer? = null
    private var advertiser: BluetoothLeAdvertiser? = null
    private var txChar: BluetoothGattCharacteristic? = null
    private val handler = Handler(Looper.getMainLooper())

    fun attachController(controller: MuseBleSetupController) = synchronized(pendingWrites) {
        listener = controller
        while (true) {
            val packet = pendingWrites.poll() ?: break
            controller.onWrite(packet)
        }
    }

    override fun currentMtu(): Int = mtuValue

    fun isOpen(): Boolean = opened && !closed

    @Synchronized
    override fun sendPackets(packets: List<ByteArray>): Boolean {
        for (packet in packets) {
            if (!sendPacket(packet)) return false
        }
        return true
    }

    private fun sendPacket(packet: ByteArray): Boolean {
        if (!isOpen() || packet.size > mtuValue - 3) return false
        val server = gattServer ?: return false
        val dev = device ?: return false
        val tx = txChar ?: return false
        if (!notifying) return false

        val latch = CountDownLatch(1)
        lastNotifyStatus = BluetoothGatt.GATT_FAILURE
        notifyLatch = latch

        val accepted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            server.notifyCharacteristicChanged(dev, tx, false, packet) == BluetoothGatt.GATT_SUCCESS
        } else {
            @Suppress("DEPRECATION")
            tx.value = packet
            @Suppress("DEPRECATION")
            server.notifyCharacteristicChanged(dev, tx, false)
        }
        if (!accepted) {
            Log.w(TAG, "notify rejected (${packet.size}B)")
            return false
        }
        if (!latch.await(NOTIFY_TIMEOUT_S, TimeUnit.SECONDS)) {
            Log.w(TAG, "notify timeout (${packet.size}B)")
            shutdown()
            return false
        }
        return lastNotifyStatus == BluetoothGatt.GATT_SUCCESS
    }

    override fun disconnect(delayMs: Long) {
        val dev = device ?: return
        handler.postDelayed(
            {
                runCatching { gattServer?.cancelConnection(dev) }
            },
            delayMs.coerceAtLeast(0L),
        )
    }

    fun open(bleName: String) {
        check(!closed) { "Pareamento cancelado" }
        if (opened) return
        try {
            val manager = appContext.getSystemService(BluetoothManager::class.java)
                ?: throw IllegalStateException("Bluetooth indisponível neste aparelho")
            val adapter: BluetoothAdapter = manager.adapter
                ?: throw IllegalStateException("Adaptador Bluetooth ausente")
            if (!adapter.isEnabled) {
                throw IllegalStateException("Ative o Bluetooth antes de parear com a Muse")
            }
            advertiser = adapter.bluetoothLeAdvertiser
                ?: throw IllegalStateException("Este aparelho não suporta anúncio BLE periférico")

            val service = BluetoothGattService(SERVICE_UUID, BluetoothGattService.SERVICE_TYPE_PRIMARY)
            val rx = BluetoothGattCharacteristic(
                RX_UUID,
                BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
                BluetoothGattCharacteristic.PERMISSION_WRITE,
            )
            val tx = BluetoothGattCharacteristic(
                TX_UUID,
                BluetoothGattCharacteristic.PROPERTY_READ or BluetoothGattCharacteristic.PROPERTY_NOTIFY,
                BluetoothGattCharacteristic.PERMISSION_READ,
            )
            tx.addDescriptor(
                BluetoothGattDescriptor(
                    CCCD_UUID,
                    BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE,
                ),
            )
            service.addCharacteristic(rx)
            service.addCharacteristic(tx)
            txChar = tx

            gattServer = manager.openGattServer(appContext, serverCallback)
                ?: throw IllegalStateException("Falha ao abrir servidor GATT")
            if (!gattServer!!.addService(service)) {
                throw IllegalStateException("Falha ao registrar serviço GATT da Muse")
            }
            check(serviceLatch.await(5, TimeUnit.SECONDS) && serviceStatus == BluetoothGatt.GATT_SUCCESS && !closed) {
                "Registro do serviço GATT falhou ou expirou"
            }

            listed = MuseBluetoothName.lend(appContext, bleName, this)
            check(!closed) { "Pareamento cancelado" }

            val settings = AdvertiseSettings.Builder()
                .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
                .setConnectable(true)
                .build()
            val advData = AdvertiseData.Builder()
                .addServiceUuid(ParcelUuid(SERVICE_UUID))
                .setIncludeDeviceName(false)
                .setIncludeTxPowerLevel(false)
                .build()
            val includeName = adapter.name?.let(MuseBluetoothName::fits) == true
            val scanResponse = AdvertiseData.Builder()
                .setIncludeDeviceName(includeName)
                .addManufacturerData(PAIRED_FLAG_COMPANY_ID, byteArrayOf(0))
                .build()

            advertiser!!.startAdvertising(settings, advData, scanResponse, advertiseCallback)
            check(advertiseLatch.await(5, TimeUnit.SECONDS) && advertiseStatus == 0 && !closed) {
                "Falha ao anunciar BLE (código $advertiseStatus)"
            }
            opened = true
            Log.i(TAG, "Anunciando serviço Muse BLE (listed=$listed)")
        } catch (t: Throwable) {
            shutdown()
            throw t
        }
    }

    fun shutdown() {
        synchronized(this) {
            if (closed && gattServer == null && advertiser == null) return
            closed = true
            opened = false
        }
        advertiseLatch.countDown()
        serviceLatch.countDown()
        notifyLatch?.countDown()
        handler.removeCallbacksAndMessages(null)
        runCatching { advertiser?.stopAdvertising(advertiseCallback) }
        MuseBluetoothName.giveBack(appContext, this)
        runCatching { gattServer?.close() }
        gattServer = null
        advertiser = null
        txChar = null
        device = null
        mtuValue = DEFAULT_MTU
        notifying = false
        pendingWrites.clear()
        peers.clear()
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings) {
            advertiseStatus = 0
            advertiseLatch.countDown()
        }

        override fun onStartFailure(errorCode: Int) {
            advertiseStatus = errorCode
            advertiseLatch.countDown()
        }
    }

    private val serverCallback = object : BluetoothGattServerCallback() {
        override fun onServiceAdded(status: Int, service: BluetoothGattService) {
            serviceStatus = status
            serviceLatch.countDown()
        }

        override fun onConnectionStateChange(dev: BluetoothDevice, status: Int, newState: Int) {
            if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                peers.remove(dev.address)
                if (dev.address == device?.address) {
                    device = null
                    mtuValue = DEFAULT_MTU
                    notifying = false
                    pendingWrites.clear()
                    notifyLatch?.countDown()
                    listener?.onDisconnect()
                }
            }
        }

        private fun bind(dev: BluetoothDevice): Boolean = synchronized(pendingWrites) {
            if (!isOpen() || (device != null && device?.address != dev.address)) {
                false
            } else {
                device = dev
                mtuValue = peers[dev.address] ?: DEFAULT_MTU
                true
            }
        }

        override fun onCharacteristicWriteRequest(
            dev: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray,
        ) {
            val accepted = characteristic.uuid == RX_UUID && !preparedWrite && offset == 0 &&
                value.size in 1..512 && pendingWrites.size < 64 && bind(dev)
            if (responseNeeded) {
                gattServer?.sendResponse(
                    dev,
                    requestId,
                    if (accepted) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED,
                    offset,
                    null,
                )
            }
            if (!accepted) return
            val copy = value.copyOf()
            synchronized(pendingWrites) {
                val ctrl = listener
                if (ctrl == null) {
                    pendingWrites.add(copy)
                } else {
                    ctrl.onWrite(copy)
                }
            }
        }

        override fun onCharacteristicReadRequest(
            dev: BluetoothDevice,
            requestId: Int,
            offset: Int,
            characteristic: BluetoothGattCharacteristic,
        ) {
            gattServer?.sendResponse(dev, requestId, BluetoothGatt.GATT_READ_NOT_PERMITTED, offset, null)
        }

        override fun onDescriptorWriteRequest(
            dev: BluetoothDevice,
            requestId: Int,
            descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray,
        ) {
            val enabled = value.contentEquals(BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
            val disabled = value.contentEquals(BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE)
            val accepted = descriptor.uuid == CCCD_UUID && !preparedWrite && offset == 0 &&
                (enabled || disabled) && bind(dev)
            if (accepted) notifying = enabled
            if (responseNeeded) {
                gattServer?.sendResponse(
                    dev,
                    requestId,
                    if (accepted) BluetoothGatt.GATT_SUCCESS else BluetoothGatt.GATT_REQUEST_NOT_SUPPORTED,
                    offset,
                    null,
                )
            }
        }

        override fun onNotificationSent(dev: BluetoothDevice, status: Int) {
            if (dev.address != device?.address) return
            lastNotifyStatus = status
            notifyLatch?.countDown()
        }

        override fun onMtuChanged(dev: BluetoothDevice, mtu: Int) {
            val clamped = mtu.coerceIn(23, 517)
            if (peers.size < 32 || peers.containsKey(dev.address)) peers[dev.address] = clamped
            if (dev.address == device?.address) mtuValue = clamped
        }
    }
}
