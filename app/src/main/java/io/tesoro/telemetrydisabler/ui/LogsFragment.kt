package io.tesoro.telemetrydisabler.ui

import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import io.tesoro.telemetrydisabler.R
import io.tesoro.telemetrydisabler.data.AppPrefs
import io.tesoro.telemetrydisabler.data.LogEvent
import io.tesoro.telemetrydisabler.data.LogExporter
import io.tesoro.telemetrydisabler.data.LogPolicy
import io.tesoro.telemetrydisabler.data.RemoteBridge
import io.tesoro.telemetrydisabler.data.parseLogEvents
import io.tesoro.telemetrydisabler.databinding.FragmentLogsBinding

class LogsFragment : Fragment() {

    private var _binding: FragmentLogsBinding? = null
    private val binding get() = _binding!!
    private lateinit var adapter: LogAdapter

    private val handler = Handler(Looper.getMainLooper())
    private val refreshRunnable = Runnable { refresh() }
    private val runtimePrefListener =
        SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> scheduleRefresh() }

    private var listenerRegistered = false
    private var lastRaw: String? = null
    private var lastCompact: Boolean? = null
    private var lastServiceConnected: Boolean? = null
    private var visibleEvents: List<LogEvent> = emptyList()
    private var visibleCompact = false
    private var pendingExportJson: String? = null
    private val exportDocument = registerForActivityResult(
        ActivityResultContracts.CreateDocument(LogExporter.MIME_TYPE)
    ) { uri -> writeExport(uri) }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLogsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        adapter = LogAdapter()
        binding.recyclerLogs.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerLogs.adapter = adapter
        binding.recyclerLogs.setHasFixedSize(true)
        binding.recyclerLogs.setItemViewCacheSize(20)
        binding.recyclerLogs.itemAnimator = null
        binding.buttonClear.setOnClickListener { clearLogs() }
        binding.buttonExport.setOnClickListener { exportLogs() }
        refresh()
    }

    override fun onResume() {
        super.onResume()
        handler.removeCallbacks(refreshRunnable)
        registerRuntimeListener()
        refresh()
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(refreshRunnable)
        unregisterRuntimeListener()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            handler.removeCallbacks(refreshRunnable)
            unregisterRuntimeListener()
        } else {
            registerRuntimeListener()
            refresh()
        }
    }

    override fun onDestroyView() {
        handler.removeCallbacks(refreshRunnable)
        unregisterRuntimeListener()
        lastRaw = null
        lastCompact = null
        lastServiceConnected = null
        super.onDestroyView()
        _binding = null
    }

    private fun registerRuntimeListener() {
        if (listenerRegistered) return
        RemoteBridge.runtimePrefs().registerOnSharedPreferenceChangeListener(runtimePrefListener)
        listenerRegistered = true
    }

    private fun unregisterRuntimeListener() {
        if (!listenerRegistered) return
        RemoteBridge.runtimePrefs().unregisterOnSharedPreferenceChangeListener(runtimePrefListener)
        listenerRegistered = false
    }

    private fun scheduleRefresh() {
        handler.removeCallbacks(refreshRunnable)
        handler.postDelayed(refreshRunnable, DEBOUNCE_MS)
    }

    private fun refresh() {
        if (!isAdded) return
        val compact = AppPrefs(requireContext()).compactLogs
        val raw = RemoteBridge.eventsJson()
        val serviceConnected = RemoteBridge.service() != null
        if (raw == lastRaw && compact == lastCompact && serviceConnected == lastServiceConnected) {
            return
        }
        lastRaw = raw
        lastCompact = compact
        lastServiceConnected = serviceConnected

        val events = parseLogEvents(raw).let { all ->
            if (compact) all.filter { LogPolicy.isEssential(it.type) } else all
        }
        visibleEvents = events
        visibleCompact = compact
        binding.buttonExport.isEnabled = events.isNotEmpty()
        val layoutManager = binding.recyclerLogs.layoutManager as? LinearLayoutManager
        val wasAtTop = layoutManager == null ||
            layoutManager.findFirstVisibleItemPosition() <= 0
        adapter.submitList(events) {
            if (wasAtTop && _binding != null) {
                binding.recyclerLogs.scrollToPosition(0)
            }
        }

        binding.recyclerLogs.visibility = if (events.isEmpty()) View.GONE else View.VISIBLE
        binding.textEmpty.visibility = if (events.isEmpty()) View.VISIBLE else View.GONE
        binding.textEmpty.setText(
            when {
                !serviceConnected -> R.string.logs_waiting_lsposed
                compact -> R.string.logs_empty_compact
                else -> R.string.logs_empty
            }
        )
    }

    private fun exportLogs() {
        if (visibleEvents.isEmpty()) {
            Toast.makeText(requireContext(), R.string.export_logs_empty, Toast.LENGTH_SHORT).show()
            return
        }
        val context = context ?: return
        val json = runCatching {
            LogExporter.buildJson(
                context = context,
                events = visibleEvents.toList(),
                compactLogs = visibleCompact
            )
        }.getOrNull()
        if (json == null) {
            Toast.makeText(context, R.string.export_logs_failed, Toast.LENGTH_SHORT).show()
            return
        }
        pendingExportJson = json
        exportDocument.launch(LogExporter.fileName())
    }

    private fun writeExport(uri: android.net.Uri?) {
        val json = pendingExportJson
        pendingExportJson = null
        val context = context ?: return
        if (uri == null || json == null) return
        runCatching {
            val output = context.contentResolver.openOutputStream(uri)
                ?: error("cannot open export stream")
            output.bufferedWriter(Charsets.UTF_8).use { it.write(json) }
        }.onSuccess {
            Toast.makeText(context, R.string.export_logs_success, Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(context, R.string.export_logs_failed, Toast.LENGTH_SHORT).show()
        }
    }

    private fun clearLogs() {
        RemoteBridge.clearEvents()
        Toast.makeText(requireContext(), R.string.toast_cleared, Toast.LENGTH_SHORT).show()
        refresh()
    }

    companion object {
        private const val DEBOUNCE_MS = 150L
    }
}