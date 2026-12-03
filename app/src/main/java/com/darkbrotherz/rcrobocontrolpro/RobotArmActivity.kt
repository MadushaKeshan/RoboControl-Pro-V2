package com.darkbrotherz.rcrobocontrolpro

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import org.json.JSONArray
import org.json.JSONObject
import java.util.Collections

/**
 * Modular Custom Arduino Project Setup Controller
 * Allows choosing hardware quantities (Vertical Servos, Horizontal Servos, LEDs, Custom Buttons) with + and - buttons.
 */
class RobotArmActivity : AppCompatActivity() {

    private lateinit var sharedPreferences: SharedPreferences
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

        sharedPreferences = getSharedPreferences("RoboControlRobotProjects", Context.MODE_PRIVATE)

        // Back Button
        findViewById<ImageView>(R.id.btnBack)?.setOnClickListener {
            finish()
        }

        // View References
        projectListContainer = findViewById(R.id.projectListContainer)
        projectDetailsContainer = findViewById(R.id.projectDetailsContainer)
        txtCurrentProjectTitle = findViewById(R.id.txtCurrentProjectTitle)

        val projectRecyclerView = findViewById<RecyclerView>(R.id.projectRecyclerView)

        val txtVerticalServoCount = findViewById<TextView>(R.id.txtVerticalServoCount)
        val txtHorizontalServoCount = findViewById<TextView>(R.id.txtHorizontalServoCount)
        val txtLedCount = findViewById<TextView>(R.id.txtLedCount)

        loadProjectsData()

        // Projects List Adapter & Touch Helper
        robotProjectAdapter = RobotProjectAdapter(
            robotProjectList,
            { projectTouchHelper.startDrag(it) },
            { saveProjectsData() },
            { openProjectDetails(it) },
            { showRenameProjectDialog(it) }
        )
        projectRecyclerView?.layoutManager = LinearLayoutManager(this)
        projectRecyclerView?.adapter = robotProjectAdapter
        projectTouchHelper = ItemTouchHelper(createProjectDragCallback())
        projectTouchHelper.attachToRecyclerView(projectRecyclerView)

        // Project Creation (+) and Deletion (-)
        findViewById<ImageView>(R.id.btnAddProject)?.setOnClickListener {
            val newProject = RobotProjectItem("Robot Project ${robotProjectList.size + 1}")
            robotProjectList.add(newProject)
            robotProjectAdapter.notifyItemInserted(robotProjectList.size - 1)
            saveProjectsData()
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
                saveProjectsData()
            } else {
                Toast.makeText(this, "Select projects to delete", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<LinearLayout>(R.id.btnBackToProjects)?.setOnClickListener {
            projectListContainer.visibility = View.VISIBLE
            projectDetailsContainer.visibility = View.GONE
            currentOpenedProjectIndex = -1
        }

        // 1. Vertical Servo Counter (+ / -) [Max 15]
        findViewById<Button>(R.id.btnIncVerticalServo)?.setOnClickListener {
            if (currentOpenedProjectIndex != -1) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.verticalServoCount < 15) {
                    proj.verticalServoCount++
                    updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                    saveProjectsData()
                } else {
                    Toast.makeText(this, "එක් ව්‍යාපෘතියකට එක් කළ හැක්කේ උපරිම Vertical Servo 15ක් පමණි!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        findViewById<Button>(R.id.btnDecVerticalServo)?.setOnClickListener {
            if (currentOpenedProjectIndex != -1) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.verticalServoCount > 0) proj.verticalServoCount--
                updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                saveProjectsData()
            }
        }

        // 2. Horizontal Servo Counter (+ / -) [Max 15]
        findViewById<Button>(R.id.btnIncHorizontalServo)?.setOnClickListener {
            if (currentOpenedProjectIndex != -1) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.horizontalServoCount < 15) {
                    proj.horizontalServoCount++
                    updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                    saveProjectsData()
                } else {
                    Toast.makeText(this, "එක් ව්‍යාපෘතියකට එක් කළ හැක්කේ උපරිම Horizontal Servo 15ක් පමණි!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        findViewById<Button>(R.id.btnDecHorizontalServo)?.setOnClickListener {
            if (currentOpenedProjectIndex != -1) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.horizontalServoCount > 0) proj.horizontalServoCount--
                updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                saveProjectsData()
            }
        }

        // 3. LED Counter (+ / -)
        findViewById<Button>(R.id.btnIncLed)?.setOnClickListener {
            if (currentOpenedProjectIndex != -1) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                proj.ledCount++
                updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                saveProjectsData()
            }
        }

        findViewById<Button>(R.id.btnDecLed)?.setOnClickListener {
            if (currentOpenedProjectIndex != -1) {
                val proj = robotProjectList[currentOpenedProjectIndex]
                if (proj.ledCount > 0) proj.ledCount--
                updateCountsUI(proj, txtVerticalServoCount, txtHorizontalServoCount, txtLedCount)
                saveProjectsData()
            }
        }

        // 4. Big PLAY / START CONTROL Button -> Launches CarControlActivity
        findViewById<Button>(R.id.btnPlayProject)?.setOnClickListener {
            if (currentOpenedProjectIndex != -1) {
                saveProjectsData()
                val playIntent = Intent(this, CarControlActivity::class.java)
                playIntent.putExtra("PROJECT_INDEX", currentOpenedProjectIndex)
                playIntent.putExtra("SHOW_SERVO_LED_BUTTON", true)
                startActivity(playIntent)
            }
        }

        // Check if intent contains PROJECT_INDEX to open automatically
        val targetIndex = intent.getIntExtra("PROJECT_INDEX", -1)
        if (targetIndex in 0 until robotProjectList.size) {
            openProjectDetails(targetIndex)
        }
    }

    @SuppressLint("SetTextI18n")
    private fun openProjectDetails(index: Int) {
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
        txtVert: TextView?, txtHoriz: TextView?, txtLed: TextView?
    ) {
        txtVert?.text = "Configured Vertical Servos: ${proj.verticalServoCount}"
        txtHoriz?.text = "Configured Horizontal Servos: ${proj.horizontalServoCount}"
        txtLed?.text = "Configured LEDs: ${proj.ledCount}"
    }

    private fun showRenameProjectDialog(index: Int) {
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
                    saveProjectsData()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun loadProjectsData() {
        val jsonString = sharedPreferences.getString("robot_projects_json", null)
        if (jsonString != null) {
            try {
                robotProjectList.clear()
                val jsonArray = JSONArray(jsonString)
                for (i in 0 until jsonArray.length()) {
                    val projectJson = jsonArray.getJSONObject(i)
                    val project = RobotProjectItem(
                        name = projectJson.getString("name"),
                        verticalServoCount = projectJson.optInt("verticalServoCount", 1),
                        horizontalServoCount = projectJson.optInt("horizontalServoCount", 1),
                        ledCount = projectJson.optInt("ledCount", 1),
                        customButtonCount = projectJson.optInt("customButtonCount", 1)
                    )
                    robotProjectList.add(project)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun saveProjectsData() {
        try {
            val jsonArray = JSONArray()
            for (project in robotProjectList) {
                val projectJson = JSONObject()
                projectJson.put("name", project.name)
                projectJson.put("verticalServoCount", project.verticalServoCount)
                projectJson.put("horizontalServoCount", project.horizontalServoCount)
                projectJson.put("ledCount", project.ledCount)
                projectJson.put("customButtonCount", project.customButtonCount)
                jsonArray.put(projectJson)
            }
            sharedPreferences.edit().putString("robot_projects_json", jsonArray.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun createProjectDragCallback() = object : ItemTouchHelper.SimpleCallback(ItemTouchHelper.UP or ItemTouchHelper.DOWN, 0) {
        override fun onMove(r: RecyclerView, v: RecyclerView.ViewHolder, t: RecyclerView.ViewHolder): Boolean {
            Collections.swap(robotProjectList, v.adapterPosition, t.adapterPosition)
            robotProjectAdapter.notifyItemMoved(v.adapterPosition, t.adapterPosition)
            return true
        }
        override fun onSwiped(v: RecyclerView.ViewHolder, d: Int) {}
    }
}

// Data Model
data class RobotProjectItem(
    var name: String,
    var isSelected: Boolean = false,
    var verticalServoCount: Int = 1,
    var horizontalServoCount: Int = 1,
    var ledCount: Int = 1,
    var customButtonCount: Int = 1
)

// Project Adapter
class RobotProjectAdapter(
    val list: MutableList<RobotProjectItem>,
    val onDragStart: (RecyclerView.ViewHolder) -> Unit,
    val onDataChanged: () -> Unit,
    val onProjectClick: (Int) -> Unit,
    val onProjectLongClick: (Int) -> Unit
) : RecyclerView.Adapter<RobotProjectAdapter.RobotProjectViewHolder>() {

    class RobotProjectViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txt: TextView = itemView.findViewById(R.id.txtProjectName)
        val chk: CheckBox = itemView.findViewById(R.id.chkProjectSelect)
        val drag: ImageView = itemView.findViewById(R.id.imgProjectDragHandle)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        RobotProjectViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_robot_project, parent, false))

    @SuppressLint("ClickableViewAccessibility")
    override fun onBindViewHolder(holder: RobotProjectViewHolder, position: Int) {
        val item = list[position]
        holder.txt.text = item.name
        holder.chk.setOnCheckedChangeListener(null)
        holder.chk.isChecked = item.isSelected
        holder.chk.setOnCheckedChangeListener { _, isChecked -> item.isSelected = isChecked }
        holder.itemView.setOnClickListener { onProjectClick(position) }
        holder.itemView.setOnLongClickListener { onProjectLongClick(position); true }
        holder.drag.setOnTouchListener { _, event -> if (event.action == MotionEvent.ACTION_DOWN) onDragStart(holder); false }
    }

    override fun getItemCount() = list.size
}
