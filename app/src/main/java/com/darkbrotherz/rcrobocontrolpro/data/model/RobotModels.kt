package com.darkbrotherz.rcrobocontrolpro.data.model

data class HardwareModuleConfig(
    var title: String,
    var shortId: String
)

enum class HardwareModuleType {
    VERTICAL_SERVO,
    HORIZONTAL_SERVO,
    LED
}

data class RobotProjectItem(
    var name: String,
    var isSelected: Boolean = false,
    var verticalServoCount: Int = 1,
    var horizontalServoCount: Int = 1,
    var ledCount: Int = 1,
    var customButtonCount: Int = 1,
    var verticalServos: MutableList<HardwareModuleConfig> = mutableListOf(),
    var horizontalServos: MutableList<HardwareModuleConfig> = mutableListOf(),
    var leds: MutableList<HardwareModuleConfig> = mutableListOf()
)
