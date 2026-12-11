package com.darkbrotherz.rcrobocontrolpro.data.model

import android.graphics.Color

data class LedItem(
    var name: String,
    var isSelected: Boolean = false,
    var isSwitchedOn: Boolean = false,
    var shortId: String = ""
)

data class ProjectItem(
    var name: String,
    var isSelected: Boolean = false,
    var ledList: MutableList<LedItem> = mutableListOf(),
    var rgbColor: Int = Color.WHITE
)

data class LedState(
    val red: Int,
    val green: Int,
    val blue: Int,
    val brightness: Int,
    val activeLedIds: List<String>
)
