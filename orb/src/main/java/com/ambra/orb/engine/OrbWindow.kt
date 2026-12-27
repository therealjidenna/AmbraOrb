package com.ambra.orb.engine

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlin.math.abs
import kotlin.math.roundToInt

/** Owns the overlay window: adding, dragging, snapping and removing the orb. */
internal class OrbWindow(
    serviceContext: Context,
    lifecycleOwner: LifecycleOwner,
    savedStateOwner: SavedStateRegistryOwner,
    private val controller: OrbController,
    private var position: OrbPosition,
    private val onMoved: (OrbPosition) -> Unit,
    private val onTap: () -> Unit,
    private val onLongPress: () -> Unit
) {
    private val context: Context = serviceContext
        .createDisplayContext(
            serviceContext.getSystemService(DisplayManager::class.java)
                .getDisplay(Display.DEFAULT_DISPLAY)
        )
        .createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)

    private val windowManager = context.getSystemService(WindowManager::class.java)
    private val density = context.resources.displayMetrics.density
    private val sizePx = (84 * density).roundToInt()
    private val store = ViewModelStore()
    private var snapAnimator: ValueAnimator? = null
    private var attached = false

    private val params = WindowManager.LayoutParams(
        sizePx, sizePx,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        fitInsetsTypes = 0 // x and y are real screen coordinates
    }

    private val root = DragLayout(context).apply {
        setViewTreeLifecycleOwner(lifecycleOwner)
        setViewTreeSavedStateRegistryOwner(savedStateOwner)
        setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
            override val viewModelStore: ViewModelStore = store
        })
        contentDescription = "Ambra Orb"
        addView(ComposeView(context).apply {
            setContent {
                val state by controller.state.collectAsState()
                OrbVisual(state, Modifier.fillMaxSize())
            }
        })
    }

    fun show() {
        if (attached) return
        place()
        windowManager.addView(root, params)
        attached = true
    }

    fun remove() {
        snapAnimator?.cancel()
        if (attached) windowManager.removeView(root)
        attached = false
        store.clear()
    }

    /** Hides the orb while the assistant panel is open. */
    fun setHidden(hidden: Boolean) {
        root.visibility = if (hidden) View.GONE else View.VISIBLE
    }

    /** Call after rotation, fold or screen size changes. */
    fun reposition() {
        root.post {
            if (!attached) return@post
            snapAnimator?.cancel()
            place()
            windowManager.updateViewLayout(root, params)
        }
    }

    private fun bounds(): OrbBounds {
        val metrics = windowManager.currentWindowMetrics
        val insets = metrics.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        )
        val area = metrics.bounds
        return OrbBounds(
            minX = insets.left,
            maxX = (area.width() - insets.right - sizePx).coerceAtLeast(insets.left),
            minY = insets.top,
            maxY = (area.height() - insets.bottom - sizePx).coerceAtLeast(insets.top)
        )
    }

    private fun place() {
        val b = bounds()
        params.x = OrbGeometry.edgeX(position.onRight, b)
        params.y = OrbGeometry.fractionToY(position.yFraction, b)
    }

    private fun snapToEdge() {
        val b = bounds()
        val onRight = OrbGeometry.isOnRightSide(params.x, b)
        position = OrbPosition(onRight, OrbGeometry.yToFraction(params.y, b))
        onMoved(position)
        snapAnimator = ValueAnimator.ofInt(params.x, OrbGeometry.edgeX(onRight, b)).apply {
            duration = 320
            interpolator = OvershootInterpolator(1.1f)
            addUpdateListener {
                if (attached) {
                    params.x = it.animatedValue as Int
                    windowManager.updateViewLayout(root, params)
                }
            }
            start()
        }
    }

    @SuppressLint("ViewConstructor", "ClickableViewAccessibility")
    private inner class DragLayout(context: Context) : FrameLayout(context) {
        private val slop = ViewConfiguration.get(context).scaledTouchSlop
        private var downX = 0f
        private var downY = 0f
        private var startX = 0
        private var startY = 0
        private var dragging = false
        private var longPressed = false
        private val longPress = Runnable {
            longPressed = true
            performLongClick()
            onLongPress()
        }

        override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = true

        override fun onTouchEvent(event: MotionEvent): Boolean {
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    snapAnimator?.cancel()
                    downX = event.rawX
                    downY = event.rawY
                    startX = params.x
                    startY = params.y
                    dragging = false
                    longPressed = false
                    postDelayed(longPress, ViewConfiguration.getLongPressTimeout().toLong())
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!dragging && !longPressed && (abs(dx) > slop || abs(dy) > slop)) {
                        dragging = true
                        removeCallbacks(longPress)
                    }
                    if (dragging) {
                        val b = bounds()
                        params.x = (startX + dx.roundToInt()).coerceIn(b.minX, b.maxX)
                        params.y = (startY + dy.roundToInt()).coerceIn(b.minY, b.maxY)
                        windowManager.updateViewLayout(this, params)
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    removeCallbacks(longPress)
                    if (!dragging && !longPressed && event.actionMasked == MotionEvent.ACTION_UP) {
                        performClick()
                    }
                    snapToEdge()
                }
            }
            return true
        }

        override fun performClick(): Boolean {
            super.performClick()
            onTap()
            return true
        }
    }
}
