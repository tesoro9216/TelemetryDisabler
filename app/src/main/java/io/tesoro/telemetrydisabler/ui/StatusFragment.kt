package io.tesoro.telemetrydisabler.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import io.tesoro.telemetrydisabler.R
import io.tesoro.telemetrydisabler.data.AppPrefs
import io.tesoro.telemetrydisabler.data.RemoteBridge
import io.tesoro.telemetrydisabler.data.TargetDisplayInfo
import io.tesoro.telemetrydisabler.data.TargetDisplayLoader
import io.tesoro.telemetrydisabler.data.TargetInfoLoader
import io.tesoro.telemetrydisabler.data.TargetMode
import io.tesoro.telemetrydisabler.data.TargetProfile
import io.tesoro.telemetrydisabler.data.TargetProfiles
import io.tesoro.telemetrydisabler.data.RuntimeStore
import io.tesoro.telemetrydisabler.data.loadRuntimeStates
import io.tesoro.telemetrydisabler.databinding.FragmentStatusBinding
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class StatusFragment : Fragment() {

    private var _binding: FragmentStatusBinding? = null
    private val binding get() = _binding!!

    private val handler = Handler(Looper.getMainLooper())
    private val displayCache = mutableMapOf<String, TargetDisplayInfo>()
    private val refreshTask = object : Runnable {
        override fun run() {
            refresh()
            handler.postDelayed(this, REFRESH_INTERVAL_MS)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentStatusBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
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
        _binding = null
    }

    private fun refresh() {
        if (!isAdded) return
        val context = requireContext()
        val prefs = AppPrefs(context)
        val states = loadRuntimeStates(context)
        val installed = TargetProfiles.ALL.associateWith {
            TargetInfoLoader.load(context, it.packageName).installed
        }

        val activeTargets = TargetProfiles.ALL.count { profile ->
            prefs.modeFor(profile) != TargetMode.OFF && installed[profile] == true
        }
        binding.textInterceptedApps.text =
            String.format(Locale.getDefault(), "%d", activeTargets)

        val protectionCount = RuntimeStore.counts(context).let {
            it.blocked + it.spoof + it.hidden
        }
        binding.textProtectionCount.text =
            String.format(Locale.getDefault(), "%d", protectionCount)

        updateLsposed()
        updateTargetSummary(states, installed)
        updateLastEvent()
    }

    private fun updateLsposed() {
        val service = RemoteBridge.service()
        if (service == null) {
            binding.textLsposed.text = getString(R.string.lsposed_disconnected)
            return
        }
        val scopeCount = TargetProfiles.ALL.count {
            RemoteBridge.scopeContains(it.packageName)
        }
        val framework = RemoteBridge.frameworkLabel()
        binding.textLsposed.text = buildString {
            append(getString(R.string.lsposed_connected))
            if (!framework.isNullOrBlank()) {
                append(" · ")
                append(framework)
            }
            append(" · ")
            append(getString(R.string.lsposed_scope_count, scopeCount, TargetProfiles.ALL.size))
        }
    }

    private fun updateTargetSummary(
        states: Map<String, io.tesoro.telemetrydisabler.data.RuntimeState>,
        installedTargets: Map<TargetProfile, Boolean>
    ) {
        val parts = TargetProfiles.ALL.map { profile ->
            val state = states[profile.packageName]
            val summaryState = state?.state
            val installed = installedTargets[profile] == true
            val label = displayCache.getOrPut(profile.packageName) {
                TargetDisplayLoader.load(requireContext(), profile)
            }.label
            val text = when {
                !installed -> getString(R.string.target_not_installed_short)
                summaryState == "READY" -> getString(R.string.hook_ready)
                summaryState == "FALLBACK" ||
                    summaryState == "UNSUPPORTED" ||
                    summaryState == "ERROR" -> getString(R.string.hook_unsupported)
                summaryState == null -> getString(R.string.hook_waiting)
                else -> summaryState
            }
            "$label $text"
        }
        binding.textTargetSummary.text = parts.joinToString("\n")
    }

    private fun updateLastEvent() {
        val event = RuntimeStore.events(requireContext(), 1).firstOrNull()
        if (event == null) {
            binding.textLastEvent.setText(R.string.last_event_none)
            return
        }
        val target = TargetProfiles.byPackage(event.appPackage)?.displayName
            ?: event.appPackage
            ?: "?"
        val time = formatTime(event.time)
        binding.textLastEvent.text = getString(
            R.string.last_event_value,
            target,
            event.message,
            time
        )
    }

    private fun formatTime(time: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.MEDIUM)
            .format(Date(time))

    companion object {
        private const val REFRESH_INTERVAL_MS = 3000L
    }
}