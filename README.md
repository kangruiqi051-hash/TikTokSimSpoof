# SIM Spoof · libxposed API 102

This fork of [TikTokSimSpoof](https://github.com/itachicoders/TikTokSimSpoof) applies one shared test preset to the ordinary Android apps selected in LSPosed. It excludes system apps, updated system apps and the configuration app itself. The original TikTok packages remain suggested targets.

## Upgrading from the legacy build

1. Use an API 102 compatible framework. Check the module scope **before restarting any selected app**. Previously selected non-TikTok apps now participate.
2. Launch SIM Spoof and wait for the API 102 connection indicator. Select your preset and save it again. Legacy XML is not imported. Without a saved preset, the module makes no changes.
3. Restart the selected apps. After changing scope or disabling the module, restart the affected apps again.

Settings are shared via RemotePreferences. Leave optional subscriber fields blank to preserve Android’s normal results. Never enter real subscriber identifiers. The module changes selected Android method results in the scoped processes. It does not change the actual SIM, network, IP, GPS, device time zone or server-side account settings.

## Optional process time zone

Enable ALSO SPOOF TIME ZONE, tap the time zone button and choose from the list. Search by city, region or current UTC offset. Save and restart the selected apps. This setting is independent of carrier presets. Turn it off, save and restart to restore the device default. Older configurations default to off.

At package startup the module sets the Java default time zone and the process TZ environment variable for native libc local time. Child processes may inherit TZ. Absolute timestamps and the system time zone stay unchanged. Explicit zones, cached formatters, WebView, independent time zone databases and later changes to the process defaults may behave differently.

## Building

Use JDK 21, the Android 37 SDK platform and Build Tools 37.0.0. Set ANDROID_HOME or sdk.dir in local.properties. Run ./gradlew :app:assembleRelease and sign the unsigned APK with your own key. Updating an installed package requires the same signing identity.

MIT license. See [LICENSE](LICENSE) for upstream attribution.
