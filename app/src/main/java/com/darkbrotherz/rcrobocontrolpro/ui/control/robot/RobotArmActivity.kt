package com.darkbrotherz.rcrobocontrolpro.ui.control.robot

import android.annotation.SuppressLint
import android.content.Intent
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
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.core.protocol.HardwareProtocol
import com.darkbrotherz.rcrobocontrolpro.core.storage.ProjectStorageRepository
import com.darkbrotherz.rcrobocontrolpro.data.model.RobotProjectItem
import com.darkbrotherz.rcrobocontrolpro.ui.common.applySystemBarPaddingInsets
import com.darkbrotherz.rcrobocontrolpro.ui.control.vehicle.CarControlActivity
import java.util.Collections

/**
 * Modular Custom Arduino Project Setup Controller.
 * Allows configuring Vertical Servos, Horizontal Servos, and LEDs per project.
 */
class RobotArmActivity : AppCompatActivity() {

    private lateinit var storage: ProjectStorageRepository
    private val robotProjectList = mutableListOf<RobotProjectItem>()
    private lateinit var robotProjectAdapter: RobotProjectAdapter
    private var currentOpenedProjectIndex = -1

    private lateinit var projectListContainer: LinearLayout
    private lateinit var projectDetailsContainer: LinearLayout
    private lateinit var txtCurrentProjectTitle: TextView
    private lateinit var projectTouchHelper: ItemTouchHelper

    @SuppressLint("SetTextI18n")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_robot_arm)

        findViewById<ViewGroup>(android.R.id.content).getChildAt(0)?.applySystemBarPaddingInsets()

        storage = ProjectStorageRepository(this)

        findViewById<ImageView>(R.id.btnBack)?.setOnClickListener {
            finish()
        }

        projectListContainer = findViewById(R.id.projectListContainer)
        projectDetailsContainer = findViewById(R.id.projectDetailsContainer)
        txtCurrentProjectTitle = findViewById(R.id.txtCurrentProjectTitle)

        val projectRecyclerView = findViewById<RecyclerView>(R.id.projectRecyclerView)
        val txtVerticalServoCount = findViewById<TextView>(R.id.txtVerticalServoCount)
        val txtHorizontalServoCount = findViewById<TextView>(R.id.txtHorizontalServoCount)
        val txtLedCount = findViewById<TextView>(R.id.txtLedCount)

        robotProjectList.clear()
        robotProjectList.addAll(storage.loadRobotProjects())

        robotProjectAdapter = RobotProjectAdapter(
            robotProjectList,
            { projectTouchHelper.startDrag(it) },
            { openProjectDetails(it) },
            { showRenameProjectDialog(it) }
        )
        projectRecyclerView?.layoutManager = LinearLayoutManager(this)
        projectRecyclerView?.adapter = robotProjectAdapter
        projectTouchHelper = ItemTouchHelper(createProjectDragCallback())
        projectTouchHelper.attachToRecyclerView(projectRecyclerView)

        findViewById<ImageView>(R.id.btnAddProject)?.setOnClickListener {
            val newProject = RobotProjectItem("Robot Project ${robotProjectList.size + 1}")
            robotProjectList.add(newProject)
            robotProjectAdapter.notifyItemInserted(robotProjectList.size - 1)
            storage.saveRobotProjects(robotProjectList)
        }

        findViewById<ImageView>(R.id.btnDeleteProject)?.setOnClickListener {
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
                Toast.makeText(this, "Select projects to delete", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<LinearLayout>(R.id.btnBackToProjects)?.setOnClickListener {
            projectListContainer.visibility = View.VISIBLE
            projectDetailsContainer.visibility = View.GONE
            currentOpenedProjectIndex = -1
        }

        findViewById<Button>(R.id.btnIncVerticalServo)?.setOnClickListener {
            if (currentOpenedProjectIndex in robotProjectList.indices) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.verticalServoCount < HardwareProtocol.MAX_SERVOS_PER_AXIS) {
                    proj.verticalServoCount++
                    updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                    storage.saveRobotProjects(robotProjectList)
                } else {
                    Toast.makeText(
                        this,
                        getString(R.string.msg_max_vertical_servos_limit),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        findViewById<Button>(R.id.btnDecVerticalServo)?.setOnClickListener {
            if (currentOpenedProjectIndex in robotProjectList.indices) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.verticalServoCount > 0) proj.verticalServoCount--
                updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                storage.saveRobotProjects(robotProjectList)
            }
        }

        findViewById<Button>(R.id.btnIncHorizontalServo)?.setOnClickListener {
            if (currentOpenedProjectIndex in robotProjectList.indices) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.horizontalServoCount < HardwareProtocol.MAX_SERVOS_PER_AXIS) {
                    proj.horizontalServoCount++
                    updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                    storage.saveRobotProjects(robotProjectList)
                } else {
                    Toast.makeText(
                        this,
                        getString(R.string.msg_max_horizontal_servos_limit),
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        findViewById<Button>(R.id.btnDecHorizontalServo)?.setOnClickListener {
            if (currentOpenedProjectIndex in robotProjectList.indices) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.horizontalServoCount > 0) proj.horizontalServoCount--
                updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                storage.saveRobotProjects(robotProjectList)
            }
        }

        findViewById<Button>(R.id.btnIncLed)?.setOnClickListener {
            if (currentOpenedProjectIndex in robotProjectList.indices) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.ledCount < HardwareProtocol.MAX_SERVOS_PER_AXIS) {
                    proj.ledCount++
                    updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                    storage.saveRobotProjects(robotProjectList)
                } else {
                    Toast.makeText(this, "Maximum 15 LEDs allowed per project.", Toast.LENGTH_SHORT).show()
                }
            }
        }

        findViewById<Button>(R.id.btnDecLed)?.setOnClickListener {
            if (currentOpenedProjectIndex in robotProjectList.indices) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.ledCount > 0) proj.ledCount--
                updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                storage.saveRobotProjects(robotProjectList)
            }
        }

        findViewById<Button>(R.id.btnPlayProject)?.setOnClickListener {
            if (currentOpenedProjectIndex in robotProjectList.indices) {
                storage.saveRobotProjects(robotProjectList)
                val playIntent = Intent(this, CarControlActivity::class.java)
                playIntent.putExtra("PROJECT_INDEX", currentOpenedProjectIndex)
                playIntent.putExtra("SHOW_SERVO_LED_BUTTON", true)
                startActivity(playIntent)
            }
        }

        val targetIndex = intent.getIntExtra("PROJECT_INDEX", -1)
        if (targetIndex in robotProjectList.indices) {
            openProjectDetails(targetIndex)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun openProjectDetails(index: Int) {
        if (index !in robotProjectList.indices) return
        currentOpenedProjectIndex = index
        val project = robotProjectList[index]
        txtCurrentProjectTitle.text = project.name

        val txtVerticalServoCount = findViewById<TextView>(R.id.txtVerticalServoCount)
        val txtHorizontalServoCount = findViewById<TextView>(R.id.txtHorizontalServoCount)
        val txtLedCount = findViewById<TextView>(R.id.txtLedCount)

        updateCountsUI(project, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)

        projectListContainer.visibility = View.GONE
        projectDetailsContainer.visibility = View.VISIBLE
    }

    @SuppressLint("SetTextI18n")
    private fun updateCountsUI(
        proj: RobotProjectItem,
        txtVert: TextView?,
        txtHoriz: TextView?,
        txtLed: TextView?
    ) {
        txtVert?.text = "Configured Vertical Servos: ${proj.verticalServoCount}"
        txtHoriz?.text = "Configured Horizontal Servos: ${proj.horizontalServoCount}"
        txtLed?.text = "Configured LEDs: ${proj.ledCount}"
    }

    private fun showRenameProjectDialog(index: Int) {
        if (index !in robotProjectList.indices) return
        val et = EditText(this)
        et.setText(robotProjectList[index].name)
        AlertDialog.Builder(this)
            .setTitle("Rename Project")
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

    private fun createProjectDragCallback() =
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
}

class RobotProjectAdapter(
    val list: MutableList<RobotProjectItem>,
    val onDragStart: (RecyclerView.ViewHolder) -> Unit,
    val onProjectClick: (Int) -> Unit,
    val onProjectLongClick: (Int) -> Unit
) : RecyclerView.Adapter<RobotProjectAdapter.RobotProjectViewHolder>() {

    class RobotProjectViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txt: TextView = itemView.findViewById(R.id.txtProjectName)
        val chk: CheckBox = itemView.findViewById(R.id.chkProjectSelect)
        val drag: ImageView = itemView.findViewById(R.id.imgProjectDragHandle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = RobotProjectViewHolder(
        LayoutInflater.from(parent.context).inflate(R.layout.item_robot_project, parent, false)
    )

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: RobotProjectViewHolder, position: Int) {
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
