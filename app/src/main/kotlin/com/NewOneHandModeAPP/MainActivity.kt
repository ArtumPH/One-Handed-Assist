package com.NewOneHandModeAPP

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import com.google.android.material.switchmaterial.SwitchMaterial

class MainActivity : AppCompatActivity() {
    
    private lateinit var statusIndicator: ImageView
    private lateinit var statusBadge: TextView
    private lateinit var accessibilitySwitch: SwitchMaterial
    private lateinit var overlaySwitch: SwitchMaterial
    private lateinit var serviceButton: Button
    private lateinit var tutorialButton: Button
    private lateinit var languageButton: Button
    private lateinit var versionText: TextView
    
    private lateinit var languageManager: LanguageManager
    private var disclosureDialog: AlertDialog? = null
    
    companion object {
        private const val OVERLAY_PERMISSION_REQUEST_CODE = 1001
        private const val PREFS_NAME = "OneHandModePrefs"
        private const val DISCLOSURE_AGREED_KEY = "disclosure_agreed"
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        languageManager = LanguageManager.getInstance()
        languageManager.initializeLanguage(this)
        
        super.onCreate(savedInstanceState)
        
        // 设置状态栏和窗口配置，确保每次onCreate都执行（包括recreate后）
        setupWindow()
        
        setContentView(R.layout.activity_main)
        
        // 设置顶部padding，避免内容被状态栏遮挡
        val rootLayout = findViewById<androidx.constraintlayout.widget.ConstraintLayout>(R.id.rootLayout)
        val padding16dp = (16 * resources.displayMetrics.density).toInt()
        rootLayout?.setPadding(
            padding16dp,
            getStatusBarHeight() + padding16dp,
            padding16dp,
            padding16dp
        )
        
        initViews()
        setupClickListeners()
        updateStatus()
    }
    
    private fun setupWindow() {
        // 让内容延伸到状态栏下方
        WindowCompat.setDecorFitsSystemWindows(window, false)
        
        // 设置状态栏颜色为背景色，避免出现白色条
        window.statusBarColor = ContextCompat.getColor(this, R.color.gray_background)
        
        // 设置状态栏图标为深色（因为背景是浅色）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val decorView = window.decorView
            var flags = decorView.systemUiVisibility
            flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            decorView.systemUiVisibility = flags
        }
    }
    
    private fun getStatusBarHeight(): Int {
        var result = 0
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        if (resourceId > 0) {
            result = resources.getDimensionPixelSize(resourceId)
        }
        return result
    }
    
    override fun onResume() {
        super.onResume()
        updateStatus()
        // 检查并显示披露声明
        checkAndShowDisclosure()
    }
    
    private fun initViews() {
        statusIndicator = findViewById(R.id.statusIndicator)
        statusBadge = findViewById(R.id.statusBadge)
        accessibilitySwitch = findViewById(R.id.accessibilitySwitch)
        overlaySwitch = findViewById(R.id.overlaySwitch)
        serviceButton = findViewById(R.id.serviceButton)
        tutorialButton = findViewById(R.id.tutorialButton)
        languageButton = findViewById(R.id.languageButton)
        versionText = findViewById(R.id.versionText)
        
        // 设置版本号
        try {
            val versionName = packageManager.getPackageInfo(packageName, 0).versionName
            versionText.text = "• ${getString(R.string.version)} $versionName"
        } catch (e: Exception) {
            versionText.text = "• ${getString(R.string.version)} 1.2"
        }
    }
    
    private fun setupClickListeners() {
        // 无障碍服务开关
        accessibilitySwitch.setOnCheckedChangeListener { _, isChecked ->
            // 避免循环触发，只在用户操作时响应
            if (isChecked != isAccessibilityServiceEnabled()) {
                openAccessibilitySettings()
            }
        }
        
        // 悬浮窗权限开关
        overlaySwitch.setOnCheckedChangeListener { _, isChecked ->
            // 避免循环触发，只在用户操作时响应
            if (isChecked != isOverlayPermissionGranted()) {
                requestOverlayPermission()
            }
        }
        
        // 服务按钮
        serviceButton.setOnClickListener {
            if (isServiceRunning()) {
                stopService()
            } else {
                startService()
            }
        }
        
        // 教程按钮
        tutorialButton.setOnClickListener {
            showTutorialDialog()
        }
        
        // 语言按钮
        languageButton.setOnClickListener {
            switchLanguage()
        }
    }
    
    private fun openAccessibilitySettings() {
        // 直接跳转到无障碍设置
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        startActivity(intent)
    }
    
    private fun checkAndShowDisclosure() {
        // 如果用户已经同意，不显示对话框
        if (hasUserAgreedToDisclosure()) {
            return
        }
        
        // 如果对话框已经显示，直接返回
        if (disclosureDialog?.isShowing == true) {
            return
        }
        
        // 显示披露声明对话框
        showAccessibilityDisclosure()
    }
    
    private fun showAccessibilityDisclosure() {
        // 如果对话框已经显示，直接返回
        if (disclosureDialog?.isShowing == true) {
            return
        }
        
        // 创建并显示对话框
        disclosureDialog = AlertDialog.Builder(this)
            .setTitle(R.string.accessibility_disclosure_title)
            .setMessage(R.string.accessibility_disclosure_message)
            .setPositiveButton(R.string.accessibility_disclosure_agree) { _, _ ->
                // 用户同意后，保存同意状态
                setUserAgreedToDisclosure(true)
            }
            .setNegativeButton(R.string.accessibility_disclosure_cancel) { _, _ ->
                // 用户点击退出，直接退出应用
                finish()
            }
            .setCancelable(false) // 不允许通过返回键关闭，必须明确选择
            .setOnDismissListener {
                // 对话框关闭时清除引用
                disclosureDialog = null
            }
            .show()
    }
    
    private fun hasUserAgreedToDisclosure(): Boolean {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(DISCLOSURE_AGREED_KEY, false)
    }
    
    private fun setUserAgreedToDisclosure(agreed: Boolean) {
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(DISCLOSURE_AGREED_KEY, agreed).apply()
    }
    
    private fun requestOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!Settings.canDrawOverlays(this)) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                startActivityForResult(intent, OVERLAY_PERMISSION_REQUEST_CODE)
            }
        }
    }
    
    private fun startService() {
        if (isAccessibilityServiceEnabled() && isOverlayPermissionGranted()) {
            // 如果服务正在运行，显示悬浮窗
            if (OneHandAccessibilityService.isRunning) {
                OneHandAccessibilityService.showFloatingView()
            } else {
                // 如果服务未运行，尝试启动服务（虽然无障碍服务不能通过startService启动）
                val intent = Intent(this, OneHandAccessibilityService::class.java)
                startService(intent)
            }
            updateStatus()
        }
    }
    
    private fun stopService() {
        // 如果服务正在运行，隐藏悬浮窗
        if (OneHandAccessibilityService.isRunning) {
            OneHandAccessibilityService.hideFloatingView()
        }
        updateStatus()
    }
    
    private fun isAccessibilityServiceEnabled(): Boolean {
        val accessibilityEnabled = Settings.Secure.getInt(
            contentResolver,
            Settings.Secure.ACCESSIBILITY_ENABLED, 0
        )
        
        if (accessibilityEnabled == 1) {
            val service = "${packageName}/${OneHandAccessibilityService::class.java.name}"
            val settingValue = Settings.Secure.getString(
                contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            return settingValue?.contains(service) == true
        }
        return false
    }
    
    private fun isOverlayPermissionGranted(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            Settings.canDrawOverlays(this)
        } else {
            true
        }
    }
    
    private fun isServiceRunning(): Boolean {
        // 检查服务是否运行且悬浮窗是否可见
        return OneHandAccessibilityService.isRunning && OneHandAccessibilityService.isFloatingViewVisible
    }
    
    private fun updateStatus() {
        val accessibilityEnabled = isAccessibilityServiceEnabled()
        val overlayGranted = isOverlayPermissionGranted()
        val serviceRunning = isServiceRunning()
        
        // 更新开关状态（先移除监听器避免触发）
        accessibilitySwitch.setOnCheckedChangeListener(null)
        accessibilitySwitch.isChecked = accessibilityEnabled
        accessibilitySwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isAccessibilityServiceEnabled()) {
                openAccessibilitySettings()
            }
        }
        
        overlaySwitch.setOnCheckedChangeListener(null)
        overlaySwitch.isChecked = overlayGranted
        overlaySwitch.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked != isOverlayPermissionGranted()) {
                requestOverlayPermission()
            }
        }
        
        // 更新服务按钮
        serviceButton.text = if (serviceRunning) getString(R.string.stop_service) else getString(R.string.start_service)
        // 根据服务状态设置按钮颜色：运行中（停止服务）为红色，停止（启动服务）为蓝色
        serviceButton.backgroundTintList = ContextCompat.getColorStateList(
            this,
            if (serviceRunning) R.color.red_button else R.color.blue_primary
        )
        
        // 更新状态指示器和标签
        if (serviceRunning) {
            statusIndicator.setImageResource(R.drawable.status_indicator_running)
            statusBadge.text = getString(R.string.running)
            statusBadge.setTextColor(ContextCompat.getColor(this, R.color.green_status))
            statusBadge.setBackgroundResource(R.drawable.status_badge_background)
        } else {
            statusIndicator.setImageResource(R.drawable.status_indicator_stopped)
            statusBadge.text = getString(R.string.stopped)
            statusBadge.setTextColor(ContextCompat.getColor(this, R.color.gray_text))
            statusBadge.setBackgroundResource(R.drawable.status_badge_background)
        }
    }
    
    private fun showTutorialDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_tutorial, null)
        val dialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(true)
            .create()
        
        dialogView.findViewById<Button>(R.id.btnCloseTutorial).setOnClickListener {
            dialog.dismiss()
        }
        
        dialog.show()
    }
    
    private fun switchLanguage() {
        languageManager.switchLanguage(this)
        recreate() // 重新创建Activity以应用新语言
    }
    
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == OVERLAY_PERMISSION_REQUEST_CODE) {
            updateStatus()
        }
    }
} 