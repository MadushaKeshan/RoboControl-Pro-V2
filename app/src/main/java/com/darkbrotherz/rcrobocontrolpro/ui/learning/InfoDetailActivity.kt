package com.darkbrotherz.rcrobocontrolpro.ui.learning

import android.os.Bundle
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.ui.common.applySystemBarPaddingInsets

class InfoDetailActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_info_detail)

        findViewById<ViewGroup>(android.R.id.content).getChildAt(0)?.applySystemBarPaddingInsets()

        val tag = intent.getStringExtra("TAG")
        val title = intent.getStringExtra("TITLE")
        val content = intent.getStringExtra("CONTENT")
        val user = intent.getStringExtra("USER")
        val time = intent.getStringExtra("TIME")

        findViewById<TextView>(R.id.txtDetailTag).text = tag
        findViewById<TextView>(R.id.txtDetailTitle).text = title
        findViewById<TextView>(R.id.txtDetailContent).text = content
        findViewById<TextView>(R.id.txtDetailUser).text = user
        findViewById<TextView>(R.id.txtDetailTime).text = time

        findViewById<ImageView>(R.id.btnBack).setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
    }
}
