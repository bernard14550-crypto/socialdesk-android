package com.socialdesk.android.background

import android.content.Context
import android.graphics.PixelFormat
import android.os.Build
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import com.socialdesk.android.tasks.TaskQueueRepository
import com.socialdesk.android.tasks.TaskStatus

/**
 * One independent floating control per profile. It reports task states only and
 * never performs website or Instagram interactions.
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
    private var expanded = false
    private var paused = false
    private var countView: TextView? = null
    private var detailView: TextView? = null
    private var toggleView: TextView? = null

    fun show(isPaused: Boolean) {
        paused = isPaused
        if (root == null) {
            val view = buildView()
            root = view
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                WindowManager.LayoutParams.TYPE_PHONE
            }
            val density = context.resources.displayMetrics.density
            val profileIndex = profileId.removePrefix("b").toIntOrNull()?.coerceIn(1, 10) ?: 1
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.TOP or Gravity.END
                x = (8 * density).toInt()
                y = (104 * density + (profileIndex - 1) * 48 * density).toInt()
            }
            runCatching { windowManager.addView(view, params) }.onFailure { root = null }
        }
        refresh(isPaused)
    }

    fun refresh(isPaused: Boolean) {
        paused = isPaused
        val tasks = queue.getAll().filter { it.assignedProfileId == profileId }
        val done = tasks.count { it.status == TaskStatus.COMPLETED }
        val current = tasks.count { it.status == TaskStatus.IN_PROGRESS }
        val waiting = tasks.count {
            it.status == TaskStatus.AWAITING_VERIFICATION
        }
        val pending = tasks.count {
            it.status == TaskStatus.REVIEW_REQUIRED || it.status == TaskStatus.ASSIGNED ||
                it.status == TaskStatus.QUEUED
        }
        countView?.text = "$profileId  ·  $done ✓"
        detailView?.text = "En cours : $current   Vérification : $waiting   À traiter : $pending"
        toggleView?.text = if (paused) "▶ Reprendre ce profil" else "Ⅱ Mettre en pause"
    }

    fun hide() {
        root?.let { runCatching { windowManager.removeView(it) } }
        root = null
    }

    private fun buildView(): LinearLayout {
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(10, 7, 10, 7)
            background = GradientDrawable().apply {
                setColor(0xF0182034.toInt())
                cornerRadius = 18f
                setStroke(1, 0xFF7566F5.toInt())
            }
        }

        val bubble = TextView(context).apply {
            text = "$profileId  ·  tâches"
            textSize = 12f
            setTextColor(0xFFFFFFFF.toInt())
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(9, 7, 9, 7)
            setOnClickListener {
                expanded = !expanded
                refreshVisibility(panel)
            }
        }
        countView = TextView(context).apply {
            textSize = 11f
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(2, 7, 2, 2)
            typeface = Typeface.DEFAULT_BOLD
        }
        detailView = TextView(context).apply {
            textSize = 10f
            setTextColor(0xFFB8C3D8.toInt())
            setPadding(2, 3, 2, 6)
        }
        toggleView = TextView(context).apply {
            textSize = 12f
            setTextColor(0xFFB8AEFF.toInt())
            setPadding(2, 7, 2, 7)
            setOnClickListener { onToggle(profileId) }
        }
        val open = TextView(context).apply {
            text = "Ouvrir $profileId dans SocialDesk"
            textSize = 11f
            setTextColor(0xFF38C8D8.toInt())
            setPadding(2, 6, 2, 2)
            setOnClickListener { onOpen(profileId) }
        }

        panel.addView(bubble)
        panel.addView(countView)
        panel.addView(detailView)
        panel.addView(toggleView)
        panel.addView(open)
        refreshVisibility(panel)
        return panel
    }

    private fun refreshVisibility(panel: LinearLayout) {
        for (i in 1 until panel.childCount) {
            panel.getChildAt(i).visibility =
                if (expanded) android.view.View.VISIBLE else android.view.View.GONE
        }
    }
}
