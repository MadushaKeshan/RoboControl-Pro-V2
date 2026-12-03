package com.darkbrotherz.rcrobocontrolpro

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.hardware.usb.UsbManager
import com.hoho.android.usbserial.driver.UsbSerialPort
import com.hoho.android.usbserial.driver.UsbSerialProber
import kotlinx.coroutines.*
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

object BluetoothManager {
    var activeConnectionType: ConnectionType = ConnectionType.BLUETOOTH
    var bluetoothSocket: BluetoothSocket? = null
    val myUUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    // Wi-Fi TCP Socket Streams
    var wifiSocket: Socket? = null
    var wifiOutputStream: OutputStream? = null
    var wifiInputStream: InputStream? = null

    // USB Serial Hardware Port
    var usbSerialPort: UsbSerialPort? = null
    var isConnected: Boolean = false

    private var serverJob: Job? = null
    private var readerJob: Job? = null

    var onDataReceived: ((String) -> Unit)? = null

    /**
     * Point 2: Write Data Call Verification
     * Sends raw bytes directly to USB Serial Endpoint (port.write), Wi-Fi, or Bluetooth.
     */
    fun sendData(data: String) {
        try {
            when (activeConnectionType) {
                ConnectionType.BLUETOOTH -> {
                    val outputStream: OutputStream? = bluetoothSocket?.outputStream
                    outputStream?.write(data.toByteArray())
                    outputStream?.flush()
                }
                ConnectionType.WIFI -> {
                    wifiOutputStream?.write(data.toByteArray())
                    wifiOutputStream?.flush()
                }
                ConnectionType.USB -> {
                    // Direct hardware write to USB endpoint with 1000ms timeout
                    usbSerialPort?.write(data.toByteArray(), 1000)
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    /**
     * Connect via Wi-Fi TCP Socket (ESP8266 / ESP32 / NodeMCU / Wi-Fi Hotspot)
     */
    fun connectViaWifi(ip: String, port: Int, scope: CoroutineScope, onResult: (Boolean, String) -> Unit) {
        scope.launch(Dispatchers.IO) {
            try {
                closeAll()
                val socket = Socket()
                socket.connect(InetSocketAddress(ip, port), 4000)
                wifiSocket = socket
                wifiOutputStream = socket.getOutputStream()
                wifiInputStream = socket.getInputStream()
                activeConnectionType = ConnectionType.WIFI
                isConnected = true

                startWifiReader(scope)

                withContext(Dispatchers.Main) {
                    onResult(true, "Connected via Wi-Fi to $ip:$port")
                }
            } catch (e: Exception) {
                e.printStackTrace()
                withContext(Dispatchers.Main) {
                    onResult(false, "Wi-Fi Connection Failed: ${e.message}")
                }
            }
        }
    }

    private fun startWifiReader(scope: CoroutineScope) {
        readerJob?.cancel()
        readerJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(1024)
            try {
                val inputStream = wifiInputStream ?: return@launch
                while (isActive && wifiSocket?.isConnected == true) {
                    val bytes = inputStream.read(buffer)
                    if (bytes > 0) {
                        val incomingText = String(buffer, 0, bytes)
                        withContext(Dispatchers.Main) {
                            onDataReceived?.invoke(incomingText)
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Point 1 & Point 3: Check, Open Port & Set Baud Rate 9600 for USB Serial Drivers (CH340, FTDI, CP2102, CDC/ACM Arduino)
     */
    fun connectViaUsb(context: Context, scope: CoroutineScope, onResult: (Boolean, String) -> Unit) {
        try {
            val usbManager = context.getSystemService(Context.USB_SERVICE) as UsbManager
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
                val flags = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                    android.app.PendingIntent.FLAG_MUTABLE
                } else {
                    0
                }
                val permissionIntent = android.app.PendingIntent.getBroadcast(
                    context, 0, android.content.Intent("com.darkbrotherz.rcrobocontrolpro.USB_PERMISSION"), flags
                )
                usbManager.requestPermission(device, permissionIntent)
                onResult(true, "Requesting USB Permission for ${device.deviceName}...")
                return
            }

            val connection = usbManager.openDevice(device)
            if (connection == null) {
                onResult(false, "Failed to open USB Device Connection (usbManager.openDevice returned null)")
                return
            }

            val port = driver.ports[0]
            port.open(connection)

            // Point 1 & 3: Configure 9600 Baud Rate, 8 Data Bits, 1 Stop Bit, No Parity
            port.setParameters(9600, 8, UsbSerialPort.STOPBITS_1, UsbSerialPort.PARITY_NONE)
            port.dtr = true
            port.rts = true

            usbSerialPort = port
            activeConnectionType = ConnectionType.USB
            isConnected = true

            startUsbReader(scope)

            onResult(true, "USB Connected & Port Opened at 9600 Baud: ${device.productName ?: device.deviceName}")
        } catch (e: Exception) {
            e.printStackTrace()
            onResult(false, "USB Serial Connection Error: ${e.message}")
        }
    }

    private fun startUsbReader(scope: CoroutineScope) {
        readerJob?.cancel()
        readerJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(1024)
            try {
                val port = usbSerialPort ?: return@launch
                while (isActive && activeConnectionType == ConnectionType.USB) {
                    val bytes = port.read(buffer, 1000)
                    if (bytes > 0) {
                        val incomingText = String(buffer, 0, bytes)
                        withContext(Dispatchers.Main) {
                            onDataReceived?.invoke(incomingText)
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Continuous background InputStream reader for receiving live Bluetooth inputs.
     */
    fun startReader(scope: CoroutineScope) {
        readerJob?.cancel()
        readerJob = scope.launch(Dispatchers.IO) {
            val socket = bluetoothSocket ?: return@launch
            val buffer = ByteArray(1024)

            try {
                val inputStream = socket.inputStream
                while (isActive && socket.isConnected) {
                    val bytes = inputStream.read(buffer)
                    if (bytes > 0) {
                        val incomingText = String(buffer, 0, bytes)
                        withContext(Dispatchers.Main) {
                            onDataReceived?.invoke(incomingText)
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    /**
     * Robust client connection with Insecure & Reflection fallbacks.
     */
    @SuppressLint("MissingPermission")
    fun connectToDevice(device: BluetoothDevice): Boolean {
        var socket: BluetoothSocket? = null

        // Attempt 1: Standard Secure Socket
        try {
            closeAll()
            socket = device.createRfcommSocketToServiceRecord(myUUID)
            socket.connect()
            bluetoothSocket = socket
            activeConnectionType = ConnectionType.BLUETOOTH
            isConnected = true
            return true
        } catch (e1: Exception) {
            e1.printStackTrace()
        }

        // Attempt 2: Insecure Socket
        try {
            socket = device.createInsecureRfcommSocketToServiceRecord(myUUID)
            socket.connect()
            bluetoothSocket = socket
            activeConnectionType = ConnectionType.BLUETOOTH
            isConnected = true
            return true
        } catch (e2: Exception) {
            e2.printStackTrace()
        }

        // Attempt 3: Reflection Fallback on RFCOMM Port 1
        try {
            val method = device.javaClass.getMethod("createRfcommSocket", Int::class.javaPrimitiveType)
            socket = method.invoke(device, 1) as BluetoothSocket
            socket.connect()
            bluetoothSocket = socket
            activeConnectionType = ConnectionType.BLUETOOTH
            isConnected = true
            return true
        } catch (e3: Exception) {
            e3.printStackTrace()
        }

        return false
    }

    /**
     * Background Server listener so Phone B can accept incoming connections from Phone A.
     */
    @SuppressLint("MissingPermission")
    fun startServerListener(scope: CoroutineScope, onConnected: (String) -> Unit) {
        serverJob?.cancel()
        serverJob = scope.launch(Dispatchers.IO) {
            var serverSocket: BluetoothServerSocket? = null
            try {
                val adapter = BluetoothAdapter.getDefaultAdapter() ?: return@launch
                serverSocket = adapter.listenUsingInsecureRfcommWithServiceRecord("RoboControl", myUUID)
                val socket = serverSocket.accept()
                if (socket != null) {
                    bluetoothSocket = socket
                    activeConnectionType = ConnectionType.BLUETOOTH
                    isConnected = true
                    withContext(Dispatchers.Main) {
                        onConnected(socket.remoteDevice.name ?: "Remote Phone")
                    }
                    startReader(scope)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                try {
                    serverSocket?.close()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    fun closeAll() {
        try {
            bluetoothSocket?.close()
            wifiSocket?.close()
            wifiOutputStream?.close()
            wifiInputStream?.close()
            usbSerialPort?.close()
            usbSerialPort = null
            isConnected = false
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
