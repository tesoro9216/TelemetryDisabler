package io.tesoro.telemetrydisabler.ui

import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.graphics.ColorUtils
import androidx.core.widget.ImageViewCompat
import androidx.fragment.app.Fragment
import com.google.android.material.button.MaterialButton
import com.google.android.material.color.MaterialColors
import io.tesoro.telemetrydisabler.R
import io.tesoro.telemetrydisabler.data.AppPrefs
import io.tesoro.telemetrydisabler.data.RemoteBridge
import io.tesoro.telemetrydisabler.data.RuntimeState
import io.tesoro.telemetrydisabler.data.TargetDisplayInfo
import io.tesoro.telemetrydisabler.data.TargetDisplayLoader
import io.tesoro.telemetrydisabler.data.TargetInfoLoader
import io.tesoro.telemetrydisabler.data.TargetMode
import io.tesoro.telemetrydisabler.data.TargetProfile
import io.tesoro.telemetrydisabler.data.TargetProfiles
import io.tesoro.telemetrydisabler.data.loadRuntimeState
import io.tesoro.telemetrydisabler.databinding.FragmentTargetsBinding
import io.tesoro.telemetrydisabler.databinding.ItemTargetCardBinding
import java.text.DateFormat
import java.util.Date

class TargetsFragment : Fragment() {

    private var _binding: FragmentTargetsBinding? = null
    private val binding get() = _binding!!

    private val handler = Handler(Looper.getMainLooper())
    private val refreshTask = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, REFRESH_INTERVAL_MS)
        }
    }
    private val cards = linkedMapOf<TargetProfile, ItemTargetCardBinding>()
    private val displayCache = mutableMapOf<String, TargetDisplayInfo>()
    private val defaultTextColors = mutableMapOf<MaterialButton, ColorStateList>()
    private var suppressModeCheck = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTargetsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        TargetProfiles.ALL.forEach { profile ->
            val card = ItemTargetCardBinding.inflate(layoutInflater, binding.targetContainer, false)
            binding.targetContainer.addView(card.root)
            cards[profile] = card
            bindCard(profile, card)
        }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(refreshTask)
        handler.post(refreshTask)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refreshTask)
    }

    override fun onDestroyView() {
        handler.removeCallbacks(refreshTask)
        displayCache.clear()
        super.onDestroyView()
        cards.clear()
        _binding = null
    }

    private fun bindCard(profile: TargetProfile, card: ItemTargetCardBinding) {
        card.textTargetPackage.text = profile.packageName
        listOf(card.modeSpoof, card.modeBlock, card.modeHide, card.modeOff).forEach {
            defaultTextColors[it] = it.textColors
        }

        suppressModeCheck = true
        card.modeGroup.check(modeId(prefs().modeFor(profile)))
        suppressModeCheck = false

        card.modeGroup.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (suppressModeCheck || !isChecked) return@addOnButtonCheckedListener
            val mode = modeForId(checkedId)
            if (!isModeAllowed(profile, mode, loadRuntimeState(requireContext(), profile.packageName), card)) {
                Toast.makeText(requireContext(), R.string.mode_unavailable, Toast.LENGTH_SHORT).show()
                refresh()
                return@addOnButtonCheckedListener
            }
            prefs().setMode(profile, mode)
            RemoteBridge.syncConfig()
            updateModeUi(profile, card)
        }

        card.switchHidePreinstalled.setOnCheckedChangeListener { _, checked ->
            prefs().hidePreinstalledApps = checked
            RemoteBridge.syncConfig()
        }
    }

    private fun refresh() {
        if (!isAdded) return
        TargetProfiles.ALL.forEach { profile ->
            val card = cards[profile] ?: return@forEach
            val target = TargetInfoLoader.load(requireContext(), profile.packageName)
            val runtime = loadRuntimeState(requireContext(), profile.packageName)
            val display = displayCache.getOrPut(profile.packageName) {
                TargetDisplayLoader.load(requireContext(), profile)
            }
            card.textTargetName.text = display.label
            card.imageTargetIcon.setImageDrawable(display.icon)
            card.imageTargetIcon.contentDescription = display.label
            ImageViewCompat.setImageTintList(
                card.imageTargetIcon,
                if (display.isFallback) {
                    ColorStateList.valueOf(
                        MaterialColors.getColor(
                            card.imageTargetIcon,
                            com.google.android.material.R.attr.colorOnSurfaceVariant
                        )
                    )
                } else {
                    null
                }
            )

            card.textTargetState.text = if (target.installed) {
                getString(
                    R.string.target_installed_with_version,
                    target.versionName ?: getString(R.string.target_version_unknown)
                )
            } else {
                getString(R.string.target_not_installed)
            }
            card.textTargetHook.visibility = if (target.installed) View.VISIBLE else View.GONE
            card.textTargetHook.text = hookText(target.installed, runtime)

            val allowed = applyAvailability(profile, card, target.installed, runtime)
            val selected = prefs().modeFor(profile)
            if (selected != TargetMode.OFF && !allowed(selected)) {
                prefs().setMode(profile, TargetMode.OFF)
                RemoteBridge.syncConfig()
                Toast.makeText(
                    requireContext(),
                    R.string.mode_unavailable_switched_off,
                    Toast.LENGTH_SHORT
                ).show()
                suppressModeCheck = true
                card.modeGroup.check(R.id.mode_off)
                suppressModeCheck = false
            } else {
                suppressModeCheck = true
                card.modeGroup.check(modeId(selected))
                suppressModeCheck = false
            }

            updateModeUi(profile, card)
            val warning = when {
                !target.installed -> getString(R.string.target_modes_unavailable)
                !profile.supportsHide -> getString(R.string.registration_no_app_data)
                runtime.state == "FALLBACK" ||
                    runtime.state == "UNSUPPORTED" ||
                    runtime.state == "ERROR" -> getString(R.string.hook_unsupported)
                else -> ""
            }
            card.textModeWarning.text = warning
            card.textModeWarning.visibility = if (warning.isBlank()) View.GONE else View.VISIBLE
        }
    }

    private fun applyAvailability(
        profile: TargetProfile,
        card: ItemTargetCardBinding,
        installed: Boolean,
        runtime: RuntimeState
    ): (TargetMode) -> Boolean {
        val stateUnavailable = runtime.state == "FALLBACK" ||
            runtime.state == "UNSUPPORTED" ||
            runtime.state == "ERROR"
        val primaryAllowed = installed && !stateUnavailable &&
            (runtime.state == null || runtime.primaryReady)
        val hideAllowed = profile.supportsHide && installed && !stateUnavailable &&
            (runtime.state == null || runtime.hideReady)

        setModeAvailable(card.modeSpoof, primaryAllowed)
        setModeAvailable(card.modeBlock, primaryAllowed)
        setModeAvailable(card.modeHide, hideAllowed)
        setModeAvailable(card.modeOff, true)
        return { mode ->
            when (mode) {
                TargetMode.SPOOF, TargetMode.BLOCK -> primaryAllowed
                TargetMode.HIDE -> hideAllowed
                TargetMode.OFF -> true
            }
        }
    }

    private fun setModeAvailable(button: MaterialButton, available: Boolean) {
        button.isEnabled = true
        button.isClickable = true
        button.isFocusable = true
        button.setTextColor(
            if (available) {
                defaultTextColors[button] ?: button.textColors
            } else {
                ColorStateList.valueOf(
                    ColorUtils.setAlphaComponent(
                        MaterialColors.getColor(button, com.google.android.material.R.attr.colorOnSurface),
                        0x61
                    )
                )
            }
        )
    }

    private fun updateModeUi(profile: TargetProfile, card: ItemTargetCardBinding) {
        val mode = prefs().modeFor(profile)
        card.textModeDesc.text = getString(
            when (mode) {
                TargetMode.SPOOF -> R.string.mode_spoof_desc
                TargetMode.BLOCK -> R.string.mode_block_desc
                TargetMode.HIDE -> R.string.mode_hide_desc
                TargetMode.OFF -> R.string.mode_off_desc
            }
        )
        val showPreinstall = profile.supportsPreinstallToggle && mode == TargetMode.HIDE
        card.layoutHidePreinstall.visibility = if (showPreinstall) View.VISIBLE else View.GONE
        card.switchHidePreinstalled.isChecked = prefs().hidePreinstalledApps
    }

    private fun isModeAllowed(
        profile: TargetProfile,
        mode: TargetMode,
        runtime: RuntimeState,
        card: ItemTargetCardBinding
    ): Boolean {
        val installed = TargetInfoLoader.load(requireContext(), profile.packageName).installed
        val allowed = applyAvailability(profile, card, installed, runtime)
        return allowed(mode)
    }

    private fun hookText(installed: Boolean, runtime: RuntimeState): String {
        if (!installed) return getString(R.string.target_not_installed)
        val state = runtime.state ?: return getString(R.string.hook_waiting)
        val text = when (state) {
            "READY" -> getString(R.string.hook_ready)
            "FALLBACK" -> getString(R.string.hook_fallback)
            "UNSUPPORTED", "ERROR" -> getString(R.string.hook_unsupported)
            else -> getString(R.string.hook_waiting)
        }
        if (runtime.updated <= 0L) return text
        val time = DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
            .format(Date(runtime.updated))
        return "$text · $time"
    }

    private fun prefs(): AppPrefs = AppPrefs(requireContext())

    private fun modeId(mode: TargetMode): Int = when (mode) {
        TargetMode.SPOOF -> R.id.mode_spoof
        TargetMode.BLOCK -> R.id.mode_block
        TargetMode.HIDE -> R.id.mode_hide
        TargetMode.OFF -> R.id.mode_off
    }

    private fun modeForId(id: Int): TargetMode = when (id) {
        R.id.mode_spoof -> TargetMode.SPOOF
        R.id.mode_block -> TargetMode.BLOCK
        R.id.mode_hide -> TargetMode.HIDE
        else -> TargetMode.OFF
    }

    companion object {
        private const val REFRESH_INTERVAL_MS = 3000L
    }
}