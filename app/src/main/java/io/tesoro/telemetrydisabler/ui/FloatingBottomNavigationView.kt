package io.tesoro.telemetrydisabler.ui

import android.animation.LayoutTransition
import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.LayoutInflater
import android.view.View
import android.view.animation.AccelerateDecelerateInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.google.android.material.color.MaterialColors
import io.tesoro.telemetrydisabler.R

class FloatingBottomNavigationView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : LinearLayout(context, attrs, defStyleAttr) {

    private data class Tab(
        val iconRes: Int,
        val labelRes: Int
    )

    private val tabs = listOf(
        Tab(R.drawable.ic_shield, R.string.nav_status),
        Tab(R.drawable.ic_targets, R.string.nav_targets),
        Tab(R.drawable.ic_logs, R.string.nav_logs),
        Tab(R.drawable.ic_settings, R.string.nav_settings)
    )

    private val items = mutableListOf<ItemViews>()
    private var selectedIndex = 0
    private var listener: ((Int) -> Unit)? = null

    init {
        orientation = HORIZONTAL
        gravity = android.view.Gravity.CENTER
        setPadding(dp(8), dp(8), dp(8), dp(8))
        clipToPadding = false
        buildItems()
        layoutTransition = LayoutTransition().apply {
            enableTransitionType(LayoutTransition.CHANGING)
            setDuration(260L)
            setInterpolator(
                LayoutTransition.CHANGING,
                AccelerateDecelerateInterpolator()
            )
        }
    }

    fun setOnTabSelectedListener(listener: (Int) -> Unit) {
        this.listener = listener
    }

    fun select(index: Int, notify: Boolean = true) {
        if (index !in tabs.indices) return
        val changed = selectedIndex != index
        selectedIndex = index
        updateItems()
        if (changed && notify) listener?.invoke(index)
    }

    private fun buildItems() {
        val inflater = LayoutInflater.from(context)
        tabs.forEachIndexed { index, tab ->
            val view = inflater.inflate(R.layout.item_bottom_nav, this, false)
            val icon = view.findViewById<ImageView>(R.id.bottom_nav_icon)
            val label = view.findViewById<TextView>(R.id.bottom_nav_label)
            icon.setImageResource(tab.iconRes)
            label.setText(tab.labelRes)
            view.contentDescription = context.getString(tab.labelRes)
            view.setOnClickListener { select(index) }
            addView(
                view,
                LayoutParams(LayoutParams.WRAP_CONTENT, dp(48)).apply {
                    marginStart = dp(2)
                    marginEnd = dp(2)
                }
            )
            items += ItemViews(view, icon, label)
        }
        updateItems()
    }

    private fun updateItems() {
        val selectedBackground = MaterialColors.getColor(
            this,
            com.google.android.material.R.attr.colorPrimary
        )
        val selectedContent = MaterialColors.getColor(
            this,
            com.google.android.material.R.attr.colorOnPrimary
        )
        val unselectedContent = MaterialColors.getColor(
            this,
            com.google.android.material.R.attr.colorOnSurfaceVariant
        )

        items.forEachIndexed { index, item ->
            val selected = index == selectedIndex
            item.view.isSelected = selected
            item.label.visibility = if (selected) View.VISIBLE else View.GONE
            item.view.background = if (selected) {
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(24).toFloat()
                    setColor(selectedBackground)
                }
            } else {
                ContextCompat.getDrawable(context, android.R.color.transparent)
            }
            item.view.setPadding(
                if (selected) dp(16) else dp(12),
                0,
                if (selected) dp(16) else dp(12),
                0
            )
            item.icon.setColorFilter(if (selected) selectedContent else unselectedContent)
            item.label.setTextColor(if (selected) selectedContent else unselectedContent)
            item.view.contentDescription = context.getString(tabs[index].labelRes)
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    private data class ItemViews(
        val view: View,
        val icon: ImageView,
        val label: TextView
    )
}