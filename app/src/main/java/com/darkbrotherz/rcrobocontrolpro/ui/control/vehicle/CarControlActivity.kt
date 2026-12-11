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

class CarControlActivity : AppCompatActivity() {

    private val colorActive = Color.parseColor("#17C3B2")
    private val colorNormal = Color.parseColor("#A0A5AA")

    private var isParkingLightOn = false
    private var isHeadlightOn = false
    private var isDiffLocked = false
    private var currentSpeed = 255

    private var isSignalLeftBlinking = false
    private var signalLeftJob: Job? = null

    private var isSignalRightBlinking = false
    private var signalRightJob: Job? = null

    private var btnBeamUp: CardView? = null
    private var btnBeamDown: CardView? = null

    @SuppressLint("ClickableViewAccessibility", "SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_car_control)

        findViewById<ViewGroup>(android.R.id.content).getChildAt(0)?.applySystemBarPaddingInsets()

        val projectIndex = intent.getIntExtra("PROJECT_INDEX", 0)
        val showServoLedButton = intent.getBooleanExtra("SHOW_SERVO_LED_BUTTON", false)

        findViewById<ImageView>(R.id.btnBack)?.setOnClickListener {
            finish()
        }

        val btnAuxControls = findViewById<CardView>(R.id.btnAuxControls)
        val btnDiffLock = findViewById<CardView>(R.id.btnDiffLock)
        val btnDumpUp = findViewById<CardView>(R.id.btnDumpUp)
        val btnDumpDown = findViewById<CardView>(R.id.btnDumpDown)

        if (showServoLedButton) {
            btnAuxControls?.visibility = View.VISIBLE
            btnDiffLock?.visibility = View.VISIBLE
            btnDumpUp?.visibility = View.VISIBLE
            btnDumpDown?.visibility = View.VISIBLE

            btnAuxControls?.setOnClickListener {
                val auxIntent = Intent(this, LiveHardwareControlActivity::class.java)
                auxIntent.putExtra("PROJECT_INDEX", projectIndex)
                startActivity(auxIntent)
            }
        } else {
            btnAuxControls?.visibility = View.GONE
            btnDiffLock?.visibility = View.INVISIBLE
            btnDumpUp?.visibility = View.INVISIBLE
            btnDumpDown?.visibility = View.INVISIBLE
        }

        val sliderSpeed = findViewById<SeekBar>(R.id.sliderSpeed)
        val txtSpeedValue = findViewById<TextView>(R.id.txtSpeedValue)

        sliderSpeed?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                currentSpeed = progress
                txtSpeedValue?.text = "SPEED: $currentSpeed"
                if (fromUser) {
                    BluetoothManager.sendData(HardwareProtocol.carSpeedPacket(currentSpeed))
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        val btnParkingLight = findViewById<CardView>(R.id.btnParkingBrake)
        btnParkingLight?.setOnClickListener {
            isParkingLightOn = !isParkingLightOn
            btnParkingLight.setCardBackgroundColor(if (isParkingLightOn) colorActive else colorNormal)
            BluetoothManager.sendData(
                HardwareProtocol.carStatePacket("PARKING", if (isParkingLightOn) "ON" else "OFF")
            )
        }

        val btnHeadlights = findViewById<CardView>(R.id.btnHeadlights)
        btnHeadlights?.setOnClickListener {
            isHeadlightOn = !isHeadlightOn
            btnHeadlights.setCardBackgroundColor(if (isHeadlightOn) colorActive else colorNormal)
            BluetoothManager.sendData(
                HardwareProtocol.carStatePacket("HEADLIGHT", if (isHeadlightOn) "ON" else "OFF")
            )
        }

        val btnHorn = findViewById<CardView>(R.id.btnHorn)
        btnHorn?.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    btnHorn.setCardBackgroundColor(colorActive)
                    btnHorn.scaleX = 0.95f
                    btnHorn.scaleY = 0.95f
                    BluetoothManager.sendData(HardwareProtocol.carStatePacket("HORN", "ON"))
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    btnHorn.setCardBackgroundColor(colorNormal)
                    btnHorn.scaleX = 1.0f
                    btnHorn.scaleY = 1.0f
                    BluetoothManager.sendData(HardwareProtocol.carStatePacket("HORN", "OFF"))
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

        setupHoldCardButton(
            btnDumpUp,
            HardwareProtocol.carStatePacket("DUMP", "UP"),
            HardwareProtocol.carStatePacket("DUMP", "STOP")
        )
        setupHoldCardButton(
            btnDumpDown,
            HardwareProtocol.carStatePacket("DUMP", "DOWN"),
            HardwareProtocol.carStatePacket("DUMP", "STOP")
        )

        btnDiffLock?.setOnClickListener {
            isDiffLocked = !isDiffLocked
            btnDiffLock.setCardBackgroundColor(if (isDiffLocked) Color.WHITE else colorNormal)
            BluetoothManager.sendData(
                HardwareProtocol.carStatePacket("DIFF", if (isDiffLocked) "LOCK" else "UNLOCK")
            )
        }

        setupTouchButton(
            R.id.btnForward,
            { HardwareProtocol.carDrivePacket("FORWARD", currentSpeed) },
            HardwareProtocol.carDriveStopPacket()
        )
        setupTouchButton(
            R.id.btnBackward,
            { HardwareProtocol.carDrivePacket("BACKWARD", currentSpeed) },
            HardwareProtocol.carDriveStopPacket()
        )
        setupTouchButton(
            R.id.btnSteerLeft,
            { HardwareProtocol.carSteerPacket("LEFT", currentSpeed) },
            HardwareProtocol.carSteerCenterPacket()
        )
        setupTouchButton(
            R.id.btnSteerRight,
            { HardwareProtocol.carSteerPacket("RIGHT", currentSpeed) },
            HardwareProtocol.carSteerCenterPacket()
        )
    }

    override fun onPause() {
        super.onPause()
        // Safety stop if activity is interrupted while holding drive/steer/horn/dump
        BluetoothManager.sendData(HardwareProtocol.carDriveStopPacket())
        BluetoothManager.sendData(HardwareProtocol.carSteerCenterPacket())
        BluetoothManager.sendData(HardwareProtocol.carStatePacket("HORN", "OFF"))
        BluetoothManager.sendData(HardwareProtocol.carStatePacket("DUMP", "STOP"))
        stopSignals()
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

    @SuppressLint("ClickableViewAccessibility")
    private fun setupHoldCardButton(card: CardView?, pressCmd: String, releaseCmd: String) {
        card?.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    card.setCardBackgroundColor(colorActive)
                    card.scaleX = 0.93f
                    card.scaleY = 0.93f
                    BluetoothManager.sendData(pressCmd)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    card.setCardBackgroundColor(colorNormal)
                    card.scaleX = 1.0f
                    card.scaleY = 1.0f
                    BluetoothManager.sendData(releaseCmd)
                    true
                }
                else -> false
            }
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTouchButton(viewId: Int, pressCmdProvider: () -> String, releaseCmd: String) {
        val view = findViewById<View>(viewId) ?: return
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.alpha = 0.5f
                    v.scaleX = 0.90f
                    v.scaleY = 0.90f
                    BluetoothManager.sendData(pressCmdProvider())
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = 1.0f
                    v.scaleX = 1.0f
                    v.scaleY = 1.0f
                    BluetoothManager.sendData(releaseCmd)
                    true
                }
                else -> false
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        signalLeftJob?.cancel()
        signalRightJob?.cancel()
    }
}
