# Tab Lock 1.3

Android/Java app-locking prototype for Samsung Galaxy Tab A 7.0 (SM-T285), Android 5.1+.

## Permanent PIN app locks

- Tab Lock itself requires the administrator PIN on launch and asks again after the user leaves and returns.
- Select installed apps to protect them with the same PIN.
- Settings, Google Play, Galaxy Store and recognized Android package installers are protected by default.
- A valid PIN unlocks the selected foreground app without an expiry timer. Access is cleared when another unrelated package becomes active, the display turns off, the guard service restarts, or the device reboots. Settings, the stores and Package Installer share one PIN-authorized session so an install/uninstall handoff between them does not require repeated PIN entry.
- Repeated wrong PIN attempts trigger increasing temporary delays. This is a brute-force protection delay, not an app-unlock timer.
- PINs are at least 6 digits. The PIN is not stored; a PBKDF2 hash with a random salt is stored.

## System-level install/uninstall protection

Accessibility protects the Settings, store and installer interfaces. For Android to block installation, uninstallation and app-management controls system-wide, Tab Lock must be provisioned as **Device Owner**.

When one of the install-management apps is PIN-unlocked, Device Owner restrictions remain lifted while Android hands the task between Settings, a store and Package Installer. They are restored when the user leaves that group for an unrelated app. The selected-app lock itself depends on the Accessibility service; if that service is disabled, ordinary app locks stop working. Device Administrator alone is not equivalent to Device Owner.

Device Owner provisioning generally requires a freshly reset/unprovisioned device and ADB. Back up the device first. After installing this package and connecting USB debugging, run:

```bash
adb shell dpm set-device-owner com.amin.tablock.debug/com.amin.tablock.TabLockAdminReceiver
```

The app includes an authenticated Device Owner exit action. On newer Android versions, `clearDeviceOwnerApp` is deprecated and intended mainly for testing; Android may leave some policies in place, so a factory reset might still be necessary. Only provision devices you are authorized to manage.

## Browser behavior

- Keeps the real Chrome and Firefox apps and existing home-screen shortcuts; no WebView replacement is used.
- Checks additional legacy and alternate address-bar view IDs to improve support for older Chrome releases (including Chrome 95) and Firefox variants.
- When Firefox search is detected, the suggestion panel is dismissed before the notice appears; closing the notice should return to the previous page rather than leave the pending search available.
- The × control on the app-lock screen returns to the device home screen without revealing the protected app underneath.
- Allows direct website addresses.
- Uses Android Accessibility to detect likely search text in the browser address bar, clear it, and show a blocked-search notice.
- Blocks navigation to several known search-engine domains because some browser versions expose only the host (not the full result path) to Accessibility.

**Important limitation:** this is best-effort UI monitoring, not a browser-engine policy or network filter. Search suggestions or results may briefly appear before the service reacts; browser updates may change accessibility identifiers; unknown search engines may not be recognized; website-internal search forms are not blocked. Test on the actual device before relying on it.

## Build with GitHub Actions

See `GITHUB_GUIDE_FA.md` for beginner-friendly GitHub Desktop steps on Windows.


1. Put the contents of this `TabLock` folder in the root of a GitHub repository, including `.github/workflows`.
2. Push to `main`, or manually run **Build TabLock APK** under Actions.
3. Download the `TabLock-debug-apk` artifact. It contains `app-debug.apk`.

## Technical details

- Application ID (debug APK): `com.amin.tablock.debug`
- minSdk 22 / targetSdk 28 / compileSdk 35
- Android Gradle Plugin 8.6.1, Gradle 8.7, JDK 17
- versionName: `1.3.0`

The source was reviewed, but an actual APK build has not yet been verified in this environment. GitHub Actions is the build verification step; runtime behavior still needs testing on the target tablet and installed browser versions.
