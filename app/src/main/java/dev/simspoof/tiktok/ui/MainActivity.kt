package dev.simspoof.tiktok.ui

import android.app.Dialog
import androidx.core.widget.doAfterTextChanged
import java.util.TimeZone
import java.util.Locale
import android.content.SharedPreferences
import dev.simspoof.tiktok.SimApp
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import dev.simspoof.tiktok.R
import dev.simspoof.tiktok.config.SimProfile
import dev.simspoof.tiktok.config.SpoofConfig
import dev.simspoof.tiktok.databinding.ActivityMainBinding

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private var remote: SharedPreferences? = null
    private var initialized = false
    private var currentConfig = SpoofConfig()
    private var selectedProfile: SimProfile? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnSave.isEnabled = false
        binding.btnReset.isEnabled = false
        (application as SimApp).connection.observe(this) { service ->
            remote = runCatching { service?.getRemotePreferences(SpoofConfig.PREFS_NAME) }.getOrNull()
            binding.btnSave.isEnabled = remote != null
            binding.btnReset.isEnabled = remote != null
            binding.status.text = if (remote != null) "API 102 connected · all selected user apps"
                else "Enable in LSPosed and reopen"
            val prefs = remote ?: return@observe
            if (!initialized && prefs.contains(SpoofConfig.KEY_JSON)) {
                currentConfig = SpoofConfig.fromPrefs(prefs)
                loadFieldsFromConfig(currentConfig)
                updateSelectedCountryButton(SimProfile.entries.find { it.config.simOperatorMccMnc == currentConfig.simOperatorMccMnc })
            }
            initialized = true
        }
        loadFieldsFromConfig(currentConfig)
        setupListeners()
        updateSelectedCountryButton(null)
    }

    private fun loadFieldsFromConfig(cfg: SpoofConfig) = with(binding) {
        switchEnabled.isChecked = cfg.enabled
        etSimCountryIso.setText(cfg.simCountryIso)
        etSimOperatorMccMnc.setText(cfg.simOperatorMccMnc)
        etSimOperatorName.setText(cfg.simOperatorName)
        etNetworkCountryIso.setText(cfg.networkCountryIso)
        etNetworkOperatorMccMnc.setText(cfg.networkOperatorMccMnc)
        etNetworkOperatorName.setText(cfg.networkOperatorName)
        etLine1Number.setText(cfg.line1Number)
        etSubscriberId.setText(cfg.subscriberId)
        switchSpoofZone.isChecked = cfg.timeZoneId != null
        selectZone(cfg.timeZoneId ?: TimeZone.getDefault().id)
        btnZone.visibility = if (cfg.timeZoneId != null) View.VISIBLE else View.GONE
        switchSpoofLocale.isChecked = cfg.spoofLocale
        etLocaleLanguage.setText(cfg.localeLanguage)
        etLocaleCountry.setText(cfg.localeCountry)
        groupLocale.visibility = if (cfg.spoofLocale) View.VISIBLE else View.GONE
    }

    private fun buildConfigFromFields(): SpoofConfig = with(binding) {
        return SpoofConfig(
            enabled = switchEnabled.isChecked,
            simCountryIso = etSimCountryIso.text.toString().trim().lowercase(),
            simOperatorMccMnc = etSimOperatorMccMnc.text.toString().trim(),
            simOperatorName = etSimOperatorName.text.toString().trim(),
            networkCountryIso = etNetworkCountryIso.text.toString().trim().lowercase(),
            networkOperatorMccMnc = etNetworkOperatorMccMnc.text.toString().trim(),
            networkOperatorName = etNetworkOperatorName.text.toString().trim(),
            line1Number = etLine1Number.text.toString().trim(),
            subscriberId = etSubscriberId.text.toString().trim(),
            timeZoneId = selectedZone.takeIf { switchSpoofZone.isChecked },
            spoofLocale = switchSpoofLocale.isChecked,
            localeLanguage = etLocaleLanguage.text.toString().trim(),
            localeCountry = etLocaleCountry.text.toString().trim()
        )
    }

    private fun updateSelectedCountryButton(profile: SimProfile?) = with(binding) {
        if (profile == null) {
            btnCountryPicker.text = "🌍  Choose country preset..."
            tvSelectedCarrier.visibility = View.GONE
        } else {
            btnCountryPicker.text = "${profile.flag}  ${profile.countryName}"
            tvSelectedCarrier.text = "Carrier: ${profile.carrierName}  •  MCC/MNC: ${profile.config.simOperatorMccMnc}"
            tvSelectedCarrier.visibility = View.VISIBLE
        }
    }

    private fun persist(): Boolean {
        val saved = runCatching { SpoofConfig.save(requireNotNull(remote), currentConfig) }.getOrDefault(false)
        if (!saved) Toast.makeText(this, "Save failed. Reopen after enabling LSPosed.", Toast.LENGTH_LONG).show()
        return saved
    }

    private fun setupListeners() = with(binding) {
        btnCountryPicker.setOnClickListener { showCountryPickerDialog() }

        switchSpoofZone.setOnCheckedChangeListener { _, checked ->
            btnZone.visibility = if (checked) View.VISIBLE else View.GONE
        }
        btnZone.setOnClickListener { showZonePicker() }
        switchSpoofLocale.setOnCheckedChangeListener { _, checked ->
            groupLocale.visibility = if (checked) View.VISIBLE else View.GONE
        }

        btnSave.setOnClickListener {
            val next = buildConfigFromFields()
            if (next.timeZoneId != null && next.timeZoneId !in java.util.TimeZone.getAvailableIDs()) {
                showZonePicker()
                return@setOnClickListener
            }
            currentConfig = next
            if (!persist()) return@setOnClickListener
            Toast.makeText(this@MainActivity,
                "✅ Saved! Restart selected apps to apply.", Toast.LENGTH_LONG).show()
        }

        btnReset.setOnClickListener {
            currentConfig = SpoofConfig()
            if (!persist()) return@setOnClickListener
            loadFieldsFromConfig(currentConfig)
            selectedProfile = null
            updateSelectedCountryButton(null)
            Toast.makeText(this@MainActivity, "Reset to defaults", Toast.LENGTH_SHORT).show()
        }
    }

    private var selectedZone = TimeZone.getDefault().id

    private fun zoneLabel(id: String, now: Long): String {
        val minutes = TimeZone.getTimeZone(id).getOffset(now) / 60000
        val abs = kotlin.math.abs(minutes)
        val sign = if (minutes < 0) "-" else "+"
        return String.format(Locale.ROOT, "%s   UTC%s%02d:%02d", id, sign, abs / 60, abs % 60)
    }

    private fun selectZone(id: String) {
        selectedZone = id
        binding.btnZone.text = zoneLabel(id, System.currentTimeMillis()) + "  ▾"
    }

    private fun showZonePicker() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_country_picker)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.findViewById<TextView>(R.id.picker_title).text = "SELECT TIME ZONE"
        dialog.findViewById<View>(R.id.btn_close_dialog).setOnClickListener { dialog.dismiss() }
        val search = dialog.findViewById<EditText>(R.id.et_search_country)
        search.hint = "Tokyo, Asia, UTC+09:00…"
        val list = dialog.findViewById<RecyclerView>(R.id.rv_countries)
        list.layoutManager = LinearLayoutManager(this)
        val now = System.currentTimeMillis()
        val priority = listOf(selectedZone, TimeZone.getDefault().id, "Asia/Tokyo",
            "Asia/Shanghai", "Asia/Singapore", "Asia/Seoul", "UTC").distinct()
        val all = TimeZone.getAvailableIDs().distinct()
            .sortedWith(compareBy<String> { priority.indexOf(it).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }.thenBy { it })
            .map { it to zoneLabel(it, now) }
        var rows = all
        list.adapter = object : RecyclerView.Adapter<ZoneHolder>() {
            override fun getItemCount() = rows.size
            override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ZoneHolder {
                val label = TextView(parent.context)
                val pad = (16 * resources.displayMetrics.density).toInt()
                label.setPadding(pad, pad, pad, pad)
                label.layoutParams = RecyclerView.LayoutParams(-1, -2)
                label.textSize = 15f
                return ZoneHolder(label)
            }
            override fun onBindViewHolder(holder: ZoneHolder, position: Int) {
                val (id, label) = rows[position]
                val current = id == selectedZone
                holder.label.text = if (current) "✓  $label" else label
                holder.label.setTextColor(getColor(if (current) R.color.accent_green else R.color.text_primary))
                holder.label.setOnClickListener {
                    selectZone(id)
                    dialog.dismiss()
                }
            }
        }
        search.doAfterTextChanged { text ->
            val query = text.toString().trim().replace(' ', '_')
            rows = all.filter { it.second.contains(query, ignoreCase = true) }
            list.adapter?.notifyDataSetChanged()
            list.scrollToPosition(0)
        }
        dialog.show()
        dialog.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.85).toInt())
    }

    private class ZoneHolder(val label: TextView) : RecyclerView.ViewHolder(label)

    private fun showCountryPickerDialog() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_country_picker)
        dialog.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            (resources.displayMetrics.heightPixels * 0.85).toInt()
        )
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        val etSearch = dialog.findViewById<EditText>(R.id.et_search_country)
        val rvCountries = dialog.findViewById<RecyclerView>(R.id.rv_countries)

        val allProfiles = SimProfile.entries.toList()
        val adapter = CountryAdapter(allProfiles) { profile ->
            selectedProfile = profile
            val cfg = profile.config.copy(
                enabled = binding.switchEnabled.isChecked,
                timeZoneId = selectedZone.takeIf { binding.switchSpoofZone.isChecked },
                spoofLocale = true
            )
            loadFieldsFromConfig(cfg)
            updateSelectedCountryButton(profile)
            dialog.dismiss()
        }

        rvCountries.layoutManager = LinearLayoutManager(this)
        rvCountries.adapter = adapter

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, st: Int, c: Int, a: Int) = Unit
            override fun onTextChanged(s: CharSequence?, st: Int, b: Int, c: Int) {
                val query = s.toString().trim().lowercase()
                val filtered = if (query.isEmpty()) allProfiles
                else allProfiles.filter {
                    it.countryName.lowercase().contains(query) ||
                            it.carrierName.lowercase().contains(query) ||
                            it.config.simCountryIso.lowercase().contains(query)
                }
                adapter.updateList(filtered)
            }
            override fun afterTextChanged(e: Editable?) = Unit
        })

        dialog.show()
    }

    private inner class CountryAdapter(
        private var items: List<SimProfile>,
        private val onClick: (SimProfile) -> Unit
    ) : RecyclerView.Adapter<CountryAdapter.VH>() {

        inner class VH(view: View) : RecyclerView.ViewHolder(view) {
            val tvFlag: TextView = view.findViewById(R.id.tv_flag)
            val tvCountry: TextView = view.findViewById(R.id.tv_country)
            val tvCarrier: TextView = view.findViewById(R.id.tv_carrier)
            val tvMcc: TextView = view.findViewById(R.id.tv_mcc)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
            val v = layoutInflater.inflate(R.layout.item_country, parent, false)
            return VH(v)
        }

        override fun onBindViewHolder(holder: VH, position: Int) {
            val p = items[position]
            holder.tvFlag.text = p.flag
            holder.tvCountry.text = p.countryName
            holder.tvCarrier.text = p.carrierName
            holder.tvMcc.text = p.config.simOperatorMccMnc
            holder.itemView.setOnClickListener { onClick(p) }
            val isSelected = p == selectedProfile
            holder.itemView.alpha = if (isSelected) 1f else 0.85f
            holder.tvCountry.setTextColor(
                if (isSelected) getColor(R.color.accent_green)
                else getColor(R.color.text_primary)
            )
        }

        override fun getItemCount() = items.size

        fun updateList(newItems: List<SimProfile>) {
            items = newItems
            notifyDataSetChanged()
        }
    }
}
