package com.socialdesk.android.background

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.socialdesk.android.tasks.TaskQueueRepository
import com.socialdesk.android.tasks.TaskStatus
import kotlin.math.abs

/**
 * Movable per-profile overlay.
 * Tap the round badge to expand/collapse; drag it to reposition.
 * The compact badge stays visible as the quick way to reopen the panel.
 */
class FloatingProgressBubble(
    private val context: Context,
    private val profileId: String,
    private val onToggle: (String) -> Unit,
    private val onOpen: (String) -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val queue = TaskQueueRepository(context)
    private var root: LinearLayout? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var expanded = false
    private var paused = false
    private var countView: TextView? = null
    private var detailView: TextView? = null
    private var toggleView: TextView? = null
    private var openView: TextView? = null
    private var badgeView: TextView? = null

    fun show(isPaused: Boolean) {
        paused = isPaused
        if (root == null) {
            val view = buildView()
            root = view
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val density = context.resources.displayMetrics.density
            val profileIndex = profileId.removePrefix("b").toIntOrNull()?.coerceIn(1, 10) ?: 1
            val params = WindowManager.LayoutParams(
                dp(if (expanded) 248 else 58),
                dp(if (expanded) 210 else 58),
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = dp(12)
                y = dp(105 + (profileIndex - 1) * 64)
            }
            layoutParams = params
            runCatching { windowManager.addView(view, params) }.onFailure {
                root = null
                layoutParams = null
            }
        }
        refresh(isPaused)
        applyExpandedState()
    }

    fun refresh(isPaused: Boolean) {
        paused = isPaused
        val tasks = queue.getAll().filter { it.assignedProfileId == profileId }
        val done = tasks.count { it.status == TaskStatus.COMPLETED }
        val current = tasks.count { it.status == TaskStatus.IN_PROGRESS }
        val waiting = tasks.count { it.status == TaskStatus.AWAITING_VERIFICATION }
        val pending = tasks.count {
            it.status == TaskStatus.REVIEW_REQUIRED || it.status == TaskStatus.ASSIGNED ||
                it.status == TaskStatus.QUEUED
        }
        countView?.text = "$done ✓  ·  $current en cours"
        detailView?.text = "Vérification : $waiting\nÀ traiter : $pending"
        toggleView?.text = if (paused) "▶  Reprendre le profil" else "Ⅱ  Mettre en pause"
        badgeView?.text = profileId.uppercase()
    }

    fun hide() {
        root?.let { runCatching { windowManager.removeView(it) } }
        root = null
        layoutParams = null
    }

    private fun buildView(): LinearLayout {
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(9), dp(8), dp(9), dp(8))
            background = panelBackground()
        }

        badgeView = TextView(context).apply {
            text = profileId.uppercase()
            textSize = 14f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(7), dp(7), dp(7), dp(7))
            contentDescription = "Bulle $profileId. Toucher pour afficher les commandes, déplacer pour repositionner."
            setOnTouchListener { _, event -> handleBadgeTouch(event) }
        }
        countView = TextView(context).apply {
            textSize = 12f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(8), dp(2), dp(2))
        }
        detailView = TextView(context).apply {
            textSize = 11f
            setTextColor(0xFFB8C3D8.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(2), dp(4), dp(2), dp(7))
        }
        toggleView = TextView(context).apply {
            textSize = 12f
            setTextColor(0xFFB8AEFF.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(9), dp(5), dp(9))
            setOnClickListener { onToggle(profileId) }
        }
        openView = TextView(context).apply {
            text = "Ouvrir dans SocialDesk  ↗"
            textSize = 11f
            setTextColor(0xFF38C8D8.toInt())
            gravity = Gravity.CENTER
            setPadding(dp(5), dp(7), dp(5), dp(5))
            setOnClickListener { onOpen(profileId) }
        }

        panel.addView(badgeView, LinearLayout.LayoutParams(
            if (expanded) LayoutParams.MATCH_PARENT else dp(58),
            if (expanded) dp(36) else dp(58)
        ))
        panel.addView(countView)
        panel.addView(detailView)
        panel.addView(toggleView)
        panel.addView(openView)
        return panel
    }

    private fun handleBadgeTouch(event: MotionEvent): Boolean {
        val params = layoutParams ?: return false
        val view = root ?: return false
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                view.setTag(R.idTag, floatArrayOf(event.rawX, event.rawY, params.x.toFloat(), params.y.toFloat()))
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                val start = view.getTag(R.idTag) as? FloatArray ?: return true
                val dx = event.rawX - start[0]
                val dy = event.rawY - start[1]
                if (abs(dx) + abs(dy) > dp(5)) {
                    params.x = (start[2] - dx).toInt()
                    params.y = (start[3] + dy).toInt()
                    runCatching { windowManager.updateViewLayout(view, params) }
                    view.setTag(R.idMovedTag, true)
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val moved = view.getTag(R.idMovedTag) as? Boolean ?: false
                view.setTag(R.idMovedTag, false)
                if (!moved && event.action == MotionEvent.ACTION_UP) {
                    expanded = !expanded
                    applyExpandedState()
                }
                return true
            }
        }
        return true
    }

    private fun applyExpandedState() {
        val panel = root ?: return
        val params = layoutParams ?: return
        val badge = badgeView ?: return
        val density = context.resources.displayMetrics.density
        expanded = expanded
        val size = if (expanded) dp(248) else dp(58)
        params.width = size
        params.height = if (expanded) WindowManager.LayoutParams.WRAP_CONTENT else dp(58)
        badge.text = if (expanded) "●  $profileId  ·  réduire" else profileId.uppercase()
        badge.layoutParams = LinearLayout.LayoutParams(
            if (expanded) LayoutParams.MATCH_PARENT else dp(58),
            if (expanded) dp(36) else dp(58)
        )
        val visibility = if (expanded) View.VISIBLE else View.GONE
        countView?.visibility = visibility
        detailView?.visibility = visibility
        toggleView?.visibility = visibility
        openView?.visibility = visibility
        panel.background = if (expanded) panelBackground() else GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xF0182034.toInt())
            setStroke(dp(2), 0xFF8B7CFF.toInt())
        }
        panel.setPadding(if (expanded) dp(9) else 0, if (expanded) dp(8) else 0,
            if (expanded) dp(9) else 0, if (expanded) dp(8) else 0)
        runCatching { windowManager.updateViewLayout(panel, params) }
    }

    private fun panelBackground() = GradientDrawable().apply {
        setColor(0xF0182034.toInt())
        cornerRadius = dp(18).toFloat()
        setStroke(dp(1), 0xFF7566F5.toInt())
    }

    private fun dp(value: Int): Int =
        (value * context.resources.displayMetrics.density).toInt()

    private object LayoutParams {
        const val MATCH_PARENT = -1
    }

    private object ViewTags {
        const val START = 0x7f0b0a01
        const val MOVED = 0x7f0b0a02
    }

    private val R.idTag get() = ViewTags.START
    private val R.idMovedTag get() = ViewTags.MOVED
}
