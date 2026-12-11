package com.darkbrotherz.rcrobocontrolpro.ui.control

import android.os.Bundle
import android.view.ViewGroup
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.ui.common.applySystemBarPaddingInsets

class CodeGuideActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_code_guide)

        findViewById<ViewGroup>(android.R.id.content).getChildAt(0)?.applySystemBarPaddingInsets()

        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }
}
