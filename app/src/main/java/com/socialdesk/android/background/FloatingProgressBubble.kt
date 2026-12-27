package com.socialdesk.android.background

import android.content.Context
import android.os.Build
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.socialdesk.android.tasks.TaskQueueRepository
import com.socialdesk.android.tasks.TaskStatus

/**
 * Small user-controlled overlay. It reports confirmed task counts only;
 * it never performs website interactions.
 */
class FloatingProgressBubble(
    private val context: Context,
    private val onToggle: () -> Unit,
    private val onOpen: () -> Unit
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val queue = TaskQueueRepository(context)
    private var root: LinearLayout? = null
    private var expanded = false
    private var paused = false
    private var profileId = "b1"
    private var countView: TextView? = null
    private var toggleView: TextView? = null

    fun show(profile: String, isPaused: Boolean) {
        profileId = profile
        paused = isPaused
        if (root == null) {
            val view = buildView()
            root = view
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = 18
                y = 180
            }
            runCatching { windowManager.addView(view, params) }.onFailure { root = null }
        }
        refresh(profile, isPaused)
    }

    fun refresh(profile: String = profileId, isPaused: Boolean = paused) {
        profileId = profile
        paused = isPaused
        val done = queue.getAll().count {
            it.assignedProfileId == profile && it.status == TaskStatus.COMPLETED
        }
        countView?.text = "$profile  ·  $done tâche(s) terminée(s)"
        toggleView?.text = if (paused) "▶ Reprendre" else "Ⅱ Pause"
    }

    fun hide() {
        root?.let { runCatching { windowManager.removeView(it) } }
        root = null
    }

    private fun buildView(): LinearLayout {
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 10, 14, 10)
            background = GradientDrawable().apply {
                setColor(0xF0182034.toInt())
                cornerRadius = 22f
                setStroke(1, 0xFF7566F5.toInt())
            }
        }
        val bubble = TextView(context).apply {
            text = "SD"
            textSize = 16f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(14, 8, 14, 8)
            setOnClickListener { expanded = !expanded; refreshVisibility(panel) }
        }
        countView = TextView(context).apply {
            textSize = 12f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(0, 8, 0, 8)
        }
        toggleView = TextView(context).apply {
            textSize = 13f
            setTextColor(0xFFB8AEFF.toInt())
            setPadding(0, 8, 0, 8)
            setOnClickListener { onToggle() }
        }
        val open = TextView(context).apply {
            text = "Ouvrir SocialDesk"
            textSize = 12f
            setTextColor(0xFF38C8D8.toInt())
            setPadding(0, 8, 0, 2)
            setOnClickListener { onOpen() }
        }
        panel.addView(bubble)
        panel.addView(countView)
        panel.addView(toggleView)
        panel.addView(open)
        refreshVisibility(panel)
        return panel
    }

    private fun refreshVisibility(panel: LinearLayout) {
        for (i in 1 until panel.childCount) {
            panel.getChildAt(i).visibility = if (expanded) android.view.View.VISIBLE else android.view.View.GONE
        }
    }
}
