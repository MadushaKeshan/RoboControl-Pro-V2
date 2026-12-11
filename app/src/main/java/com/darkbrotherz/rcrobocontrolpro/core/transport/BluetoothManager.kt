package com.darkbrotherz.rcrobocontrolpro.core.transport

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager as AndroidBluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.hardware.usb.UsbManager
import com.darkbrotherz.rcrobocontrolpro.core.permissions.PermissionHelper
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID

enum class ConnectionType {
    BLUETOOTH,
    WIFI,
    USB
}

/**
 * Thread-safe hardware transport singleton supporting Bluetooth Classic (RFCOMM SPP),
 * Wi-Fi TCP Sockets, and USB OTG Serial (CH340, FTDI, CP2102, CDC/ACM).
 */
object BluetoothManager {

    private val myUUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    private val transportScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val writeChannel = Channel<String>(
        capacity = 128,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    @Volatile
    var activeConnectionType: ConnectionType = ConnectionType.BLUETOOTH
        private set

    @Volatile
    var isConnected: Boolean = false
        private set

    @Volatile
    var connectedDeviceLabel: String = ""
        private set

    @Volatile
    private var bluetoothSocket: BluetoothSocket? = null

    @Volatile
    private var wifiSocket: Socket? = null

    @Volatile
    private var wifiOutputStream: OutputStream? = null

    @Volatile
    private var wifiInputStream: InputStream? = null

    @Volatile
    private var usbSerialPort: UsbSerialPort? = null

    private var serverJob: Job? = null
    private var readerJob: Job? = null

    @Volatile
    var onDataReceived: ((String) -> Unit)? = null

    @Volatile
    var onConnectionStateChanged: ((connected: Boolean, label: String) -> Unit)? = null

    init {
        transportScope.launch {
            for (packet in writeChannel) {
                writeBlocking(packet)
            }
        }
    }

    /**
     * Enqueues outgoing data asynchronously so UI/touch threads never block on I/O.
     */
    fun sendData(data: String) {
        if (!isConnected) return
        writeChannel.trySend(data)
    }

    private fun writeBlocking(data: String) {
        try {
            val bytes = data.toByteArray()
            when (activeConnectionType) {
                ConnectionType.BLUETOOTH -> {
                    val out = bluetoothSocket?.outputStream ?: return
                    out.write(bytes)
                    out.flush()
                }
                ConnectionType.WIFI -> {
                    val out = wifiOutputStream ?: return
                    out.write(bytes)
                    out.flush()
                }
                ConnectionType.USB -> {
                    usbSerialPort?.write(bytes, 1000)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
            handleUnexpectedDisconnect("Write failed: ${e.message}")
        }
    }

    /**
     * Connect via Wi-Fi TCP Socket (ESP8266 / ESP32 / NodeMCU / Hotspot).
     */
    fun connectViaWifi(ip: String, port: Int, onResult: (Boolean, String) -> Unit) {
        transportScope.launch {
            try {
                closeAll(notify = false)
                val socket = Socket()
                socket.connect(InetSocketAddress(ip, port), 4000)
                wifiSocket = socket
                wifiOutputStream = socket.getOutputStream()
                wifiInputStream = socket.getInputStream()
                activeConnectionType = ConnectionType.WIFI
                val label = "Wi-Fi ($ip:$port)"
                connectedDeviceLabel = label
                isConnected = true

                startWifiReader()
                notifyConnectionState(true, label)

                withContext(Dispatchers.Main) {
                    onResult(true, "Connected via Wi-Fi to $ip:$port")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                closeAll(notify = false)
                withContext(Dispatchers.Main) {
                    onResult(false, "Wi-Fi Connection Failed: ${e.message}")
                }
            }
        }
    }

    private fun startWifiReader() {
        readerJob?.cancel()
        readerJob = transportScope.launch {
            val buffer = ByteArray(1024)
            try {
                val inputStream = wifiInputStream ?: return@launch
                while (isActive && wifiSocket?.isConnected == true) {
                    val bytes = inputStream.read(buffer)
                    if (bytes == -1) {
                        handleUnexpectedDisconnect("Wi-Fi remote closed connection")
                        break
                    }
                    if (bytes > 0) {
                        val incomingText = String(buffer, 0, bytes)
                        withContext(Dispatchers.Main) {
                            onDataReceived?.invoke(incomingText)
                        }
                    }
                }
            } catch (e: IOException) {
                if (isActive) {
                    handleUnexpectedDisconnect("Wi-Fi disconnected")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Checks, requests permission if needed (using explicit-package PendingIntent),
     * opens USB serial port at 9600 baud (8N1), and starts background reader.
     */
    fun connectViaUsb(context: Context, onResult: (Boolean, String) -> Unit) {
        try {
            val appContext = context.applicationContext
            val usbManager = appContext.getSystemService(Context.USB_SERVICE) as UsbManager
            val availableDrivers = UsbSerialProber.getDefaultProber().findAllDrivers(usbManager)

            if (availableDrivers.isEmpty()) {
                val deviceList = usbManager.deviceList
                if (deviceList.isEmpty()) {
                    onResult(false, "USB OTG Device Not Found!\n(Please turn ON 'OTG Connection' in Phone Settings)")
                } else {
                    onResult(false, "USB Device Found but No Matching Serial Driver (CH340/FTDI/CP2102/CDC)")
                }
                return
            }

            val driver = availableDrivers[0]
            val device = driver.device

            if (!usbManager.hasPermission(device)) {
                val permissionIntent = PermissionHelper.createUsbPermissionIntent(appContext)
                usbManager.requestPermission(device, permissionIntent)
                onResult(false, "Requesting USB Permission for ${device.deviceName}...")
                return
            }

            val connection = usbManager.openDevice(device)
            if (connection == null) {
                onResult(false, "Failed to open USB Device Connection (usbManager.openDevice returned null)")
                return
            }

            closeAll(notify = false)
            val port = driver.ports[0]
            port.open(connection)
            port.setParameters(9600, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            port.dtr = true
            port.rts = true

            usbSerialPort = port
            activeConnectionType = ConnectionType.USB
            val label = "USB (${device.productName ?: device.deviceName})"
            connectedDeviceLabel = label
            isConnected = true

            startUsbReader()
            notifyConnectionState(true, label)

            onResult(true, "USB Connected & Port Opened at 9600 Baud: ${device.productName ?: device.deviceName}")
        } catch (e: Exception) {
            e.printStackTrace()
            closeAll(notify = false)
            onResult(false, "USB Serial Connection Error: ${e.message}")
        }
    }

    private fun startUsbReader() {
        readerJob?.cancel()
        readerJob = transportScope.launch {
            val buffer = ByteArray(1024)
            try {
                val port = usbSerialPort ?: return@launch
                while (isActive && activeConnectionType == ConnectionType.USB && isConnected) {
                    val bytes = port.read(buffer, 1000)
                    if (bytes > 0) {
                        val incomingText = String(buffer, 0, bytes)
                        withContext(Dispatchers.Main) {
                            onDataReceived?.invoke(incomingText)
                        }
                    }
                }
            } catch (e: IOException) {
                if (isActive) {
                    handleUnexpectedDisconnect("USB device disconnected")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Continuous background InputStream reader for receiving live Bluetooth inputs.
     */
    fun startReader() {
        readerJob?.cancel()
        readerJob = transportScope.launch {
            val socket = bluetoothSocket ?: return@launch
            val buffer = ByteArray(1024)

            try {
                val inputStream = socket.inputStream
                while (isActive && socket.isConnected) {
                    val bytes = inputStream.read(buffer)
                    if (bytes == -1) {
                        handleUnexpectedDisconnect("Bluetooth remote closed connection")
                        break
                    }
                    if (bytes > 0) {
                        val incomingText = String(buffer, 0, bytes)
                        withContext(Dispatchers.Main) {
                            onDataReceived?.invoke(incomingText)
                        }
                    }
                }
            } catch (e: IOException) {
                if (isActive) {
                    handleUnexpectedDisconnect("Bluetooth disconnected")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Robust Bluetooth client connection with Insecure & Reflection fallbacks.
     */
    @SuppressLint("MissingPermission")
    suspend fun connectToDevice(context: Context, device: BluetoothDevice): Boolean =
        withContext(Dispatchers.IO) {
            if (!PermissionHelper.hasBluetoothConnectPermission(context)) {
                return@withContext false
            }
            closeAll(notify = false)

            // Attempt 1: Standard Secure Socket
            var socket: BluetoothSocket? = null
            try {
                socket = device.createRfcommSocketToServiceRecord(myUUID)
                socket.connect()
                return@withContext onBluetoothSocketConnected(socket, device)
            } catch (e1: Exception) {
                e1.printStackTrace()
                closeQuietly(socket)
            }

            // Attempt 2: Insecure Socket
            socket = null
            try {
                socket = device.createInsecureRfcommSocketToServiceRecord(myUUID)
                socket.connect()
                return@withContext onBluetoothSocketConnected(socket, device)
            } catch (e2: Exception) {
                e2.printStackTrace()
                closeQuietly(socket)
            }

            // Attempt 3: Reflection Fallback on RFCOMM Port 1
            socket = null
            try {
                val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
                socket = method.invoke(device, 1) as BluetoothSocket
                socket.connect()
                return@withContext onBluetoothSocketConnected(socket, device)
            } catch (e3: Exception) {
                e3.printStackTrace()
                closeQuietly(socket)
            }

            false
        }

    @SuppressLint("MissingPermission")
    private fun onBluetoothSocketConnected(socket: BluetoothSocket, device: BluetoothDevice): Boolean {
        bluetoothSocket = socket
        activeConnectionType = ConnectionType.BLUETOOTH
        val label = device.name ?: device.address ?: "Bluetooth"
        connectedDeviceLabel = label
        isConnected = true
        startReader()
        notifyConnectionState(true, label)
        return true
    }

    /**
     * Background Server listener so Phone B can accept incoming connections from Phone A.
     */
    @SuppressLint("MissingPermission")
    fun startServerListener(context: Context, onConnected: (String) -> Unit) {
        val appContext = context.applicationContext
        if (!PermissionHelper.hasBluetoothConnectPermission(appContext)) return

        serverJob?.cancel()
        serverJob = transportScope.launch {
            var serverSocket: BluetoothServerSocket? = null
            try {
                val btService = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? AndroidBluetoothManager
                val adapter: BluetoothAdapter = btService?.adapter ?: return@launch
                if (!adapter.isEnabled) return@launch

                serverSocket = adapter.listenUsingInsecureRfcommWithServiceRecord("RoboControl", myUUID)
                val socket = serverSocket.accept()
                if (socket != null) {
                    closeAll(notify = false)
                    bluetoothSocket = socket
                    activeConnectionType = ConnectionType.BLUETOOTH
                    val label = socket.remoteDevice?.name ?: "Remote Phone"
                    connectedDeviceLabel = label
                    isConnected = true
                    startReader()
                    notifyConnectionState(true, label)
                    withContext(Dispatchers.Main) {
                        onConnected(label)
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                try {
                    serverSocket?.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun disconnect() {
        closeAll(notify = true)
    }

    fun closeAll(notify: Boolean = true) {
        val wasConnected = isConnected
        readerJob?.cancel()
        readerJob = null
        try {
            bluetoothSocket?.close()
        } catch (_: Exception) {
        }
        bluetoothSocket = null

        try {
            wifiOutputStream?.close()
        } catch (_: Exception) {
        }
        wifiOutputStream = null

        try {
            wifiInputStream?.close()
        } catch (_: Exception) {
        }
        wifiInputStream = null

        try {
            wifiSocket?.close()
        } catch (_: Exception) {
        }
        wifiSocket = null

        try {
            usbSerialPort?.close()
        } catch (_: Exception) {
        }
        usbSerialPort = null

        isConnected = false
        connectedDeviceLabel = ""

        if (notify && wasConnected) {
            notifyConnectionState(false, "")
        }
    }

    private fun handleUnexpectedDisconnect(reason: String) {
        if (!isConnected) return
        closeAll(notify = false)
        notifyConnectionState(false, reason)
    }

    private fun notifyConnectionState(connected: Boolean, label: String) {
        transportScope.launch(Dispatchers.Main) {
            onConnectionStateChanged?.invoke(connected, label)
        }
    }

    private fun closeQuietly(socket: BluetoothSocket?) {
        try {
            socket?.close()
        } catch (_: Exception) {
        }
    }
}
