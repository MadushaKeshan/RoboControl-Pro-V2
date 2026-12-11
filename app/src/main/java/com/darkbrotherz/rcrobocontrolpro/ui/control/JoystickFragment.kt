package com.darkbrotherz.rcrobocontrolpro.ui.control

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager as AndroidBluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.SwitchCompat
import androidx.cardview.widget.CardView
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.core.permissions.PermissionHelper
import com.darkbrotherz.rcrobocontrolpro.core.protocol.HardwareProtocol
import com.darkbrotherz.rcrobocontrolpro.core.protocol.LedSyncManager
import com.darkbrotherz.rcrobocontrolpro.core.storage.ProjectStorageRepository
import com.darkbrotherz.rcrobocontrolpro.core.transport.BluetoothManager
import com.darkbrotherz.rcrobocontrolpro.data.model.LedItem
import com.darkbrotherz.rcrobocontrolpro.data.model.LedState
import com.darkbrotherz.rcrobocontrolpro.data.model.ProjectItem
import com.darkbrotherz.rcrobocontrolpro.data.model.RobotProjectItem
import com.darkbrotherz.rcrobocontrolpro.ui.common.applySystemBarPaddingInsets
import com.darkbrotherz.rcrobocontrolpro.ui.control.robot.RobotArmActivity
import com.darkbrotherz.rcrobocontrolpro.ui.control.robot.RobotProjectAdapter
import com.darkbrotherz.rcrobocontrolpro.ui.control.vehicle.CarControlActivity
import com.darkbrotherz.rcrobocontrolpro.ui.control.vehicle.TruckControlActivity
import com.google.android.material.bottomsheet.BottomSheetDialog
import kotlinx.coroutines.launch
import java.util.Collections

interface OnStartDragListener {
    fun onStartDrag(viewHolder: RecyclerView.ViewHolder)
}

class JoystickFragment : Fragment(), OnStartDragListener {

    private var bluetoothAdapter: BluetoothAdapter? = null
    private lateinit var storage: ProjectStorageRepository

    // UI Elements
    private var menuIcons: List<ImageView?> = emptyList()
    private var contentContainers: List<LinearLayout?> = emptyList()
    private lateinit var txtTerminalLog: TextView
    private lateinit var terminalScrollView: ScrollView
    private var btnConnected: Button? = null

    // LED & Projects
    private lateinit var ledSyncManager: LedSyncManager
    private val projectList = mutableListOf<ProjectItem>()
    private val robotProjectList = mutableListOf<RobotProjectItem>()
    private lateinit var projectAdapter: ProjectAdapter
    private lateinit var robotProjectAdapter: RobotProjectAdapter
    private lateinit var ledAdapter: LedAdapter
    private var currentOpenedProjectIndex = -1

    private lateinit var projectListContainer: LinearLayout
    private lateinit var projectDetailsContainer: LinearLayout
    private lateinit var txtCurrentProjectTitle: TextView
    private lateinit var colorPreview: View
    private lateinit var ledRecyclerView: RecyclerView
    private lateinit var projectTouchHelper: ItemTouchHelper
    private lateinit var robotProjectTouchHelper: ItemTouchHelper
    private lateinit var ledTouchHelper: ItemTouchHelper
    private var switchRgb: SwitchCompat? = null

    private var selectedRed = 255
    private var selectedGreen = 255
    private var selectedBlue = 255
    private var currentBrightness = 255

    private var usbPermissionReceiver: BroadcastReceiver? = null
    private val inverseImageMatrix = Matrix()

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.fragment_joystick, container, false)
        val rootScroll = view as? ViewGroup
        rootScroll?.getChildAt(0)?.applySystemBarPaddingInsets(
            applyBottom = false,
            preserveMinimumExistingTop = true
        )

        storage = ProjectStorageRepository(requireContext())

        ledSyncManager = LedSyncManager(viewLifecycleOwner.lifecycleScope) { packet ->
            BluetoothManager.sendData(packet)
        }
        ledSyncManager.startPeriodicSync()

        val bluetoothManager =
            requireContext().getSystemService(Context.BLUETOOTH_SERVICE) as? AndroidBluetoothManager
        bluetoothAdapter = bluetoothManager?.adapter

        // Register USB OTG permission receiver (API 33+ RECEIVER_NOT_EXPORTED)
        usbPermissionReceiver = PermissionHelper.registerUsbPermissionReceiver(requireContext()) { granted, _ ->
            if (!isAdded) return@registerUsbPermissionReceiver
            if (granted) {
                BluetoothManager.connectViaUsb(requireContext()) { _, msg ->
                    if (isAdded) {
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        updateConnectionButtonUI()
                    }
                }
            } else {
                Toast.makeText(requireContext(), "USB permission denied", Toast.LENGTH_SHORT).show()
            }
        }

        // Wire incoming data & connection state callbacks safely for this view lifecycle
        BluetoothManager.onDataReceived = { incomingText ->
            if (isAdded && view.isAttachedToWindow) {
                appendTerminalMessage("< $incomingText")
            }
        }
        BluetoothManager.onConnectionStateChanged = { _, _ ->
            if (isAdded) {
                updateConnectionButtonUI()
            }
        }

        // UI Setup
        val btnLights = view.findViewById<ImageView>(R.id.btnLights)
        val btnVehicle = view.findViewById<ImageView>(R.id.btnVehicle)
        val btnRobot = view.findViewById<ImageView>(R.id.btnRobot)
        val btnTerminal = view.findViewById<ImageView>(R.id.btnTerminal)

        val ledContainer = view.findViewById<LinearLayout>(R.id.ledContainer)
        val vehicleContainer = view.findViewById<LinearLayout>(R.id.vehicleContainer)
        val botContainer = view.findViewById<LinearLayout>(R.id.botContainer)
        val terminalContainer = view.findViewById<LinearLayout>(R.id.terminalContainer)

        menuIcons = listOf(btnLights, btnVehicle, btnRobot, btnTerminal)
        contentContainers = listOf(ledContainer, vehicleContainer, botContainer, terminalContainer)

        // Terminal setup
        txtTerminalLog = view.findViewById(R.id.txtTerminalLog)
        terminalScrollView = view.findViewById(R.id.terminalScrollView)
        val etTerminalInput = view.findViewById<EditText>(R.id.etTerminalInput)
        view.findViewById<ImageView>(R.id.btnTerminalSend)?.setOnClickListener {
            val command = etTerminalInput?.text?.toString()?.trim().orEmpty()
            if (command.isNotEmpty()) {
                BluetoothManager.sendData("$command\n")
                appendTerminalMessage("> $command")
                etTerminalInput?.setText("")
            }
        }
        view.findViewById<ImageView>(R.id.btnClear)?.setOnClickListener { txtTerminalLog.text = "█" }

        // Connection Setup (Bluetooth / Wi-Fi / USB OTG Cable)
        btnConnected = view.findViewById(R.id.btnConnected)
        btnConnected?.setOnClickListener { onConnectionActionClicked() }
        view.findViewById<CardView>(R.id.statusBadgeCard)?.setOnClickListener { onConnectionActionClicked() }
        updateConnectionButtonUI()

        // LED Setup
        projectListContainer = view.findViewById(R.id.projectListContainer)
        projectDetailsContainer = view.findViewById(R.id.projectDetailsContainer)
        val projectRecyclerView = view.findViewById<RecyclerView>(R.id.projectRecyclerView)
        txtCurrentProjectTitle = view.findViewById(R.id.txtCurrentProjectTitle)
        ledRecyclerView = view.findViewById(R.id.ledRecyclerView)
        colorPreview = view.findViewById(R.id.colorPreview)

        projectList.clear()
        projectList.addAll(storage.loadLedProjects())

        projectAdapter = ProjectAdapter(
            projectList,
            { projectTouchHelper.startDrag(it) },
            { openProjectDetails(it) },
            { showRenameProjectDialog(it) }
        )
        projectRecyclerView?.layoutManager = LinearLayoutManager(requireContext())
        projectRecyclerView?.adapter = projectAdapter
        projectTouchHelper = ItemTouchHelper(createDragCallback(projectList, projectAdapter) {
            storage.saveLedProjects(projectList)
        })
        projectTouchHelper.attachToRecyclerView(projectRecyclerView)

        ledAdapter = LedAdapter(
            mutableListOf(),
            { ledTouchHelper.startDrag(it) },
            {
                storage.saveLedProjects(projectList)
                if (switchRgb?.isChecked == true) sendBatchLedData()
            },
            { showRenameLedDialog(it) }
        )
        ledRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        ledRecyclerView.adapter = ledAdapter
        ledTouchHelper = ItemTouchHelper(createDragCallbackForLed(ledAdapter))
        ledTouchHelper.attachToRecyclerView(ledRecyclerView)

        // Project Plus/Delete Actions
        view.findViewById<ImageView>(R.id.btnAddProject)?.setOnClickListener {
            projectList.add(ProjectItem("Project ${projectList.size + 1}"))
            projectAdapter.notifyItemInserted(projectList.size - 1)
            storage.saveLedProjects(projectList)
        }

        view.findViewById<ImageView>(R.id.btnDeleteProject)?.setOnClickListener {
            val iterator = projectList.iterator()
            var changed = false
            while (iterator.hasNext()) {
                if (iterator.next().isSelected) {
                    iterator.remove()
                    changed = true
                }
            }
            if (changed) {
                projectAdapter.notifyDataSetChanged()
                storage.saveLedProjects(projectList)
            } else {
                Toast.makeText(requireContext(), "Select projects to delete", Toast.LENGTH_SHORT).show()
            }
        }

        view.findViewById<ImageView>(R.id.btnProjectGuide)?.setOnClickListener {
            startActivity(Intent(requireContext(), CodeGuideActivity::class.java))
        }

        // LED Plus/Delete Actions
        view.findViewById<ImageView>(R.id.btnAddLed)?.setOnClickListener {
            if (currentOpenedProjectIndex in projectList.indices) {
                val list = projectList[currentOpenedProjectIndex].ledList
                if (list.size < HardwareProtocol.MAX_LEDS_PER_PROJECT) {
                    val nextNum = list.size + 1
                    list.add(LedItem("LED $nextNum", shortId = "LED$nextNum"))
                    ledAdapter.notifyItemInserted(list.size - 1)
                    storage.saveLedProjects(projectList)
                } else {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.msg_max_leds_limit),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        view.findViewById<ImageView>(R.id.btnDeleteLed)?.setOnClickListener {
            if (currentOpenedProjectIndex in projectList.indices) {
                val list = projectList[currentOpenedProjectIndex].ledList
                val iterator = list.iterator()
                var changed = false
                while (iterator.hasNext()) {
                    if (iterator.next().isSelected) {
                        iterator.remove()
                        changed = true
                    }
                }
                if (changed) {
                    ledAdapter.notifyDataSetChanged()
                    storage.saveLedProjects(projectList)
                } else {
                    Toast.makeText(requireContext(), "Select LEDs to delete", Toast.LENGTH_SHORT).show()
                }
            }
        }

        view.findViewById<ImageView>(R.id.btnLedGuide)?.setOnClickListener {
            startActivity(Intent(requireContext(), CodeGuideActivity::class.java))
        }

        view.findViewById<LinearLayout>(R.id.btnBackToProjects)?.setOnClickListener {
            projectListContainer.visibility = View.VISIBLE
            projectDetailsContainer.visibility = View.GONE
            currentOpenedProjectIndex = -1
        }

        // Menu Listeners
        btnLights?.setOnClickListener { selectMenuIcon(btnLights); showContainer(ledContainer) }
        btnVehicle?.setOnClickListener { selectMenuIcon(btnVehicle); showContainer(vehicleContainer) }
        btnRobot?.setOnClickListener { selectMenuIcon(btnRobot); showContainer(botContainer) }
        btnTerminal?.setOnClickListener { selectMenuIcon(btnTerminal); showContainer(terminalContainer) }

        // Vehicle Select Listeners
        view.findViewById<CardView>(R.id.cardTruck)?.setOnClickListener {
            startActivity(Intent(requireContext(), TruckControlActivity::class.java))
        }
        view.findViewById<CardView>(R.id.cardCar)?.setOnClickListener {
            startActivity(Intent(requireContext(), CarControlActivity::class.java))
        }

        // Robot Select Listener & Projects Setup
        val robotProjectRecyclerView = view.findViewById<RecyclerView>(R.id.robotProjectRecyclerView)
        robotProjectList.clear()
        robotProjectList.addAll(storage.loadRobotProjects())

        robotProjectAdapter = RobotProjectAdapter(
            robotProjectList,
            { robotProjectTouchHelper.startDrag(it) },
            { index ->
                val intent = Intent(requireContext(), RobotArmActivity::class.java)
                intent.putExtra("PROJECT_INDEX", index)
                startActivity(intent)
            },
            { index -> showRenameRobotProjectDialog(index) }
        )
        robotProjectRecyclerView?.layoutManager = LinearLayoutManager(requireContext())
        robotProjectRecyclerView?.adapter = robotProjectAdapter
        robotProjectTouchHelper = ItemTouchHelper(createRobotProjectDragCallback())
        robotProjectTouchHelper.attachToRecyclerView(robotProjectRecyclerView)

        // Robot Project Plus/Delete Actions
        view.findViewById<ImageView>(R.id.btnAddRobotProject)?.setOnClickListener {
            robotProjectList.add(RobotProjectItem("Robot Project ${robotProjectList.size + 1}"))
            robotProjectAdapter.notifyItemInserted(robotProjectList.size - 1)
            storage.saveRobotProjects(robotProjectList)
        }

        view.findViewById<ImageView>(R.id.btnDeleteRobotProject)?.setOnClickListener {
            val iterator = robotProjectList.iterator()
            var changed = false
            while (iterator.hasNext()) {
                if (iterator.next().isSelected) {
                    iterator.remove()
                    changed = true
                }
            }
            if (changed) {
                robotProjectAdapter.notifyDataSetChanged()
                storage.saveRobotProjects(robotProjectList)
            } else {
                Toast.makeText(requireContext(), "Select projects to delete", Toast.LENGTH_SHORT).show()
            }
        }

        // Color Wheel and Slider Listeners
        val imgColorWheel = view.findViewById<ImageView>(R.id.imgColorWheel)
        val sliderBrightness = view.findViewById<SeekBar>(R.id.sliderBrightness)
        switchRgb = view.findViewById(R.id.switchRgb)

        switchRgb?.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                sendBatchLedData()
            } else {
                sendLedAllOff()
            }
        }

        imgColorWheel?.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN ||
                event.actionMasked == MotionEvent.ACTION_MOVE
            ) {
                val bitmap = (imgColorWheel.drawable as? BitmapDrawable)?.bitmap
                if (bitmap != null && imgColorWheel.imageMatrix.invert(inverseImageMatrix)) {
                    val touchPoint = floatArrayOf(event.x, event.y)
                    inverseImageMatrix.mapPoints(touchPoint)
                    val bx = touchPoint[0].toInt()
                    val by = touchPoint[1].toInt()
                    if (bx in 0 until bitmap.width && by in 0 until bitmap.height) {
                        val pixel = bitmap.getPixel(bx, by)
                        if (Color.alpha(pixel) > 0) {
                            selectedRed = Color.red(pixel)
                            selectedGreen = Color.green(pixel)
                            selectedBlue = Color.blue(pixel)
                            colorPreview.setBackgroundColor(pixel)
                            if (switchRgb?.isChecked == true) sendBatchLedData()
                        }
                    }
                }
            }
            true
        }

        sliderBrightness?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                currentBrightness = progress
                if (switchRgb?.isChecked == true && fromUser) sendBatchLedData()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })

        // Set default view
        selectMenuIcon(btnLights)
        showContainer(ledContainer)

        return view
    }

    override fun onResume() {
        super.onResume()
        updateConnectionButtonUI()
        // Refresh robot project list in case RobotArmActivity added/deleted/renamed projects
        val latest = storage.loadRobotProjects()
        robotProjectList.clear()
        robotProjectList.addAll(latest)
        if (::robotProjectAdapter.isInitialized) {
            robotProjectAdapter.notifyDataSetChanged()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        if (::ledSyncManager.isInitialized) {
            ledSyncManager.stopPeriodicSync()
        }
        BluetoothManager.onDataReceived = null
        BluetoothManager.onConnectionStateChanged = null
        usbPermissionReceiver?.let {
            try {
                requireContext().unregisterReceiver(it)
            } catch (_: Exception) {
            }
        }
        usbPermissionReceiver = null
        btnConnected = null
    }

    private fun updateConnectionButtonUI() {
        val button = btnConnected ?: return
        button.text = if (BluetoothManager.isConnected) {
            getString(R.string.status_connected)
        } else {
            getString(R.string.status_connect)
        }
    }

    private fun onConnectionActionClicked() {
        if (BluetoothManager.isConnected) {
            AlertDialog.Builder(requireContext())
                .setTitle("Connection Active")
                .setMessage("Connected to ${BluetoothManager.connectedDeviceLabel}")
                .setPositiveButton("Switch Device") { _, _ -> showConnectionModeDialog() }
                .setNegativeButton("Disconnect") { _, _ ->
                    BluetoothManager.disconnect()
                    updateConnectionButtonUI()
                }
                .setNeutralButton("Cancel", null)
                .show()
        } else {
            showConnectionModeDialog()
        }
    }

    private fun selectMenuIcon(sIcon: ImageView?) {
        menuIcons.forEach { icon ->
            if (icon == sIcon) {
                val activeBg = GradientDrawable().apply {
                    setColor(Color.parseColor("#17C3B2"))
                    cornerRadius = 24f
                }
                icon?.background = activeBg
                icon?.setColorFilter(Color.BLACK)
            } else {
                icon?.setBackgroundResource(android.R.color.transparent)
                icon?.setColorFilter(Color.WHITE)
            }
        }
    }

    private fun showContainer(cToShow: LinearLayout?) {
        contentContainers.forEach { it?.visibility = if (it == cToShow) View.VISIBLE else View.GONE }
    }

    override fun onStartDrag(viewHolder: RecyclerView.ViewHolder) {}

    private fun sendBatchLedData() {
        if (currentOpenedProjectIndex !in projectList.indices) return

        val leds = projectList[currentOpenedProjectIndex].ledList
        val selectedLeds = leds.filter { it.isSelected }
        val targetList = if (selectedLeds.isNotEmpty()) selectedLeds else leds.filter { it.isSwitchedOn }

        val activeIds = targetList.map { led ->
            if (led.shortId.isNotEmpty()) led.shortId else "LED${leds.indexOf(led) + 1}"
        }

        ledSyncManager.updateState(
            LedState(
                red = selectedRed,
                green = selectedGreen,
                blue = selectedBlue,
                brightness = currentBrightness,
                activeLedIds = activeIds
            )
        )
    }

    private fun sendLedAllOff() {
        ledSyncManager.updateState(
            LedState(
                red = 0,
                green = 0,
                blue = 0,
                brightness = 0,
                activeLedIds = emptyList()
            )
        )
    }

    private fun showConnectionModeDialog() {
        val bottomSheet = BottomSheetDialog(requireContext())
        val view = layoutInflater.inflate(R.layout.bottom_sheet_connection, null)

        view.findViewById<CardView>(R.id.cardModeBluetooth)?.setOnClickListener {
            bottomSheet.dismiss()
            showBluetoothDevicesDialog()
        }

        view.findViewById<CardView>(R.id.cardModeWifi)?.setOnClickListener {
            bottomSheet.dismiss()
            showWifiConnectionDialog()
        }

        view.findViewById<CardView>(R.id.cardModeUsb)?.setOnClickListener {
            bottomSheet.dismiss()
            BluetoothManager.connectViaUsb(requireContext()) { _, msg ->
                if (isAdded) {
                    Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                    updateConnectionButtonUI()
                }
            }
        }

        bottomSheet.setContentView(view)
        bottomSheet.show()
    }

    private fun showWifiConnectionDialog() {
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 30, 60, 10)
        }

        val lblIp = TextView(requireContext()).apply {
            text = "Arduino IP Address (ESP8266/ESP32):"
            textSize = 14f
            setTextColor(Color.parseColor("#17C3B2"))
            setPadding(0, 0, 0, 8)
        }
        val etIp = EditText(requireContext()).apply {
            setText("192.168.4.1")
        }

        val lblPort = TextView(requireContext()).apply {
            text = "Port Number:"
            textSize = 14f
            setTextColor(Color.parseColor("#17C3B2"))
            setPadding(0, 24, 0, 8)
        }
        val etPort = EditText(requireContext()).apply {
            setText("8080")
        }

        layout.addView(lblIp)
        layout.addView(etIp)
        layout.addView(lblPort)
        layout.addView(etPort)

        AlertDialog.Builder(requireContext())
            .setTitle("Wi-Fi / Hotspot Connection")
            .setView(layout)
            .setPositiveButton("Connect") { _, _ ->
                val ip = etIp.text.toString().trim()
                val port = etPort.text.toString().trim().toIntOrNull() ?: 8080
                Toast.makeText(requireContext(), "Connecting to $ip:$port...", Toast.LENGTH_SHORT).show()
                BluetoothManager.connectViaWifi(ip, port) { _, msg ->
                    if (isAdded) {
                        Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        updateConnectionButtonUI()
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    @SuppressLint("MissingPermission")
    private fun showBluetoothDevicesDialog() {
        if (!PermissionHelper.hasBluetoothConnectPermission(requireContext())) {
            Toast.makeText(
                requireContext(),
                getString(R.string.msg_bt_permission_required),
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val d = BottomSheetDialog(requireContext())
        val v = layoutInflater.inflate(R.layout.bottom_sheet_bluetooth, null)
        val rv = v.findViewById<RecyclerView>(R.id.rvBluetoothDevices)
        rv.layoutManager = LinearLayoutManager(requireContext())
        val paired = bluetoothAdapter?.bondedDevices?.toList() ?: emptyList()
        rv.adapter = BluetoothDeviceAdapter(paired) { device ->
            d.dismiss()
            val label = device.name ?: device.address ?: "Device"
            Toast.makeText(requireContext(), "Connecting to $label...", Toast.LENGTH_SHORT).show()
            viewLifecycleOwner.lifecycleScope.launch {
                val connected = BluetoothManager.connectToDevice(requireContext(), device)
                if (!isAdded) return@launch
                if (connected) {
                    Toast.makeText(
                        requireContext(),
                        getString(R.string.msg_connected_to_device, label),
                        Toast.LENGTH_SHORT
                    ).show()
                } else {
                    Toast.makeText(requireContext(), "Connection failed", Toast.LENGTH_SHORT).show()
                }
                updateConnectionButtonUI()
            }
        }
        d.setContentView(v)
        d.show()
    }

    private fun appendTerminalMessage(msg: String) {
        val currentLog = txtTerminalLog.text.toString().replace("█", "").trim()
        val newLog = if (currentLog.isEmpty()) msg else "$currentLog\n$msg"
        txtTerminalLog.text = "$newLog █"
        terminalScrollView.post {
            terminalScrollView.fullScroll(View.FOCUS_DOWN)
        }
    }

    private fun showRenameProjectDialog(index: Int) {
        if (index !in projectList.indices) return
        val et = EditText(requireContext())
        et.setText(projectList[index].name)
        AlertDialog.Builder(requireContext())
            .setTitle("Rename Project")
            .setView(et)
            .setPositiveButton("OK") { _, _ ->
                val newName = et.text.toString().trim()
                if (newName.isNotEmpty()) {
                    projectList[index].name = newName
                    projectAdapter.notifyItemChanged(index)
                    storage.saveLedProjects(projectList)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showRenameLedDialog(index: Int) {
        if (currentOpenedProjectIndex !in projectList.indices) return
        val leds = projectList[currentOpenedProjectIndex].ledList
        if (index !in leds.indices) return
        val item = leds[index]

        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(60, 30, 60, 10)
        }

        val lblName = TextView(requireContext()).apply {
            text = "LED Name:"
            textSize = 14f
            setTextColor(Color.parseColor("#17C3B2"))
            setPadding(0, 0, 0, 8)
        }

        val etName = EditText(requireContext()).apply {
            setText(item.name)
            setSelection(item.name.length)
        }

        val lblShortId = TextView(requireContext()).apply {
            text = "Short ID (Signal ID):"
            textSize = 14f
            setTextColor(Color.parseColor("#17C3B2"))
            setPadding(0, 24, 0, 8)
        }

        val currentId = if (item.shortId.isNotEmpty()) item.shortId else "LED${index + 1}"
        val etShortId = EditText(requireContext()).apply {
            setText(currentId)
            setSelection(currentId.length)
        }

        layout.addView(lblName)
        layout.addView(etName)
        layout.addView(lblShortId)
        layout.addView(etShortId)

        AlertDialog.Builder(requireContext())
            .setTitle("Edit LED Details")
            .setView(layout)
            .setPositiveButton("OK") { _, _ ->
                val newName = etName.text.toString().trim()
                val newShortId = etShortId.text.toString().trim()
                if (newName.isNotEmpty()) item.name = newName
                if (newShortId.isNotEmpty()) item.shortId = newShortId
                ledAdapter.notifyItemChanged(index)
                storage.saveLedProjects(projectList)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun openProjectDetails(index: Int) {
        if (index !in projectList.indices) return
        currentOpenedProjectIndex = index
        val project = projectList[index]
        txtCurrentProjectTitle.text = project.name
        ledAdapter.updateList(project.ledList)
        projectListContainer.visibility = View.GONE
        projectDetailsContainer.visibility = View.VISIBLE
    }

    private fun showRenameRobotProjectDialog(index: Int) {
        if (index !in robotProjectList.indices) return
        val et = EditText(requireContext())
        et.setText(robotProjectList[index].name)
        AlertDialog.Builder(requireContext())
            .setTitle("Rename Robot Project")
            .setView(et)
            .setPositiveButton("OK") { _, _ ->
                val newName = et.text.toString().trim()
                if (newName.isNotEmpty()) {
                    robotProjectList[index].name = newName
                    robotProjectAdapter.notifyItemChanged(index)
                    storage.saveRobotProjects(robotProjectList)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun createDragCallback(
        l: MutableList<ProjectItem>,
        a: RecyclerView.Adapter<*>,
        onOrderChanged: () -> Unit
    ) = object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
        override fun onMove(
            r: RecyclerView,
            v: RecyclerView.ViewHolder,
            t: RecyclerView.ViewHolder
        ): Boolean {
            val from = v.adapterPosition
            val to = t.adapterPosition
            if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
            Collections.swap(l, from, to)
            a.notifyItemMoved(from, to)
            return true
        }

        override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
            super.clearView(recyclerView, viewHolder)
            onOrderChanged()
        }

        override fun onSwiped(v: RecyclerView.ViewHolder, d: Int) {}
    }

    private fun createRobotProjectDragCallback() =
        object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(
                r: RecyclerView,
                v: RecyclerView.ViewHolder,
                t: RecyclerView.ViewHolder
            ): Boolean {
                val from = v.adapterPosition
                val to = t.adapterPosition
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
                Collections.swap(robotProjectList, from, to)
                robotProjectAdapter.notifyItemMoved(from, to)
                return true
            }

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                storage.saveRobotProjects(robotProjectList)
            }

            override fun onSwiped(v: RecyclerView.ViewHolder, d: Int) {}
        }

    private fun createDragCallbackForLed(a: LedAdapter) =
        object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
            override fun onMove(
                r: RecyclerView,
                v: RecyclerView.ViewHolder,
                t: RecyclerView.ViewHolder
            ): Boolean {
                if (currentOpenedProjectIndex !in projectList.indices) return false
                val from = v.adapterPosition
                val to = t.adapterPosition
                if (from == RecyclerView.NO_POSITION || to == RecyclerView.NO_POSITION) return false
                val list = projectList[currentOpenedProjectIndex].ledList
                Collections.swap(list, from, to)
                a.notifyItemMoved(from, to)
                return true
            }

            override fun clearView(recyclerView: RecyclerView, viewHolder: RecyclerView.ViewHolder) {
                super.clearView(recyclerView, viewHolder)
                storage.saveLedProjects(projectList)
            }

            override fun onSwiped(v: RecyclerView.ViewHolder, d: Int) {}
        }
}

// Adapters
class ProjectAdapter(
    val list: MutableList<ProjectItem>,
    val onDragStart: (RecyclerView.ViewHolder) -> Unit,
    val onProjectClick: (Int) -> Unit,
    val onProjectLongClick: (Int) -> Unit
) : RecyclerView.Adapter<ProjectAdapter.ProjectViewHolder>() {

    inner class ProjectViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txt: TextView = itemView.findViewById(R.id.txtProjectName)
        val chk: CheckBox = itemView.findViewById(R.id.chkProjectSelect)
        val drag: ImageView = itemView.findViewById(R.id.imgProjectDragHandle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = ProjectViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_project, parent, false)
    )

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: ProjectViewHolder, position: Int) {
        val item = list[position]
        holder.txt.text = item.name
        holder.chk.setOnCheckedChangeListener(null)
        holder.chk.isChecked = item.isSelected
        holder.chk.setOnCheckedChangeListener { _, isChecked -> item.isSelected = isChecked }
        holder.itemView.setOnClickListener {
            val pos = holder.adapterPosition
            if (pos != RecyclerView.NO_POSITION) onProjectClick(pos)
        }
        holder.itemView.setOnLongClickListener {
            val pos = holder.adapterPosition
            if (pos != RecyclerView.NO_POSITION) onProjectLongClick(pos)
            true
        }
        holder.drag.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) onDragStart(holder)
            false
        }
    }

    override fun getItemCount() = list.size
}

class LedAdapter(
    private var list: MutableList<LedItem>,
    val onDragStart: (RecyclerView.ViewHolder) -> Unit,
    val onDataChanged: () -> Unit,
    val onLedLongClick: (Int) -> Unit
) : RecyclerView.Adapter<LedAdapter.LedViewHolder>() {

    fun updateList(newList: MutableList<LedItem>) {
        list = newList
        notifyDataSetChanged()
    }

    inner class LedViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txt: TextView = itemView.findViewById(R.id.txtLedName)
        val txtShortId: TextView = itemView.findViewById(R.id.txtShortId)
        val chk: CheckBox = itemView.findViewById(R.id.chkSelect)
        val drag: ImageView = itemView.findViewById(R.id.imgDragHandle)
        val sw: SwitchCompat = itemView.findViewById(R.id.switchLed)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = LedViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_led, parent, false)
    )

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: LedViewHolder, position: Int) {
        val item = list[position]
        holder.txt.text = item.name
        holder.txtShortId.text = if (item.shortId.isNotEmpty()) item.shortId else "LED${position + 1}"
        holder.chk.setOnCheckedChangeListener(null)
        holder.chk.isChecked = item.isSelected
        holder.chk.setOnCheckedChangeListener { _, isChecked -> item.isSelected = isChecked }
        holder.sw.setOnCheckedChangeListener(null)
        holder.sw.isChecked = item.isSwitchedOn
        holder.sw.setOnCheckedChangeListener { _, isChecked ->
            item.isSwitchedOn = isChecked
            onDataChanged()
        }
        holder.itemView.setOnLongClickListener {
            val pos = holder.adapterPosition
            if (pos != RecyclerView.NO_POSITION) onLedLongClick(pos)
            true
        }
        holder.drag.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_DOWN) onDragStart(holder)
            false
        }
    }

    override fun getItemCount() = list.size
}
