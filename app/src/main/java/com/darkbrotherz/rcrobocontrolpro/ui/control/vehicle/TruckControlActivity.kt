package com.darkbrotherz.rcrobocontrolpro.ui.control.vehicle

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.core.protocol.HardwareProtocol
import com.darkbrotherz.rcrobocontrolpro.core.transport.BluetoothManager
import com.darkbrotherz.rcrobocontrolpro.ui.common.applySystemBarPaddingInsets
import com.darkbrotherz.rcrobocontrolpro.ui.control.robot.LiveHardwareControlActivity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Truck Controller Activity with consolidated Master Packet transmission,
 * touch safety-stop on pause, and API 35/36 edge-to-edge inset handling.
 */
class TruckControlActivity : AppCompatActivity() {

    private val colorActive = Color.parseColor("#17C3B2")
    private val colorNormal = Color.parseColor("#A0A5AA")

    private var driveState = "S"
    private var currentSpeed = 255
    private var steeringState = "C"
    private var isHeadlightOn = false
    private var isParkingLightOn = false
    private var isHornOn = false
    private var isTrailerUp = false
    private var isTrailerDown = false
    private var isDiffLocked = false

    @Volatile
    private var previousMasterPacket = ""

    private var isSignalLeftBlinking = false
    private var signalLeftJob: Job? = null

    private var isSignalRightBlinking = false
    private var signalRightJob: Job? = null

    private var btnBeamUp: CardView? = null
    private var btnBeamDown: CardView? = null

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_truck_control)

        findViewById<ViewGroup>(android.R.id.content).getChildAt(0)?.applySystemBarPaddingInsets()

        val projectIndex = intent.getIntExtra("PROJECT_INDEX", 0)
        val showServoLedButton = intent.getBooleanExtra("SHOW_SERVO_LED_BUTTON", false)

        val btnAuxControls = findViewById<CardView>(R.id.btnAuxControls)
        if (showServoLedButton) {
            btnAuxControls?.visibility = View.VISIBLE
            btnAuxControls?.setOnClickListener {
                val auxIntent = Intent(this, LiveHardwareControlActivity::class.java)
                auxIntent.putExtra("PROJECT_INDEX", projectIndex)
                startActivity(auxIntent)
            }
        } else {
            btnAuxControls?.visibility = View.GONE
        }

        findViewById<ImageView>(R.id.btnBack)?.setOnClickListener {
            finish()
        }

        val sliderSpeed = findViewById<SeekBar>(R.id.sliderSpeed)
        val txtSpeedValue = findViewById<TextView>(R.id.txtSpeedValue)

        sliderSpeed?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                currentSpeed = progress
                txtSpeedValue?.text = "SPEED: $currentSpeed"
                if (fromUser) {
                    updateAndSendMasterPacket()
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val btnHeadlights = findViewById<CardView>(R.id.btnHeadlights)
        btnHeadlights?.setOnClickListener {
            isHeadlightOn = !isHeadlightOn
            btnHeadlights.setCardBackgroundColor(if (isHeadlightOn) Color.WHITE else colorNormal)
            updateAndSendMasterPacket()
        }

        val btnParkingLight = findViewById<CardView>(R.id.btnParkingBrake)
        btnParkingLight?.setOnClickListener {
            isParkingLightOn = !isParkingLightOn
            btnParkingLight.setCardBackgroundColor(if (isParkingLightOn) Color.WHITE else colorNormal)
            updateAndSendMasterPacket()
        }

        val btnHorn = findViewById<CardView>(R.id.btnHorn)
        btnHorn?.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    btnHorn.setCardBackgroundColor(colorActive)
                    btnHorn.scaleX = 0.95f
                    btnHorn.scaleY = 0.95f
                    isHornOn = true
                    updateAndSendMasterPacket()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    btnHorn.setCardBackgroundColor(colorNormal)
                    btnHorn.scaleX = 1.0f
                    btnHorn.scaleY = 1.0f
                    isHornOn = false
                    updateAndSendMasterPacket()
                    true
                }
                else -> false
            }
        }

        val btnDumpUp = findViewById<CardView>(R.id.btnDumpUp)
        btnDumpUp?.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    btnDumpUp.setCardBackgroundColor(colorActive)
                    btnDumpUp.scaleX = 0.93f
                    btnDumpUp.scaleY = 0.93f
                    isTrailerUp = true
                    updateAndSendMasterPacket()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    btnDumpUp.setCardBackgroundColor(colorNormal)
                    btnDumpUp.scaleX = 1.0f
                    btnDumpUp.scaleY = 1.0f
                    isTrailerUp = false
                    updateAndSendMasterPacket()
                    true
                }
                else -> false
            }
        }

        val btnDumpDown = findViewById<CardView>(R.id.btnDumpDown)
        btnDumpDown?.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    btnDumpDown.setCardBackgroundColor(colorActive)
                    btnDumpDown.scaleX = 0.93f
                    btnDumpDown.scaleY = 0.93f
                    isTrailerDown = true
                    updateAndSendMasterPacket()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    btnDumpDown.setCardBackgroundColor(colorNormal)
                    btnDumpDown.scaleX = 1.0f
                    btnDumpDown.scaleY = 1.0f
                    isTrailerDown = false
                    updateAndSendMasterPacket()
                    true
                }
                else -> false
            }
        }

        val btnDiffLock = findViewById<CardView>(R.id.btnDiffLock)
        btnDiffLock?.setOnClickListener {
            isDiffLocked = !isDiffLocked
            btnDiffLock.setCardBackgroundColor(if (isDiffLocked) Color.WHITE else colorNormal)
            updateAndSendMasterPacket()
        }

        val btnForward = findViewById<View>(R.id.btnForward)
        btnForward?.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.alpha = 0.5f
                    v.scaleX = 0.90f
                    v.scaleY = 0.90f
                    driveState = "F"
                    updateAndSendMasterPacket()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 1.0f
                    v.scaleX = 1.0f
                    v.scaleY = 1.0f
                    driveState = "S"
                    updateAndSendMasterPacket()
                    true
                }
                else -> false
            }
        }

        val btnBackward = findViewById<View>(R.id.btnBackward)
        btnBackward?.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.alpha = 0.5f
                    v.scaleX = 0.90f
                    v.scaleY = 0.90f
                    driveState = "B"
                    updateAndSendMasterPacket()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 1.0f
                    v.scaleX = 1.0f
                    v.scaleY = 1.0f
                    driveState = "S"
                    updateAndSendMasterPacket()
                    true
                }
                else -> false
            }
        }

        val btnSteerLeft = findViewById<View>(R.id.btnSteerLeft)
        btnSteerLeft?.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.alpha = 0.5f
                    v.scaleX = 0.90f
                    v.scaleY = 0.90f
                    steeringState = "L"
                    updateAndSendMasterPacket()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 1.0f
                    v.scaleX = 1.0f
                    v.scaleY = 1.0f
                    steeringState = "C"
                    updateAndSendMasterPacket()
                    true
                }
                else -> false
            }
        }

        val btnSteerRight = findViewById<View>(R.id.btnSteerRight)
        btnSteerRight?.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.alpha = 0.5f
                    v.scaleX = 0.90f
                    v.scaleY = 0.90f
                    steeringState = "R"
                    updateAndSendMasterPacket()
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 1.0f
                    v.scaleX = 1.0f
                    v.scaleY = 1.0f
                    steeringState = "C"
                    updateAndSendMasterPacket()
                    true
                }
                else -> false
            }
        }

        btnBeamUp = findViewById(R.id.btnBeamUp)
        btnBeamUp?.setOnClickListener { card ->
            toggleLeftSignal(card as CardView)
        }

        btnBeamDown = findViewById(R.id.btnBeamDown)
        btnBeamDown?.setOnClickListener { card ->
            toggleRightSignal(card as CardView)
        }
    }

    override fun onPause() {
        super.onPause()
        // Safety stop if activity is backgrounded/interrupted while a button is held
        driveState = "S"
        steeringState = "C"
        isHornOn = false
        isTrailerUp = false
        isTrailerDown = false
        updateAndSendMasterPacket()
        stopSignals()
    }

    private fun updateAndSendMasterPacket() {
        val currentPacket = HardwareProtocol.truckMasterPacket(
            drive = driveState,
            speed = currentSpeed,
            steering = steeringState,
            headlightOn = isHeadlightOn,
            parkingOn = isParkingLightOn,
            hornOn = isHornOn,
            trailerUpOn = isTrailerUp,
            trailerDownOn = isTrailerDown,
            diffLockOn = isDiffLocked
        )

        if (currentPacket != previousMasterPacket) {
            previousMasterPacket = currentPacket
            BluetoothManager.sendData(currentPacket)
        }
    }

    private fun toggleLeftSignal(btn: CardView) {
        isSignalLeftBlinking = !isSignalLeftBlinking
        if (isSignalLeftBlinking) {
            signalLeftJob?.cancel()
            signalLeftJob = lifecycleScope.launch {
                while (isSignalLeftBlinking) {
                    btn.setCardBackgroundColor(colorActive)
                    BluetoothManager.sendData(HardwareProtocol.signalPacket("LEFT", true))
                    delay(500)
                    btn.setCardBackgroundColor(colorNormal)
                    BluetoothManager.sendData(HardwareProtocol.signalPacket("LEFT", false))
                    delay(500)
                }
            }
        } else {
            signalLeftJob?.cancel()
            btn.setCardBackgroundColor(colorNormal)
            BluetoothManager.sendData(HardwareProtocol.signalPacket("LEFT", false))
        }
    }

    private fun toggleRightSignal(btn: CardView) {
        isSignalRightBlinking = !isSignalRightBlinking
        if (isSignalRightBlinking) {
            signalRightJob?.cancel()
            signalRightJob = lifecycleScope.launch {
                while (isSignalRightBlinking) {
                    btn.setCardBackgroundColor(colorActive)
                    BluetoothManager.sendData(HardwareProtocol.signalPacket("RIGHT", true))
                    delay(500)
                    btn.setCardBackgroundColor(colorNormal)
                    BluetoothManager.sendData(HardwareProtocol.signalPacket("RIGHT", false))
                    delay(500)
                }
            }
        } else {
            signalRightJob?.cancel()
            btn.setCardBackgroundColor(colorNormal)
            BluetoothManager.sendData(HardwareProtocol.signalPacket("RIGHT", false))
        }
    }

    private fun stopSignals() {
        if (isSignalLeftBlinking) {
            isSignalLeftBlinking = false
            signalLeftJob?.cancel()
            btnBeamUp?.setCardBackgroundColor(colorNormal)
            BluetoothManager.sendData(HardwareProtocol.signalPacket("LEFT", false))
        }
        if (isSignalRightBlinking) {
            isSignalRightBlinking = false
            signalRightJob?.cancel()
            btnBeamDown?.setCardBackgroundColor(colorNormal)
            BluetoothManager.sendData(HardwareProtocol.signalPacket("RIGHT", false))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        signalLeftJob?.cancel()
        signalRightJob?.cancel()
    }
}
