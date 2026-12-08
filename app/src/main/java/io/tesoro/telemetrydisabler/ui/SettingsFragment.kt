package io.tesoro.telemetrydisabler.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import io.tesoro.telemetrydisabler.R
import io.tesoro.telemetrydisabler.data.AppPrefs
import io.tesoro.telemetrydisabler.data.RemoteBridge
import io.tesoro.telemetrydisabler.data.RuntimeStore
import io.tesoro.telemetrydisabler.data.TargetProfiles
import io.tesoro.telemetrydisabler.databinding.FragmentSettingsBinding

class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
val prefs = AppPrefs(requireContext())
        binding.switchCompactLogs.isChecked = prefs.compactLogs

        binding.switchCompactLogs.setOnCheckedChangeListener { _, checked ->
            AppPrefs(requireContext()).compactLogs = checked
            if (checked) {
                RuntimeStore.pruneForCompact(requireContext())
            }
            RemoteBridge.syncConfig()
        }

        val versionName = runCatching {
            requireContext().packageManager
                .getPackageInfo(requireContext().packageName, 0)
                .versionName
        }.getOrNull() ?: getString(R.string.module_version_unknown)
        binding.textAppVersion.text = getString(R.string.version_label) + " " + versionName
        binding.textTargetPackage.text =
            getString(R.string.target_package_label) + " " +
                TargetProfiles.ALL.joinToString(" / ") { it.packageName }
        refreshModuleState()
    }

    override fun onResume() {
        super.onResume()
        refreshModuleState()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    private fun refreshModuleState() {
        binding.textModuleState.text = getString(
            if (RemoteBridge.service() != null) {
                R.string.module_state_active
            } else {
                R.string.module_state_inactive
            }
        )
    }
}
