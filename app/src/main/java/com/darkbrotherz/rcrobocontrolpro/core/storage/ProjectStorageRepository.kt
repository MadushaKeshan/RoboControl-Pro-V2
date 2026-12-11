package com.darkbrotherz.rcrobocontrolpro.core.storage

import android.content.Context
import android.graphics.Color
import com.darkbrotherz.rcrobocontrolpro.data.model.HardwareModuleConfig
import com.darkbrotherz.rcrobocontrolpro.data.model.HardwareModuleType
import com.darkbrotherz.rcrobocontrolpro.data.model.LedItem
import com.darkbrotherz.rcrobocontrolpro.data.model.ProjectItem
import com.darkbrotherz.rcrobocontrolpro.data.model.RobotProjectItem
import org.json.JSONArray
import org.json.JSONObject

/**
 * Centralized SharedPreferences repository for LED projects and Robot hardware projects.
 */
class ProjectStorageRepository(context: Context) {

    private val appContext = context.applicationContext
    private val ledPrefs = appContext.getSharedPreferences(PREFS_LED, Context.MODE_PRIVATE)
    private val robotPrefs = appContext.getSharedPreferences(PREFS_ROBOT, Context.MODE_PRIVATE)

    fun loadLedProjects(): MutableList<ProjectItem> {
        val result = mutableListOf<ProjectItem>()
        val jsonString = ledPrefs.getString(KEY_LED_PROJECTS, null) ?: return result
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val projectJson = jsonArray.getJSONObject(i)
                val project = ProjectItem(
                    name = projectJson.getString("name"),
                    rgbColor = projectJson.optInt("rgbColor", Color.WHITE)
                )
                val ledArray = projectJson.optJSONArray("ledList") ?: JSONArray()
                for (j in 0 until ledArray.length()) {
                    val ledJson = ledArray.getJSONObject(j)
                    val savedShortId = ledJson.optString("shortId", "")
                    val shortId = if (savedShortId.isNotEmpty()) savedShortId else "LED${j + 1}"
                    project.ledList.add(
                        LedItem(
                            name = ledJson.getString("name"),
                            isSwitchedOn = ledJson.optBoolean("isSwitchedOn", false),
                            shortId = shortId
                        )
                    )
                }
                result.add(project)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    fun saveLedProjects(projects: List<ProjectItem>) {
        try {
            val jsonArray = JSONArray()
            for (project in projects) {
                val projectJson = JSONObject()
                projectJson.put("name", project.name)
                projectJson.put("rgbColor", project.rgbColor)
                val ledArray = JSONArray()
                project.ledList.forEachIndexed { index, led ->
                    val ledJson = JSONObject()
                    ledJson.put("name", led.name)
                    ledJson.put("isSwitchedOn", led.isSwitchedOn)
                    val shortId = if (led.shortId.isNotEmpty()) led.shortId else "LED${index + 1}"
                    ledJson.put("shortId", shortId)
                    ledArray.put(ledJson)
                }
                projectJson.put("ledList", ledArray)
                jsonArray.put(projectJson)
            }
            ledPrefs.edit().putString(KEY_LED_PROJECTS, jsonArray.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun loadRobotProjects(): MutableList<RobotProjectItem> {
        val result = mutableListOf<RobotProjectItem>()
        val jsonString = robotPrefs.getString(KEY_ROBOT_PROJECTS, null) ?: return result
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val projectJson = jsonArray.getJSONObject(i)
                val project = RobotProjectItem(
                    name = projectJson.getString("name"),
                    verticalServoCount = projectJson.optInt("verticalServoCount", 1),
                    horizontalServoCount = projectJson.optInt("horizontalServoCount", 1),
                    ledCount = projectJson.optInt("ledCount", 1),
                    customButtonCount = projectJson.optInt("customButtonCount", 1),
                    verticalServos = parseModuleList(projectJson.optJSONArray("verticalServos")),
                    horizontalServos = parseModuleList(projectJson.optJSONArray("horizontalServos")),
                    leds = parseModuleList(projectJson.optJSONArray("leds"))
                )
                ensureModuleDefaults(project)
                result.add(project)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return result
    }

    fun saveRobotProjects(projects: List<RobotProjectItem>) {
        try {
            val jsonArray = JSONArray()
            for (project in projects) {
                ensureModuleDefaults(project)
                val projectJson = JSONObject()
                projectJson.put("name", project.name)
                projectJson.put("verticalServoCount", project.verticalServoCount)
                projectJson.put("horizontalServoCount", project.horizontalServoCount)
                projectJson.put("ledCount", project.ledCount)
                projectJson.put("customButtonCount", project.customButtonCount)
                projectJson.put("verticalServos", serializeModuleList(project.verticalServos))
                projectJson.put("horizontalServos", serializeModuleList(project.horizontalServos))
                projectJson.put("leds", serializeModuleList(project.leds))
                jsonArray.put(projectJson)
            }
            robotPrefs.edit().putString(KEY_ROBOT_PROJECTS, jsonArray.toString()).apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun updateRobotModuleConfig(
        projectIndex: Int,
        type: HardwareModuleType,
        moduleIndex: Int,
        newTitle: String,
        newShortId: String
    ) {
        val projects = loadRobotProjects()
        if (projectIndex !in projects.indices) return
        val project = projects[projectIndex]
        ensureModuleDefaults(project)

        val list = when (type) {
            HardwareModuleType.VERTICAL_SERVO -> project.verticalServos
            HardwareModuleType.HORIZONTAL_SERVO -> project.horizontalServos
            HardwareModuleType.LED -> project.leds
        }
        if (moduleIndex in list.indices) {
            list[moduleIndex].title = newTitle
            list[moduleIndex].shortId = newShortId
            saveRobotProjects(projects)
        }
    }

    fun ensureModuleDefaults(project: RobotProjectItem) {
        while (project.verticalServos.size < project.verticalServoCount) {
            val num = project.verticalServos.size + 1
            project.verticalServos.add(HardwareModuleConfig("Vertical Servo $num", "VV$num"))
        }
        while (project.horizontalServos.size < project.horizontalServoCount) {
            val num = project.horizontalServos.size + 1
            project.horizontalServos.add(HardwareModuleConfig("Horizontal Servo $num", "HV$num"))
        }
        while (project.leds.size < project.ledCount) {
            val num = project.leds.size + 1
            project.leds.add(HardwareModuleConfig("LED Light $num", "L$num"))
        }
    }

    private fun parseModuleList(array: JSONArray?): MutableList<HardwareModuleConfig> {
        val list = mutableListOf<HardwareModuleConfig>()
        if (array == null) return list
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            list.add(
                HardwareModuleConfig(
                    title = obj.optString("title", ""),
                    shortId = obj.optString("shortId", "")
                )
            )
        }
        return list
    }

    private fun serializeModuleList(list: List<HardwareModuleConfig>): JSONArray {
        val array = JSONArray()
        for (item in list) {
            array.put(
                JSONObject().apply {
                    put("title", item.title)
                    put("shortId", item.shortId)
                }
            )
        }
        return array
    }

    companion object {
        private const val PREFS_LED = "RoboControlAutoSave"
        private const val KEY_LED_PROJECTS = "projects_json"
        private const val PREFS_ROBOT = "RoboControlRobotProjects"
        private const val KEY_ROBOT_PROJECTS = "robot_projects_json"
    }
}
