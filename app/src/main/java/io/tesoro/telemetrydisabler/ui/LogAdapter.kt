package io.tesoro.telemetrydisabler.ui

import android.content.Context
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import io.tesoro.telemetrydisabler.R
import io.tesoro.telemetrydisabler.data.LogEvent
import io.tesoro.telemetrydisabler.data.TargetInfoLoader
import io.tesoro.telemetrydisabler.databinding.ItemLogBinding
import java.text.DateFormat
import java.util.Date

class LogAdapter : ListAdapter<LogEvent, LogAdapter.ViewHolder>(DIFF) {

    private val dateFormat = DateFormat.getDateTimeInstance(
        DateFormat.SHORT,
        DateFormat.MEDIUM
    )
    private val appLabelCache = mutableMapOf<String, String>()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemLogBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class ViewHolder(private val binding: ItemLogBinding) :
        RecyclerView.ViewHolder(binding.root) {

        fun bind(event: LogEvent) {
            val context = binding.root.context
            val appPackage = event.appPackage ?: TargetInfoLoader.PACKAGE_NAME
            binding.textLogTarget.text = appLabel(context, appPackage)
            binding.textLogPackage.text = appPackage

            binding.textLogType.setText(typeLabel(event.type))
            binding.textLogTime.text = if (event.time > 0L) {
                dateFormat.format(Date(event.time))
            } else {
                context.getString(R.string.log_time_unknown)
            }
            val message = formatMessage(context, event)
            binding.textLogMessage.text = event.host?.let { host ->
                context.getString(R.string.log_message_with_host, message, host)
            } ?: message
        }
    }

    private fun appLabel(context: Context, packageName: String): String =
        appLabelCache.getOrPut(packageName) {
            runCatching {
                val pm = context.packageManager
                val info = pm.getApplicationInfo(packageName, 0)
                pm.getApplicationLabel(info).toString()
            }.getOrDefault(packageName)
        }

    private fun typeLabel(type: String): Int = when (type) {
        "SPOOF" -> R.string.log_type_spoof
        "BLOCK" -> R.string.log_type_block
        "OBSERVE" -> R.string.log_type_observe
        "SELFTEST" -> R.string.log_type_selftest
        "REDACT" -> R.string.log_type_redact
        "INSTALL" -> R.string.log_type_install
        "NETWORK" -> R.string.log_type_network
        "ERROR" -> R.string.log_type_error
        else -> R.string.log_type_unknown
    }

    private fun formatMessage(context: Context, event: LogEvent): String {
        val raw = event.message
        return when (event.type) {
            "INSTALL" -> formatInstall(context, raw)
            "SPOOF" -> if (raw.contains("blocked carrier upload")) {
                context.getString(R.string.log_msg_spoof)
            } else {
                raw
            }
            "BLOCK" -> if (raw.contains("blocked carrier upload")) {
                context.getString(R.string.log_msg_block)
            } else {
                raw
            }
            "NETWORK" -> when {
                raw.contains("carrier", ignoreCase = true) ->
                    context.getString(R.string.log_msg_network)
                else -> raw
            }
            "REDACT" -> context.getString(R.string.log_msg_redact)
            "SELFTEST" -> when {
                raw.contains("returned true") ->
                    context.getString(R.string.log_msg_selftest_true)
                raw.contains("returned false") ->
                    context.getString(R.string.log_msg_selftest_false)
                raw.contains("unavailable", ignoreCase = true) ->
                    context.getString(R.string.log_msg_selftest_unavailable)
                raw.contains("failed", ignoreCase = true) ->
                    context.getString(R.string.log_msg_selftest_failed)
                else -> raw
            }
            "ERROR" -> if (raw.contains("failed to install", ignoreCase = true)) {
                context.getString(R.string.log_msg_hook_failed)
            } else {
                raw
            }
            else -> raw
        }
    }

    private fun formatInstall(context: Context, raw: String): String {
        val match = INSTALL_PATTERN.find(raw) ?: return raw
        val hooks = match.groupValues[1]
        val state = match.groupValues[2]
        val version = match.groupValues[3]
        val stateLabel = when (state) {
            "READY" -> context.getString(R.string.log_msg_hook_ready)
            "FALLBACK" -> context.getString(R.string.log_msg_hook_fallback)
            "UNSUPPORTED" -> context.getString(R.string.log_msg_hook_unsupported)
            else -> state
        }
        return context.getString(R.string.log_msg_hook_init, stateLabel, hooks, version)
    }

    companion object {
        private val INSTALL_PATTERN =
            Regex("""hooks=(\d+)\s+state=(\w+)\s+version=(\S+)""")

        private val DIFF = object : DiffUtil.ItemCallback<LogEvent>() {
            override fun areItemsTheSame(oldItem: LogEvent, newItem: LogEvent): Boolean =
                oldItem.time == newItem.time &&
                    oldItem.type == newItem.type &&
                    oldItem.message == newItem.message &&
                    oldItem.host == newItem.host &&
                    oldItem.appPackage == newItem.appPackage

            override fun areContentsTheSame(oldItem: LogEvent, newItem: LogEvent): Boolean =
                oldItem == newItem
        }
    }
}