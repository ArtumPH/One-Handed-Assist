package com.NewOneHandModeAPP

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.graphics.drawable.ShapeDrawable
import android.graphics.drawable.shapes.OvalShape
import android.graphics.Color
import android.util.Log
import android.view.ViewGroup
import android.view.WindowManager.LayoutParams
import kotlin.math.roundToInt

class OneHandAccessibilityService : AccessibilityService() {
    
    companion object {
        private const val TAG = "OneHandAccessibilityService"
        var isRunning = false
        var isFloatingViewVisible = false
        var serviceInstance: OneHandAccessibilityService? = null
        
        fun showFloatingView() {
            serviceInstance?.let { service ->
                if (service::floatingView.isInitialized) {
                    // 如果悬浮窗已创建，显示它们
                    service.floatingView.visibility = View.VISIBLE
                    service.smallCircleView.visibility = View.INVISIBLE
                    service.dragIndicatorView.visibility = View.INVISIBLE
                    isFloatingViewVisible = true
                    Log.d(TAG, "显示悬浮窗")
                } else {
                    // 如果悬浮窗未创建，创建它们
                    service.createFloatingView()
                    isFloatingViewVisible = true
                    Log.d(TAG, "创建并显示悬浮窗")
                }
            } ?: run {
                Log.w(TAG, "服务实例不存在，无法显示悬浮窗")
            }
        }
        
        fun hideFloatingView() {
            serviceInstance?.let { service ->
                if (service::floatingView.isInitialized) {
                    // 隐藏悬浮窗但不移除
                    service.floatingView.visibility = View.GONE
                    service.smallCircleView.visibility = View.GONE
                    service.dragIndicatorView.visibility = View.GONE
                    isFloatingViewVisible = false
                    Log.d(TAG, "隐藏悬浮窗")
                }
            } ?: run {
                Log.w(TAG, "服务实例不存在，无法隐藏悬浮窗")
            }
        }
    }
    
    private lateinit var windowManager: WindowManager
    private lateinit var floatingView: View
    private lateinit var smallCircleView: View
    private lateinit var layoutParams: WindowManager.LayoutParams
    private lateinit var dragIndicatorView: View  // 拖动指示器（横杠）
    
    private var isDragging = false
    private var isSmallCircleVisible = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var startTouchX = 0f
    private var startTouchY = 0f
    private var doubleTapTime = 0L
    private var lastTapTime = 0L
    
    private val handler = Handler(Looper.getMainLooper())
    private val multiplier = 2.0f // 移动倍数
    
    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d(TAG, "无障碍服务已连接")
        isRunning = true
        serviceInstance = this
        createFloatingView()
        
        // 无障碍服务已连接
        Log.d(TAG, "无障碍服务已连接，准备创建悬浮窗")
    }
    
    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "无障碍服务已销毁")
        isRunning = false
        isFloatingViewVisible = false
        serviceInstance = null
        removeFloatingView()
    }
    
    private fun createFloatingView() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        
        // 创建带外圈的大圆容器
        floatingView = createFloatingViewWithRing()
        
        // 创建小圆（跟随圆）- 带内部灰色圆环
        smallCircleView = createSmallCircleWithInnerRing()
        smallCircleView.visibility = View.INVISIBLE
        
        // 设置布局参数
        layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
        
        // 获取屏幕尺寸并设置大白圆在屏幕中央
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels
        
        layoutParams.gravity = Gravity.TOP or Gravity.START
        layoutParams.x = (screenWidth - 120) / 2  // 120是带外圈的容器直径
        layoutParams.y = (screenHeight - 120) / 2
        
        // 添加触摸监听器
        floatingView.setOnTouchListener { view, event ->
            handleTouchEvent(event)
            true
        }
        
        // 创建拖动指示器（横杠）
        dragIndicatorView = createDragIndicatorView()
        dragIndicatorView.visibility = View.INVISIBLE
        
        // 添加视图到窗口
        windowManager.addView(floatingView, layoutParams)
        windowManager.addView(smallCircleView, createSmallCircleLayoutParams())
        windowManager.addView(dragIndicatorView, createDragIndicatorLayoutParams())
        
        // 标记悬浮窗为可见
        isFloatingViewVisible = true
    }
    
    private fun createCircleView(size: Int, color: Int): View {
        val circleView = ImageView(this)
        val shape = ShapeDrawable(OvalShape())
        shape.paint.color = color
        shape.setIntrinsicWidth(size)
        shape.setIntrinsicHeight(size)
        circleView.background = shape
        return circleView
    }
    
    private fun createFloatingViewWithRing(): View {
        // 创建FrameLayout容器，尺寸为120x120（包含外圈）
        val container = FrameLayout(this)
        container.layoutParams = FrameLayout.LayoutParams(120, 120)
        
        // 1. 创建白色外圈（最外层，120px）
        val outerWhiteCircle = createCircleView(120, Color.WHITE)
        val outerParams = FrameLayout.LayoutParams(120, 120)
        outerParams.gravity = Gravity.CENTER
        container.addView(outerWhiteCircle, outerParams)
        
        // 2. 创建半透明灰色圆环（中间层，110px）
        val grayRing = createCircleView(110, Color.GRAY)
        grayRing.alpha = 0.5f  // 设置半透明
        val grayParams = FrameLayout.LayoutParams(110, 110)
        grayParams.gravity = Gravity.CENTER
        container.addView(grayRing, grayParams)
        
        // 3. 创建大白圆（核心，100px）
        val mainCircle = createCircleView(100, Color.WHITE)
        val mainParams = FrameLayout.LayoutParams(100, 100)
        mainParams.gravity = Gravity.CENTER
        container.addView(mainCircle, mainParams)
        
        return container
    }
    
    private fun createSmallCircleWithInnerRing(): View {
        // 创建FrameLayout容器，尺寸为25x25
        val container = FrameLayout(this)
        container.layoutParams = FrameLayout.LayoutParams(25, 25)
        
        // 1. 创建白色外圈（外层，25px）
        val outerWhiteCircle = createCircleView(25, Color.WHITE)
        val outerParams = FrameLayout.LayoutParams(25, 25)
        outerParams.gravity = Gravity.CENTER
        container.addView(outerWhiteCircle, outerParams)
        
        // 2. 创建灰色内圆环（中间层，19px）
        val grayInnerRing = createCircleView(19, Color.GRAY)
        val grayParams = FrameLayout.LayoutParams(19, 19)
        grayParams.gravity = Gravity.CENTER
        container.addView(grayInnerRing, grayParams)
        
        // 3. 创建白色内圆（最里面，14px）
        val innerWhiteCircle = createCircleView(14, Color.WHITE)
        val innerParams = FrameLayout.LayoutParams(14, 14)
        innerParams.gravity = Gravity.CENTER
        container.addView(innerWhiteCircle, innerParams)
        
        return container
    }
    
    private fun createSmallCircleLayoutParams(): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            // 小圆从大白圆中心开始（120px容器中，大白圆中心在+60px，25px小圆容器中心在+12.5px，所以左上角在+48px）
            x = layoutParams.x + 48
            y = layoutParams.y + 48
        }
    }
    
    private fun createDragIndicatorView(): View {
        val indicatorView = ImageView(this)
        val shape = ShapeDrawable(android.graphics.drawable.shapes.RectShape())
        shape.paint.color = Color.BLACK
        shape.setIntrinsicWidth(40)
        shape.setIntrinsicHeight(4)
        indicatorView.background = shape
        return indicatorView
    }
    
    private fun createDragIndicatorLayoutParams(): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = layoutParams.x + 40  // 居中显示（120px容器，40px宽的指示器）
            y = layoutParams.y + 58   // 居中显示（120px容器，4px高的指示器）
        }
    }
    

    
    private fun handleTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                startTouchX = event.rawX
                startTouchY = event.rawY
                lastTouchX = event.rawX
                lastTouchY = event.rawY
                
                // 检测双击
                val currentTime = System.currentTimeMillis()
                if (currentTime - lastTapTime < 300) {
                    // 双击检测到，进入拖动模式
                    isDragging = true
                    doubleTapTime = currentTime
                    showDragIndicator()
                }
                lastTapTime = currentTime
                
                return true
            }
            
            MotionEvent.ACTION_MOVE -> {
                if (isDragging) {
                    // 拖动大圆
                    val deltaX = event.rawX - lastTouchX
                    val deltaY = event.rawY - lastTouchY
                    
                    val newX = layoutParams.x + deltaX.toInt()
                    val newY = layoutParams.y + deltaY.toInt()
                    
                    // 只有当位置真正改变时才更新
                    if (layoutParams.x != newX || layoutParams.y != newY) {
                        layoutParams.x = newX
                        layoutParams.y = newY
                        
                        windowManager.updateViewLayout(floatingView, layoutParams)
                        
                                            // 更新拖动指示器位置
                    val indicatorParams = dragIndicatorView.layoutParams as WindowManager.LayoutParams
                    indicatorParams.x = layoutParams.x + 40  // 居中显示（120px容器）
                    indicatorParams.y = layoutParams.y + 58   // 居中显示（120px容器）
                    windowManager.updateViewLayout(dragIndicatorView, indicatorParams)
                    }
                    
                    lastTouchX = event.rawX
                    lastTouchY = event.rawY
                } else {
                    // 显示小圆并计算位置
                    if (!isSmallCircleVisible) {
                        showSmallCircle()
                    }
                    
                    val deltaX = event.rawX - startTouchX
                    val deltaY = event.rawY - startTouchY
                    
                    val smallCircleParams = smallCircleView.layoutParams as WindowManager.LayoutParams
                    // 使用更精确的计算，避免浮点数精度问题
                    // 小圆从大白圆中心开始（120px容器中，大白圆中心在+60px，25px小圆容器中心在+12.5px，所以左上角在+48px）
                    val newX = layoutParams.x + 48 + (deltaX * multiplier).roundToInt()
                    val newY = layoutParams.y + 48 + (deltaY * multiplier).roundToInt()
                    
                    // 确保小圆不会超出屏幕边界
                    val displayMetrics = resources.displayMetrics
                    val screenWidth = displayMetrics.widthPixels
                    val screenHeight = displayMetrics.heightPixels
                    
                    val clampedX = newX.coerceIn(0, screenWidth - 25)
                    val clampedY = newY.coerceIn(0, screenHeight - 25)
                    
                    // 只有当位置真正改变时才更新
                    if (smallCircleParams.x != clampedX || smallCircleParams.y != clampedY) {
                        smallCircleParams.x = clampedX
                        smallCircleParams.y = clampedY
                        windowManager.updateViewLayout(smallCircleView, smallCircleParams)
                        
                        Log.d(TAG, "小圆移动: deltaX=$deltaX, deltaY=$deltaY, 位置=(${smallCircleParams.x}, ${smallCircleParams.y})")
                    }
                }
                
                return true
            }
            
            MotionEvent.ACTION_UP -> {
                if (isDragging) {
                    // 结束拖动模式
                    isDragging = false
                    hideDragIndicator()
                } else if (isSmallCircleVisible) {
                    // 在松手时立即更新小圆位置，确保位置准确
                    val deltaX = event.rawX - startTouchX
                    val deltaY = event.rawY - startTouchY
                    
                    val smallCircleParams = smallCircleView.layoutParams as WindowManager.LayoutParams
                    // 小圆从大白圆中心开始（120px容器中，大白圆中心在+60px，25px小圆容器中心在+12.5px，所以左上角在+48px）
                    val newX = layoutParams.x + 48 + (deltaX * multiplier).roundToInt()
                    val newY = layoutParams.y + 48 + (deltaY * multiplier).roundToInt()
                    
                    // 确保小圆不会超出屏幕边界
                    val displayMetrics = resources.displayMetrics
                    val screenWidth = displayMetrics.widthPixels
                    val screenHeight = displayMetrics.heightPixels
                    
                    val clampedX = newX.coerceIn(0, screenWidth - 25)
                    val clampedY = newY.coerceIn(0, screenHeight - 25)
                    
                    // 立即更新小圆位置
                    smallCircleParams.x = clampedX
                    smallCircleParams.y = clampedY
                    windowManager.updateViewLayout(smallCircleView, smallCircleParams)
                    
                    Log.d(TAG, "松手时更新小圆位置: deltaX=$deltaX, deltaY=$deltaY, 最终位置=(${smallCircleParams.x}, ${smallCircleParams.y})")
                    
                    // 执行点击操作
                    performClickAtSmallCircle()
                    hideSmallCircle()
                }
                
                return true
            }
        }
        
        return false
    }
    
    private fun showSmallCircle() {
        isSmallCircleVisible = true
        smallCircleView.visibility = View.VISIBLE
        
        // 设置小圆初始位置（从大白圆中心开始）
        // 大白圆在120px容器中居中，中心位置是容器左上角 + 60px（10px偏移 + 50px半径）
        // 小圆是25px，中心在+12.5px，所以左上角位置是大白圆中心 - 12.5px，使用整数48px
        val smallCircleParams = smallCircleView.layoutParams as WindowManager.LayoutParams
        smallCircleParams.x = layoutParams.x + 48  // 120px容器中，大白圆中心x - 小圆容器中心12.5px
        smallCircleParams.y = layoutParams.y + 48  // 120px容器中，大白圆中心y - 小圆容器中心12.5px
        windowManager.updateViewLayout(smallCircleView, smallCircleParams)
    }
    
    private fun hideSmallCircle() {
        isSmallCircleVisible = false
        smallCircleView.visibility = View.INVISIBLE
    }
    
    private fun showDragIndicator() {
        dragIndicatorView.visibility = View.VISIBLE
        val indicatorParams = dragIndicatorView.layoutParams as WindowManager.LayoutParams
        indicatorParams.x = layoutParams.x + 40  // 居中显示（120px容器）
        indicatorParams.y = layoutParams.y + 58   // 居中显示（120px容器）
        windowManager.updateViewLayout(dragIndicatorView, indicatorParams)
    }
    
    private fun hideDragIndicator() {
        dragIndicatorView.visibility = View.INVISIBLE
    }
    
    private fun performClickAtSmallCircle() {
        val smallCircleParams = smallCircleView.layoutParams as WindowManager.LayoutParams
        
        // 获取屏幕尺寸
        val displayMetrics = resources.displayMetrics
        val screenWidth = displayMetrics.widthPixels
        val screenHeight = displayMetrics.heightPixels
        
        // 获取状态栏高度
        val statusBarHeight = getStatusBarHeight()
        
        // 计算小圆的中心点坐标
        // 小圆的直径是25px，所以中心在+12.5px，使用整数12
        val clickX = smallCircleParams.x + 12
        val clickY = smallCircleParams.y + 12 + statusBarHeight
        
        Log.d(TAG, "屏幕尺寸: ${screenWidth}x${screenHeight}")
        Log.d(TAG, "状态栏高度: $statusBarHeight")
        Log.d(TAG, "小圆位置: x=${smallCircleParams.x}, y=${smallCircleParams.y}")
        Log.d(TAG, "计算点击坐标: x=$clickX, y=$clickY")
        Log.d(TAG, "设备像素密度: ${displayMetrics.density}")
        
        // 检查坐标是否在屏幕范围内
        if (clickX < 0 || clickX > screenWidth || clickY < 0 || clickY > screenHeight) {
            Log.e(TAG, "点击坐标超出屏幕范围!")
            return
        }
        
        // 尝试多种点击方法
        performClickWithGesture(clickX, clickY)
        
        // 临时显示点击位置（用于调试）
        showClickIndicator(clickX, clickY)
    }
    
    private fun performClickWithGesture(clickX: Int, clickY: Int) {
        // 获取设备像素密度
        val density = resources.displayMetrics.density
        Log.d(TAG, "设备像素密度: $density")
        
        // 方法1: 使用GestureDescription
        val path = Path()
        path.moveTo(clickX.toFloat(), clickY.toFloat())
        
        val gestureBuilder = GestureDescription.Builder()
        gestureBuilder.addStroke(GestureDescription.StrokeDescription(path, 0, 300)) // 增加点击时长
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            val success = dispatchGesture(gestureBuilder.build(), object : AccessibilityService.GestureResultCallback() {
                override fun onCompleted(gestureDescription: GestureDescription?) {
                    super.onCompleted(gestureDescription)
                    Log.d(TAG, "Gesture点击完成 - 坐标: ($clickX, $clickY)")
                }
                
                override fun onCancelled(gestureDescription: GestureDescription?) {
                    super.onCancelled(gestureDescription)
                    Log.e(TAG, "Gesture点击被取消 - 坐标: ($clickX, $clickY)")
                    // 如果Gesture失败，尝试其他方法
                    performClickWithGlobalAction()
                }
            }, null)
            
            Log.d(TAG, "dispatchGesture 返回值: $success")
            
            if (!success) {
                Log.w(TAG, "Gesture失败，尝试其他方法")
                performClickWithGlobalAction()
            }
        } else {
            Log.e(TAG, "当前Android版本不支持dispatchGesture")
            performClickWithGlobalAction()
        }
    }
    
    private fun performClickWithGlobalAction() {
        Log.d(TAG, "尝试使用performGlobalAction")
        // 这里可以尝试其他点击方法，比如使用Root权限或者模拟按键
        // 目前先记录日志
    }
    
    private fun getStatusBarHeight(): Int {
        var result = 0
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        if (resourceId > 0) {
            result = resources.getDimensionPixelSize(resourceId)
        }
        return result
    }
    
    private fun showClickIndicator(clickX: Int, clickY: Int) {
        // 创建一个临时的半透明白色圆点残影
        val indicatorView = createCircleView(15, Color.WHITE)  // 稍微大一点，更像残影
        indicatorView.alpha = 0.4f  // 设置透明度为40%，更像残影效果
        
        val indicatorParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = clickX - 7  // 居中显示（15px直径，半径7.5px）
            y = clickY - 7 - getStatusBarHeight()  // 减去状态栏高度
        }
        
        windowManager.addView(indicatorView, indicatorParams)
        
        // 0.5秒后移除残影
        Handler(Looper.getMainLooper()).postDelayed({
            try {
                windowManager.removeView(indicatorView)
            } catch (e: Exception) {
                Log.e(TAG, "移除点击残影时出错", e)
            }
        }, 500)
    }
    
    private fun removeFloatingView() {
        try {
            if (::floatingView.isInitialized) {
                windowManager.removeView(floatingView)
            }
            if (::smallCircleView.isInitialized) {
                windowManager.removeView(smallCircleView)
            }
            if (::dragIndicatorView.isInitialized) {
                windowManager.removeView(dragIndicatorView)
            }
        } catch (e: Exception) {
            Log.e(TAG, "移除悬浮窗时出错", e)
        }
    }
    
    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) {
        // 这里可以处理无障碍事件
    }
    
    override fun onInterrupt() {
        // 服务中断时的处理
    }
} 