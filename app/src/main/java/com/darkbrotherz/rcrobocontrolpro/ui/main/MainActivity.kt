package com.darkbrotherz.rcrobocontrolpro.ui.main

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import androidx.viewpager2.adapter.FragmentStateAdapter
import androidx.viewpager2.widget.ViewPager2
import com.darkbrotherz.rcrobocontrolpro.R
import com.darkbrotherz.rcrobocontrolpro.core.permissions.PermissionHelper
import com.darkbrotherz.rcrobocontrolpro.core.transport.BluetoothManager
import com.darkbrotherz.rcrobocontrolpro.ui.common.applyBottomSystemBarMarginInset
import com.darkbrotherz.rcrobocontrolpro.ui.community.CommunityFragment
import com.darkbrotherz.rcrobocontrolpro.ui.control.JoystickFragment
import com.darkbrotherz.rcrobocontrolpro.ui.home.HomeFragment
import com.darkbrotherz.rcrobocontrolpro.ui.learning.LearningFragment
import com.darkbrotherz.rcrobocontrolpro.ui.shop.ShopFragment

class MainActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private lateinit var tabMainShop: ImageView
    private lateinit var tabMainCommunity: ImageView
    private lateinit var tabMainHome: ImageView
    private lateinit var tabMainLearning: ImageView
    private lateinit var tabMainJoystick: ImageView

    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.isEmpty()) return@registerForActivityResult
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            Toast.makeText(this, getString(R.string.msg_bt_permission_granted), Toast.LENGTH_SHORT).show()
            startBluetoothServerIfAllowed()
        } else {
            Toast.makeText(this, getString(R.string.msg_bt_permission_required), Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<View>(R.id.bottomNavCard)?.applyBottomSystemBarMarginInset()

        viewPager = findViewById(R.id.mainViewPager)
        tabMainShop = findViewById(R.id.tabMainShop)
        tabMainCommunity = findViewById(R.id.tabMainCommunity)
        tabMainHome = findViewById(R.id.tabMainHome)
        tabMainLearning = findViewById(R.id.tabMainLearning)
        tabMainJoystick = findViewById(R.id.tabMainJoystick)

        viewPager.isUserInputEnabled = false

        viewPager.adapter = object : FragmentStateAdapter(this) {
            override fun getItemCount(): Int = 5
            override fun createFragment(position: Int): Fragment {
                return when (position) {
                    0 -> ShopFragment()
                    1 -> CommunityFragment()
                    2 -> HomeFragment()
                    3 -> LearningFragment()
                    4 -> JoystickFragment()
                    else -> Fragment()
                }
            }
        }

        tabMainShop.setOnClickListener { showComingSoon() }
        tabMainCommunity.setOnClickListener { showComingSoon() }
        tabMainHome.setOnClickListener { showComingSoon() }
        tabMainLearning.setOnClickListener { showComingSoon() }
        tabMainJoystick.setOnClickListener { viewPager.currentItem = 4 }

        disableTab(tabMainShop)
        disableTab(tabMainCommunity)
        disableTab(tabMainHome)
        disableTab(tabMainLearning)

        viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                updateTabUI(position)
            }
        })

        viewPager.currentItem = 4
        checkAndRequestPermissions()
    }

    fun navigateToControlTab() {
        if (::viewPager.isInitialized) {
            viewPager.currentItem = 4
        }
    }

    private fun showComingSoon() {
        Toast.makeText(this, getString(R.string.msg_coming_soon), Toast.LENGTH_SHORT).show()
    }

    private fun disableTab(tab: ImageView) {
        tab.alpha = 0.4f
    }

    private fun updateTabUI(selectedPosition: Int) {
        val selectedTab = when (selectedPosition) {
            0 -> tabMainShop
            1 -> tabMainCommunity
            2 -> tabMainHome
            3 -> tabMainLearning
            4 -> tabMainJoystick
            else -> tabMainHome
        }

        val allTabs = arrayOf(tabMainShop, tabMainCommunity, tabMainHome, tabMainLearning, tabMainJoystick)

        for (tab in allTabs) {
            if (tab == selectedTab) {
                val activeBg = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 60f
                    setColor(Color.parseColor("#17C3B2"))
                    setStroke(4, Color.parseColor("#00FF00"))
                }
                tab.background = activeBg
                tab.setColorFilter(Color.parseColor("#000000"))
            } else {
                tab.background = null
                tab.setColorFilter(Color.parseColor("#80FFFFFF"))
            }

            if (tab == tabMainShop || tab == tabMainCommunity || tab == tabMainHome || tab == tabMainLearning) {
                tab.alpha = 0.4f
            } else {
                tab.alpha = 1.0f
            }
        }
    }

    private fun checkAndRequestPermissions() {
        val permissions = PermissionHelper.requiredBluetoothPermissions()
        if (permissions.isEmpty() || PermissionHelper.hasBluetoothConnectPermission(this)) {
            startBluetoothServerIfAllowed()
        } else {
            requestPermissionLauncher.launch(permissions)
        }
    }

    private fun startBluetoothServerIfAllowed() {
        BluetoothManager.startServerListener(this) { deviceName ->
            Toast.makeText(
                this,
                getString(R.string.msg_connected_to_device, deviceName),
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
