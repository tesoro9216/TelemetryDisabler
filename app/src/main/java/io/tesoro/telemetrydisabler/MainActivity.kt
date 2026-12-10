package io.tesoro.telemetrydisabler

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import io.tesoro.telemetrydisabler.databinding.ActivityMainBinding
import io.tesoro.telemetrydisabler.ui.LogsFragment
import io.tesoro.telemetrydisabler.ui.SettingsFragment
import io.tesoro.telemetrydisabler.ui.StatusFragment
import io.tesoro.telemetrydisabler.ui.TargetsFragment

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var selectedTab = 0
    private val preloadRunnable = Runnable { preloadTabs() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        AppInitializer.init(this)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarDividerColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        val surfaceColor = TypedValue()
        theme.resolveAttribute(
            com.google.android.material.R.attr.colorSurface,
            surfaceColor,
            true
        )
        window.navigationBarColor = surfaceColor.data

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(false)
        binding.bottomNav.background = null
        binding.bottomNav.elevation = 0f

        val nightMode = (resources.configuration.uiMode and
            android.content.res.Configuration.UI_MODE_NIGHT_MASK) ==
            android.content.res.Configuration.UI_MODE_NIGHT_YES
        WindowInsetsControllerCompat(window, binding.root).apply {
            isAppearanceLightStatusBars = !nightMode
            isAppearanceLightNavigationBars = !nightMode
        }

        binding.bottomNav.setOnTabSelectedListener { index -> showTab(index) }

        selectedTab = savedInstanceState?.getInt(KEY_SELECTED_TAB, 0) ?: 0
        binding.bottomNav.select(selectedTab, false)
        showTab(selectedTab)

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.topBar.setPadding(0, bars.top, 0, 0)

            val params = binding.bottomNavCard.layoutParams as FrameLayout.LayoutParams
            params.bottomMargin = dp(8) + bars.bottom
            binding.bottomNavCard.layoutParams = params

            insets
        }

        ViewCompat.requestApplyInsets(binding.root)
        binding.root.postDelayed(preloadRunnable, 250L)
    }

    override fun onDestroy() {
        binding.root.removeCallbacks(preloadRunnable)
        super.onDestroy()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(KEY_SELECTED_TAB, selectedTab)
        super.onSaveInstanceState(outState)
    }

    private fun showTab(index: Int) {
        selectedTab = index
        binding.bottomNav.select(index, false)

        val manager = supportFragmentManager
        val tag = tagFor(index)
        val transaction = manager.beginTransaction().setReorderingAllowed(true)
        val target = manager.findFragmentByTag(tag) ?: createFragment(index).also {
            transaction.add(R.id.fragment_container, it, tag)
        }

        manager.fragments.forEach { fragment ->
            if (fragment !== target) {
                if (!fragment.isHidden) transaction.hide(fragment)
                transaction.setMaxLifecycle(fragment, Lifecycle.State.STARTED)
            }
        }

        if (target.isHidden) transaction.show(target)
        transaction.setMaxLifecycle(target, Lifecycle.State.RESUMED)
        transaction.commit()
        val title = titleForTab(index)
        binding.toolbar.title = title
        supportActionBar?.title = title
    }

    private fun preloadTabs() {
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return
        val manager = supportFragmentManager
        val transaction = manager.beginTransaction().setReorderingAllowed(true)
        for (index in 0..3) {
            if (index == selectedTab) continue
            val tag = tagFor(index)
            if (manager.findFragmentByTag(tag) == null) {
                val fragment = createFragment(index)
                transaction.add(R.id.fragment_container, fragment, tag)
                transaction.hide(fragment)
                transaction.setMaxLifecycle(fragment, Lifecycle.State.STARTED)
            }
        }
        transaction.commit()
    }

    private fun createFragment(index: Int): Fragment = when (index) {
        1 -> TargetsFragment()
        2 -> LogsFragment()
        3 -> SettingsFragment()
        else -> StatusFragment()
    }

    private fun tagFor(index: Int): String = when (index) {
        1 -> TAG_TARGETS
        2 -> TAG_LOGS
        3 -> TAG_SETTINGS
        else -> TAG_STATUS
    }

    private fun titleForTab(index: Int): String = getString(
        when (index) {
            1 -> R.string.title_targets
            2 -> R.string.title_logs
            3 -> R.string.title_settings
            else -> R.string.title_status
        }
    )

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density + 0.5f).toInt()

    companion object {
        private const val KEY_SELECTED_TAB = "selected_tab"
        private const val TAG_STATUS = "tab_status"
        private const val TAG_TARGETS = "tab_targets"
        private const val TAG_LOGS = "tab_logs"
        private const val TAG_SETTINGS = "tab_settings"
    }
}