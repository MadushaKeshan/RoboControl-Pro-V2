package com.darkbrotherz.rcrobocontrolpro

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.ActivityInfo
import android.graphics.Color
import android.os.Bundle
import android.text.InputFilter
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat
import androidx.cardview.widget.CardView
import org.json.JSONArray

class LiveHardwareControlActivity : AppCompatActivity() {

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
        setContentView(R.layout.activity_live_hardware_control)

        findViewById<ImageView>(R.id.btnBack)?.setOnClickListener {
            finish()
        }

        val projectIndex = intent.getIntExtra("PROJECT_INDEX", 0)
        loadAndBuildControls(projectIndex)
    }

    @SuppressLint("SetTextI18n")
    private fun loadAndBuildControls(projectIndex: Int) {
        val prefs = getSharedPreferences("RoboControlRobotProjects", Context.MODE_PRIVATE)
        val jsonString = prefs.getString("robot_projects_json", null) ?: return

        var vertCount = 1
        var horizCount = 1
        var ledCount = 1

        try {
            val jsonArray = JSONArray(jsonString)
            if (projectIndex in 0 until jsonArray.length()) {
                val proj = jsonArray.getJSONObject(projectIndex)
                vertCount = proj.optInt("verticalServoCount", 1).coerceAtMost(15)
                horizCount = proj.optInt("horizontalServoCount", 1).coerceAtMost(15)
                ledCount = proj.optInt("ledCount", 1)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        // 1. Build Vertical Servos (Vertical Sliders - Max 15, Short ID VV1..VV15)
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
            for (i in 1..vertCount) {
                containerVert?.addView(createVerticalServoCard("Vertical Servo $i", "VV$i"))
            }
        }

        // 2. Build Horizontal Servos (Horizontal Sliders - Max 15, Short ID HV1..HV15)
        val containerHoriz = findViewById<LinearLayout>(R.id.containerHorizontalServos)
        val lblHoriz = findViewById<TextView>(R.id.lblHorizontalServos)
        containerHoriz?.removeAllViews()

        if (horizCount <= 0) {
            lblHoriz?.visibility = View.GONE
        } else {
            lblHoriz?.visibility = View.VISIBLE
            for (i in 1..horizCount) {
                containerHoriz?.addView(createHorizontalServoCard("Horizontal Servo $i", "HV$i"))
            }
        }

        // 3. Build LED Lights (Short ID L1..L15)
        val containerLeds = findViewById<LinearLayout>(R.id.containerLeds)
        val lblLeds = findViewById<TextView>(R.id.lblLeds)
        containerLeds?.removeAllViews()

        if (ledCount <= 0) {
            lblLeds?.visibility = View.GONE
        } else {
            lblLeds?.visibility = View.VISIBLE
            for (i in 1..ledCount) {
                containerLeds?.addView(createLedCard("LED Light $i", "L$i"))
            }
        }
    }

    @SuppressLint("SetTextI18n")
    private fun createVerticalServoCard(initialTitle: String, initialCmdPrefix: String): View {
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
            setPadding((10 * density).toInt(), (12 * density).toInt(), (10 * density).toInt(), (12 * density).toInt())
        }

        var currentTitle = initialTitle
        var currentCmd = initialCmdPrefix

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
                    if (fromUser) {
                        BluetoothManager.sendData("$currentCmd,$progress\n")
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        val txtTitle = TextView(this).apply {
            text = "$currentTitle ($currentCmd)"
            setTextColor(Color.WHITE)
            textSize = 14f
            gravity = Gravity.CENTER
            setTypeface(null, android.graphics.Typeface.BOLD)
        }

        // Long Press to Edit Servo Name and Short Bluetooth Signal ID (Max 4 chars)
        card.setOnLongClickListener {
            showEditServoDialog(currentTitle, currentCmd) { newName, newCmd ->
                currentTitle = newName
                currentCmd = newCmd
                txtTitle.text = "$newName ($newCmd)"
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
    private fun createHorizontalServoCard(initialTitle: String, initialCmdPrefix: String): View {
        val density = resources.displayMetrics.density

        val card = CardView(this).apply {
            radius = 28f
            setCardBackgroundColor(Color.parseColor("#1A2B2E"))
            cardElevation = 4f
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, (14 * density).toInt())
            layoutParams = params
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20 * density).toInt(), (16 * density).toInt(), (20 * density).toInt(), (16 * density).toInt())
        }

        var currentTitle = initialTitle
        var currentCmd = initialCmdPrefix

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
            val params = RelativeLayout.LayoutParams(RelativeLayout.LayoutParams.WRAP_CONTENT, RelativeLayout.LayoutParams.WRAP_CONTENT)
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
                    if (fromUser) {
                        BluetoothManager.sendData("$currentCmd,$progress\n")
                    }
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }

        // Long Press to Edit Servo Name and Short Bluetooth Signal ID (Max 4 chars)
        card.setOnLongClickListener {
            showEditServoDialog(currentTitle, currentCmd) { newName, newCmd ->
                currentTitle = newName
                currentCmd = newCmd
                txtTitle.text = "$newName ($newCmd)"
            }
            true
        }

        layout.addView(headerLayout)
        layout.addView(seekBar)
        card.addView(layout)

        return card
    }

    private fun createLedCard(initialTitle: String, initialShortId: String): View {
        val density = resources.displayMetrics.density

        val card = CardView(this).apply {
            radius = 28f
            setCardBackgroundColor(Color.parseColor("#1A2B2E"))
            cardElevation = 4f
            val params = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            params.setMargins(0, 0, 0, (14 * density).toInt())
            layoutParams = params
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((20 * density).toInt(), (16 * density).toInt(), (20 * density).toInt(), (16 * density).toInt())
        }

        var currentTitle = initialTitle
        var currentCmdPrefix = initialShortId

        val txtTitle = TextView(this).apply {
            text = currentTitle
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(null, android.graphics.Typeface.BOLD)
            val params = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            layoutParams = params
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
                val state = if (isChecked) "ON" else "OFF"
                BluetoothManager.sendData("$currentCmdPrefix,$state\n")
            }
        }

        // Long Press to Edit LED Name and Short Bluetooth Signal ID (Max 4 chars)
        card.setOnLongClickListener {
            showEditLedDialog(currentTitle, currentCmdPrefix) { newName, newCmd ->
                currentTitle = newName
                currentCmdPrefix = newCmd
                txtTitle.text = newName
                txtCmd.text = newCmd
            }
            true
        }

        layout.addView(txtTitle)
        layout.addView(txtCmd)
        layout.addView(switchLed)
        card.addView(layout)

        return card
    }

    /**
     * Dialog for editing Servo Name and Short Bluetooth Signal ID (Max 4 Chars)
     */
    private fun showEditServoDialog(currentName: String, currentCmd: String, onSaved: (String, String) -> Unit) {
        val context = this
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 30, 60, 10)
        }

        val lblName = TextView(context).apply {
            text = "Servo Name / Label:"
            textSize = 16f
            setTextColor(Color.parseColor("#17C3B2"))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 8)
        }
        val etName = EditText(context).apply {
            setText(currentName)
            setSelection(currentName.length)
            textSize = 16f
        }

        val lblCmd = TextView(context).apply {
            text = "Short Signal ID (Max 4 Chars):"
            textSize = 16f
            setTextColor(Color.parseColor("#17C3B2"))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 24, 0, 8)
        }
        val etCmd = EditText(context).apply {
            setText(currentCmd)
            filters = arrayOf(InputFilter.LengthFilter(4)) // Max 4 characters limit
            setSelection(currentCmd.length)
            textSize = 16f
        }

        layout.addView(lblName)
        layout.addView(etName)
        layout.addView(lblCmd)
        layout.addView(etCmd)

        AlertDialog.Builder(context)
            .setTitle("Edit Servo Settings")
            .setView(layout)
            .setPositiveButton("OK") { _, _ ->
                val newName = etName.text.toString().trim()
                val newCmd = etCmd.text.toString().trim()
                if (newName.isNotEmpty() && newCmd.isNotEmpty()) {
                    onSaved(newName, newCmd)
                    Toast.makeText(context, "Updated Servo details", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    /**
     * Dialog for editing LED Name and Short Bluetooth Signal ID (Max 4 Chars)
     */
    private fun showEditLedDialog(currentName: String, currentCmd: String, onSaved: (String, String) -> Unit) {
        val context = this
        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 30, 60, 10)
        }

        val lblName = TextView(context).apply {
            text = "LED Light Name / Label:"
            textSize = 16f
            setTextColor(Color.parseColor("#17C3B2"))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 8)
        }
        val etName = EditText(context).apply {
            setText(currentName)
            setSelection(currentName.length)
            textSize = 16f
        }

        val lblCmd = TextView(context).apply {
            text = "Short Signal ID (Max 4 Chars):"
            textSize = 16f
            setTextColor(Color.parseColor("#17C3B2"))
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 24, 0, 8)
        }
        val etCmd = EditText(context).apply {
            setText(currentCmd)
            filters = arrayOf(InputFilter.LengthFilter(4)) // Max 4 characters limit
            setSelection(currentCmd.length)
            textSize = 16f
        }

        layout.addView(lblName)
        layout.addView(etName)
        layout.addView(lblCmd)
        layout.addView(etCmd)

        AlertDialog.Builder(context)
            .setTitle("Edit LED Settings")
            .setView(layout)
            .setPositiveButton("OK") { _, _ ->
                val newName = etName.text.toString().trim()
                val newCmd = etCmd.text.toString().trim()
                if (newName.isNotEmpty() && newCmd.isNotEmpty()) {
                    onSaved(newName, newCmd)
                    Toast.makeText(context, "Updated LED details", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
