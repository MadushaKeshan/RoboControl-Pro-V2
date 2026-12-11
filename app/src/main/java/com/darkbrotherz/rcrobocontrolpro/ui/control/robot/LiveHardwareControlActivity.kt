package com.darkbrotherz.rcrobocontrolpro.ui.control.robot

import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RelativeLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.cardview.widget.CardView
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.core.protocol.HardwareProtocol
import com.darkbrotherz.rcrobocontrolpro.core.storage.ProjectStorageRepository
import com.darkbrotherz.rcrobocontrolpro.core.transport.BluetoothManager
import com.darkbrotherz.rcrobocontrolpro.data.model.HardwareModuleType
import com.darkbrotherz.rcrobocontrolpro.ui.common.applySystemBarPaddingInsets

class LiveHardwareControlActivity : AppCompatActivity() {

    private lateinit var storage: ProjectStorageRepository
    private var projectIndex: Int = 0

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContentView(R.layout.activity_live_hardware_control)

        findViewById<ViewGroup>(android.R.id.content).getChildAt(0)?.applySystemBarPaddingInsets()

        storage = ProjectStorageRepository(this)
        projectIndex = intent.getIntExtra("PROJECT_INDEX", 0)

        findViewById<ImageView>(R.id.btnBack)?.setOnClickListener {
            finish()
        }

        loadAndBuildControls(projectIndex)
    }

    @SuppressLint("SetTextI18n")
    private fun loadAndBuildControls(projectIndex: Int) {
        val projects = storage.loadRobotProjects()
        if (projectIndex !in projects.indices) return
        val project = projects[projectIndex]
        storage.ensureModuleDefaults(project)

        val vertCount = project.verticalServoCount.coerceIn(0, HardwareProtocol.MAX_SERVOS_PER_AXIS)
        val horizCount = project.horizontalServoCount.coerceIn(0, HardwareProtocol.MAX_SERVOS_PER_AXIS)
        val ledCount = project.ledCount.coerceIn(0, HardwareProtocol.MAX_SERVOS_PER_AXIS)

        // 1. Vertical Servos
        val containerVert = findViewById<LinearLayout>(R.id.containerVerticalServos)
        val lblVert = findViewById<TextView>(R.id.lblVerticalServos)
        val scrollVert = findViewById<HorizontalScrollView>(R.id.scrollVerticalServos)
        containerVert?.removeAllViews()

        if (vertCount <= 0) {
            lblVert?.visibility = View.GONE
            scrollVert?.visibility = View.GONE
        } else {
            lblVert?.visibility = View.VISIBLE
            scrollVert?.visibility = View.VISIBLE
            for (i in 0 until vertCount) {
                val cfg = project.verticalServos[i]
                containerVert?.addView(createVerticalServoCard(i, cfg.title, cfg.shortId))
            }
        }

        // 2. Horizontal Servos
        val containerHoriz = findViewById<LinearLayout>(R.id.containerHorizontalServos)
        val lblHoriz = findViewById<TextView>(R.id.lblHorizontalServos)
        containerHoriz?.removeAllViews()

        if (horizCount <= 0) {
            lblHoriz?.visibility = View.GONE
        } else {
            lblHoriz?.visibility = View.VISIBLE
            for (i in 0 until horizCount) {
                val cfg = project.horizontalServos[i]
                containerHoriz?.addView(createHorizontalServoCard(i, cfg.title, cfg.shortId))
            }
        }

        // 3. LED Lights
        val containerLeds = findViewById<LinearLayout>(R.id.containerLeds)
        val lblLeds = findViewById<TextView>(R.id.lblLeds)
        containerLeds?.removeAllViews()

        if (ledCount <= 0) {
            lblLeds?.visibility = View.GONE
        } else {
            lblLeds?.visibility = View.VISIBLE
            for (i in 0 until ledCount) {
                val cfg = project.leds[i]
                containerLeds?.addView(createLedCard(i, cfg.title, cfg.shortId))
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun createVerticalServoCard(
        moduleIndex: Int,
        initialTitle: String,
        initialCmdPrefix: String
    ): View {
        val density = resources.displayMetrics.density

        val card = CardView(this).apply {
            radius = 28f
            setCardBackgroundColor(Color.parseColor("#1A2B2E"))
            cardElevation = 4f
            val params = LinearLayout.LayoutParams((120 * density).toInt(), (240 * density).toInt())
            params.setMargins(0, 0, (14 * density).toInt(), 0)
            layoutParams = params
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(
                (10 * density).toInt(),
                (12 * density).toInt(),
                (10 * density).toInt(),
                (12 * density).toInt()
            )
        }

        var currentTitle = initialTitle
        var currentCmd = initialCmdPrefix
        var lastSentAngle = 90
        var lastSendTimeMs = 0L

        val txtAngle = TextView(this).apply {
            text = "90°"
            setTextColor(Color.parseColor("#17C3B2"))
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
        }

        val seekBar = SeekBar(this).apply {
            max = 180
            progress = 90
            rotation = 270f
            val sbParams = LinearLayout.LayoutParams((150 * density).toInt(), (36 * density).toInt())
            sbParams.setMargins(0, (55 * density).toInt(), 0, (55 * density).toInt())
            layoutParams = sbParams
            progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#17C3B2"))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#17C3B2"))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    txtAngle.text = "${progress}°"
                    if (fromUser && progress != lastSentAngle) {
                        val now = System.currentTimeMillis()
                        if (now - lastSendTimeMs >= 30L) {
                            lastSentAngle = progress
                            lastSendTimeMs = now
                            BluetoothManager.sendData(HardwareProtocol.servoAnglePacket(currentCmd, progress))
                        }
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val finalProgress = sb?.progress ?: return
                    if (finalProgress != lastSentAngle) {
                        lastSentAngle = finalProgress
                        BluetoothManager.sendData(HardwareProtocol.servoAnglePacket(currentCmd, finalProgress))
                    }
                }
            })
        }

        val txtTitle = TextView(this).apply {
            text = "$currentTitle ($currentCmd)"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        card.setOnLongClickListener {
            showEditModuleDialog("Edit Servo Settings", "Servo Name / Label:", currentTitle, currentCmd) { newName, newCmd ->
                currentTitle = newName
                currentCmd = newCmd
                txtTitle.text = "$newName ($newCmd)"
                storage.updateRobotModuleConfig(
                    projectIndex,
                    HardwareModuleType.VERTICAL_SERVO,
                    moduleIndex,
                    newName,
                    newCmd
                )
            }
            true
        }

        layout.addView(txtAngle)
        layout.addView(seekBar)
        layout.addView(txtTitle)
        card.addView(layout)

        return card
    }

    @SuppressLint("SetTextI18n")
    private fun createHorizontalServoCard(
        moduleIndex: Int,
        initialTitle: String,
        initialCmdPrefix: String
    ): View {
        val density = resources.displayMetrics.density

        val card = CardView(this).apply {
            radius = 28f
            setCardBackgroundColor(Color.parseColor("#1A2B2E"))
            cardElevation = 4f
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, (14 * density).toInt())
            layoutParams = params
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                (20 * density).toInt(),
                (16 * density).toInt(),
                (20 * density).toInt(),
                (16 * density).toInt()
            )
        }

        var currentTitle = initialTitle
        var currentCmd = initialCmdPrefix
        var lastSentAngle = 90
        var lastSendTimeMs = 0L

        val headerLayout = RelativeLayout(this)
        val txtTitle = TextView(this).apply {
            text = "$currentTitle ($currentCmd)"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
        }
        val txtAngle = TextView(this).apply {
            text = "90°"
            setTextColor(Color.parseColor("#17C3B2"))
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            val params = RelativeLayout.LayoutParams(
                RelativeLayout.LayoutParams.WRAP_CONTENT,
                RelativeLayout.LayoutParams.WRAP_CONTENT
            )
            params.addRule(RelativeLayout.ALIGN_PARENT_END)
            layoutParams = params
        }

        headerLayout.addView(txtTitle)
        headerLayout.addView(txtAngle)

        val seekBar = SeekBar(this).apply {
            max = 180
            progress = 90
            progressTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#17C3B2"))
            thumbTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#17C3B2"))
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    txtAngle.text = "${progress}°"
                    if (fromUser && progress != lastSentAngle) {
                        val now = System.currentTimeMillis()
                        if (now - lastSendTimeMs >= 30L) {
                            lastSentAngle = progress
                            lastSendTimeMs = now
                            BluetoothManager.sendData(HardwareProtocol.servoAnglePacket(currentCmd, progress))
                        }
                    }
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {
                    val finalProgress = sb?.progress ?: return
                    if (finalProgress != lastSentAngle) {
                        lastSentAngle = finalProgress
                        BluetoothManager.sendData(HardwareProtocol.servoAnglePacket(currentCmd, finalProgress))
                    }
                }
            })
        }

        card.setOnLongClickListener {
            showEditModuleDialog("Edit Servo Settings", "Servo Name / Label:", currentTitle, currentCmd) { newName, newCmd ->
                currentTitle = newName
                currentCmd = newCmd
                txtTitle.text = "$newName ($newCmd)"
                storage.updateRobotModuleConfig(
                    projectIndex,
                    HardwareModuleType.HORIZONTAL_SERVO,
                    moduleIndex,
                    newName,
                    newCmd
                )
            }
            true
        }

        layout.addView(headerLayout)
        layout.addView(seekBar)
        card.addView(layout)

        return card
    }

    private fun createLedCard(
        moduleIndex: Int,
        initialTitle: String,
        initialShortId: String
    ): View {
        val density = resources.displayMetrics.density

        val card = CardView(this).apply {
            radius = 28f
            setCardBackgroundColor(Color.parseColor("#1A2B2E"))
            cardElevation = 4f
            val params = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            params.setMargins(0, 0, 0, (14 * density).toInt())
            layoutParams = params
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(
                (20 * density).toInt(),
                (16 * density).toInt(),
                (20 * density).toInt(),
                (16 * density).toInt()
            )
        }

        var currentTitle = initialTitle
        var currentCmdPrefix = initialShortId

        val txtTitle = TextView(this).apply {
            text = currentTitle
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val txtCmd = TextView(this).apply {
            text = currentCmdPrefix
            setTextColor(Color.parseColor("#17C3B2"))
            textSize = 15f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, (16 * density).toInt(), 0)
        }

        val switchLed = SwitchCompat(this).apply {
            setOnCheckedChangeListener { _, isChecked ->
                BluetoothManager.sendData(HardwareProtocol.ledSwitchPacket(currentCmdPrefix, isChecked))
            }
        }

        card.setOnLongClickListener {
            showEditModuleDialog("Edit LED Settings", "LED Light Name / Label:", currentTitle, currentCmdPrefix) { newName, newCmd ->
                currentTitle = newName
                currentCmdPrefix = newCmd
                txtTitle.text = newName
                txtCmd.text = newCmd
                storage.updateRobotModuleConfig(
                    projectIndex,
                    HardwareModuleType.LED,
                    moduleIndex,
                    newName,
                    newCmd
                )
            }
            true
        }

        layout.addView(txtTitle)
        layout.addView(txtCmd)
        layout.addView(switchLed)
        card.addView(layout)

        return card
    }

    private fun showEditModuleDialog(
        dialogTitle: String,
        nameLabel: String,
        currentName: String,
        currentCmd: String,
        onSaved: (String, String) -> Unit
    ) {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 30, 60, 10)
        }

        val lblName = TextView(this).apply {
            text = nameLabel
            textSize = 16f
            setTextColor(Color.parseColor("#17C3B2"))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 8)
        }
        val etName = EditText(this).apply {
            setText(currentName)
            setSelection(currentName.length)
            textSize = 16f
        }

        val lblCmd = TextView(this).apply {
            text = "Short Signal ID (Max 4 Chars):"
            textSize = 16f
            setTextColor(Color.parseColor("#17C3B2"))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 24, 0, 8)
        }
        val etCmd = EditText(this).apply {
            setText(currentCmd)
            filters = arrayOf(InputFilter.LengthFilter(4))
            setSelection(currentCmd.length)
            textSize = 16f
        }

        layout.addView(lblName)
        layout.addView(etName)
        layout.addView(lblCmd)
        layout.addView(etCmd)

        AlertDialog.Builder(this)
            .setTitle(dialogTitle)
            .setView(layout)
            .setPositiveButton("OK") { _, _ ->
                val newName = etName.text.toString().trim()
                val newCmd = etCmd.text.toString().trim()
                if (newName.isNotEmpty() && newCmd.isNotEmpty()) {
                    onSaved(newName, newCmd)
                    Toast.makeText(this, "Saved settings", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
