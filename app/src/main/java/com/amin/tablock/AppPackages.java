package com.amin.tablock;

import android.content.Context;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/** Package names used by the browser guard and the app-lock policy. */
public final class AppPackages {
    public static final String CHROME = "com.android.chrome";
    public static final String FIREFOX = "org.mozilla.firefox";
    public static final String SETTINGS = "com.android.settings";
    public static final String PLAY_STORE = "com.android.vending";
    public static final String GALAXY_STORE = "com.sec.android.app.samsungapps";

    private static final Set<String> CHROME_PACKAGES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    CHROME,
                    "com.chrome.beta",
                    "com.chrome.dev",
                    "com.chrome.canary",
                    "com.google.android.apps.chrome",
                    "org.chromium.chrome"
            )));

    private static final Set<String> FIREFOX_PACKAGES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    FIREFOX,
                    "org.mozilla.firefox_beta",
                    "org.mozilla.fenix",
                    "org.mozilla.firefox_nightly",
                    "org.mozilla.fennec_aurora",
                    "org.mozilla.focus",
                    "org.mozilla.klar"
            )));

    private static final Set<String> BROWSERS = buildBrowserSet();

    private static final Set<String> INSTALLERS = new HashSet<>(Arrays.asList(
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.sec.android.app.install"
    ));

    private AppPackages() { }

    private static Set<String> buildBrowserSet() {
        Set<String> result = new HashSet<>(CHROME_PACKAGES);
        result.addAll(FIREFOX_PACKAGES);
        return Collections.unmodifiableSet(result);
    }

    public static boolean isBrowser(String packageName) {
        return packageName != null && BROWSERS.contains(packageName);
    }

    public static boolean isChrome(String packageName) {
        return packageName != null && CHROME_PACKAGES.contains(packageName);
    }

    public static boolean isFirefox(String packageName) {
        return packageName != null && FIREFOX_PACKAGES.contains(packageName);
    }

    public static Set<String> getChromePackages() {
        return CHROME_PACKAGES;
    }

    public static Set<String> getFirefoxPackages() {
        return FIREFOX_PACKAGES;
    }

    public static boolean isInstaller(String packageName) {
        return packageName != null && INSTALLERS.contains(packageName);
    }

    public static boolean isInstallManagerPackage(String packageName) {
        return SETTINGS.equals(packageName) || PLAY_STORE.equals(packageName)
                || GALAXY_STORE.equals(packageName) || isInstaller(packageName);
    }

    public static boolean isCoreLockedPackage(String packageName) {
        return isInstallManagerPackage(packageName);
    }

    public static boolean isProtected(Context context, String packageName) {
        return isCoreLockedPackage(packageName)
                || PinStore.getUserLockedPackages(context).contains(packageName);
    }

    public static Set<String> getCorePackages() {
        Set<String> result = new HashSet<>(BROWSERS);
        result.add(SETTINGS);
        result.add(PLAY_STORE);
        result.add(GALAXY_STORE);
        result.addAll(INSTALLERS);
        return result;
    }
}
