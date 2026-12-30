package dev.simspoof.tiktok.hook

import android.content.pm.ApplicationInfo
import android.system.Os
import android.telephony.TelephonyManager
import android.telephony.SubscriptionInfo
import android.util.Log
import dev.simspoof.tiktok.config.SpoofConfig
import io.github.libxposed.api.XposedModule
import io.github.libxposed.api.XposedModuleInterface.PackageReadyParam
import java.util.Locale
import java.util.TimeZone

class MainHook : XposedModule() {
    override fun onPackageReady(param: PackageReadyParam) {
        if (!param.isFirstPackage || param.packageName == "dev.simspoof.tiktok") return
        val info = param.applicationInfo
        val system = ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP
        if (info.flags and system != 0 || info.uid % 100000 !in 10000..19999) return
        val cfg = runCatching {
            SpoofConfig.fromPrefs(getRemotePreferences(SpoofConfig.PREFS_NAME))
        }.getOrElse {
            log(Log.ERROR, "SimSpoof", "RemotePreferences unavailable", it)
            return
        }
        if (!cfg.enabled) {
            log(Log.INFO, "SimSpoof", "Disabled or no saved preset")
            return
        }
        cfg.timeZoneId?.let { id ->
            // Process-local only. Apply before the app creates its formatters.
            runCatching {
                require(id in TimeZone.getAvailableIDs())
                TimeZone.setDefault(TimeZone.getTimeZone(id))
                // Bionic uses the process TZ environment variable for local time.
                // A native failure must not disable the Java default or other hooks.
                runCatching {
                    Os.setenv("TZ", id, true)
                }.onFailure { log(Log.WARN, "SimSpoof", "Cannot set process TZ", it) }
                log(Log.INFO, "SimSpoof", "${param.packageName} timeZone=${TimeZone.getDefault().id}")
            }.onFailure { log(Log.WARN, "SimSpoof", "Cannot apply time zone", it) }
        }
        var installed = 0
        var failed = 0
        fun replace(type: Class<*>, method: String, value: Any) {
            try {
                hook(type.getDeclaredMethod(method)).intercept { value }
                installed++
            } catch (error: Throwable) {
                failed++
                log(Log.WARN, "SimSpoof", "Cannot hook $method", error)
            }
        }
        val tm = TelephonyManager::class.java
        replace(tm, "getSimCountryIso", cfg.simCountryIso)
        replace(tm, "getNetworkCountryIso", cfg.networkCountryIso)
        replace(tm, "getSimOperator", cfg.simOperatorMccMnc)
        replace(tm, "getNetworkOperator", cfg.networkOperatorMccMnc)
        replace(tm, "getSimOperatorName", cfg.simOperatorName)
        replace(tm, "getNetworkOperatorName", cfg.networkOperatorName)
        replace(tm, "getSimState", cfg.simState)
        replace(tm, "getPhoneType", cfg.phoneType)
        replace(tm, "getNetworkType", cfg.networkType)
        replace(tm, "getDataNetworkType", cfg.networkType)
        replace(tm, "getVoiceNetworkType", cfg.networkType)
        if (cfg.line1Number.isNotBlank()) replace(tm, "getLine1Number", cfg.line1Number)
        if (cfg.subscriberId.isNotBlank()) replace(tm, "getSubscriberId", cfg.subscriberId)
        if (cfg.iccId.isNotBlank()) replace(tm, "getSimSerialNumber", cfg.iccId)
        replace(tm, "getMmsUserAgent", "Android/${cfg.networkCountryIso.uppercase()}")
        replace(tm, "getMmsUAProfUrl", "")
        replace(tm, "isNetworkRoaming", false)
        replace(SubscriptionInfo::class.java, "getCountryIso", cfg.simCountryIso)
        if (cfg.iccId.isNotBlank()) replace(SubscriptionInfo::class.java, "getIccId", cfg.iccId)
        if (cfg.spoofLocale) replace(Locale::class.java, "getDefault", Locale(cfg.localeLanguage, cfg.localeCountry))
        log(Log.INFO, "SimSpoof", "API $apiVersion RemotePreferences ${param.packageName} sim=${cfg.simCountryIso} network=${cfg.networkCountryIso} hooks=$installed failures=$failed")
    }
}
