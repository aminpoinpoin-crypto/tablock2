package com.amin.tablock;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.inputmethod.InputMethodInfo;
import android.view.inputmethod.InputMethodManager;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

import java.util.Locale;

/**
 * Monitors the address bars of supported browser packages. Direct addresses are allowed;
 * omnibox searches and recognizable search-engine result pages are sent back/cleared.
 * This remains best-effort UI protection, not a browser-engine or network filter.
 */
public class GuardAccessibilityService extends AccessibilityService {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private String pendingBrowser = null;
    private long lastSearchNotice = 0L;
    private long lastLockLaunch = 0L;
    private String lastLockPackage = "";
    private boolean screenOffReceiverRegistered = false;
    private Runnable pendingBrowserCheck;

    private final BroadcastReceiver screenOffReceiver = new BroadcastReceiver() {
        @Override public void onReceive(android.content.Context context, Intent intent) {
            if (intent != null && Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                PinStore.clearSessionUnlock(GuardAccessibilityService.this);
                DeviceOwnerController.refresh(GuardAccessibilityService.this);
            }
        }
    };

    private final Runnable policyRefresh = new Runnable() {
        @Override public void run() {
            DeviceOwnerController.refresh(GuardAccessibilityService.this);
            handler.postDelayed(this, 10000L);
        }
    };

    @Override public void onServiceConnected() {
        super.onServiceConnected();
        PinStore.clearSessionUnlock(this);
        DeviceOwnerController.refresh(this);
        if (!screenOffReceiverRegistered) {
            registerReceiver(screenOffReceiver, new IntentFilter(Intent.ACTION_SCREEN_OFF));
            screenOffReceiverRegistered = true;
        }
        handler.removeCallbacks(policyRefresh);
        handler.postDelayed(policyRefresh, 10000L);
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) return;
        final String packageName = event.getPackageName().toString();
        if (packageName.equals(getPackageName())) return;

        // Keyboard and system-shade windows are overlays, not app switches.
        if (isInputMethodPackage(packageName) || "com.android.systemui".equals(packageName)) return;

        String unlockedPackage = PinStore.getSessionUnlockedPackage(this);
        if (!unlockedPackage.isEmpty() && !unlockedPackage.equals(packageName)) {
            if (AppPackages.isInstallManagerPackage(unlockedPackage)
                    && AppPackages.isInstallManagerPackage(packageName)) {
                PinStore.unlockPackageForSession(this, packageName);
            } else {
                PinStore.clearSessionUnlock(this);
                DeviceOwnerController.refresh(this);
            }
        }

        if (AppPackages.isBrowser(packageName)) {
            scheduleBrowserCheck(packageName);
            return;
        }

        if (!AppPackages.isProtected(this, packageName)) return;
        if (PinStore.isPackageUnlockedForSession(this, packageName)) return;
        showLock(packageName);
    }

    private boolean isInputMethodPackage(String packageName) {
        InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (manager == null) return false;
        try {
            for (InputMethodInfo info : manager.getEnabledInputMethodList()) {
                if (packageName.equals(info.getPackageName())) return true;
            }
        } catch (Exception ignored) { }
        return false;
    }

    private void scheduleBrowserCheck(final String packageName) {
        if (pendingBrowserCheck != null) handler.removeCallbacks(pendingBrowserCheck);
        pendingBrowser = packageName;
        pendingBrowserCheck = new Runnable() {
            @Override public void run() {
                if (!packageName.equals(pendingBrowser)) return;
                inspectBrowser(packageName);
            }
        };
        // Allow a user to finish typing a direct address before checking the field.
        handler.postDelayed(pendingBrowserCheck, 600L);
    }

    private void inspectBrowser(String packageName) {
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        CharSequence rootPackage = root.getPackageName();
        if (rootPackage == null || !packageName.equals(rootPackage.toString())) {
            root.recycle();
            return;
        }

        AccessibilityNodeInfo address = findAddressNode(root);
        if (address != null) {
            CharSequence raw = address.getText();
            if (raw == null || raw.length() == 0) raw = address.getContentDescription();
            String value = raw == null ? "" : raw.toString().trim();
            boolean addressFocused = address.isFocused() || address.isAccessibilityFocused();
            if (!value.isEmpty() && addressFocused && isSearchLikeAddress(value)) {
                boolean cleared = clearNodeText(address);
                address.recycle();
                root.recycle();
                // Firefox versions can leave the typed query in the suggestion panel even
                // after the address node accepts ACTION_SET_TEXT. Close that panel first.
                showSearchBlocked(packageName, !cleared || AppPackages.isFirefox(packageName));
                return;
            }
            if (!value.isEmpty() && isSearchResultsUrl(value)) {
                address.recycle();
                root.recycle();
                showSearchBlocked(packageName, true);
                return;
            }
            address.recycle();
        }
        root.recycle();
    }

    /**
     * Chrome/Firefox have changed address-bar view IDs over time. Prefer known IDs, then
     * fall back to editable nodes whose hint/description identifies an address field.
     * The scoring prevents ordinary page text fields from being mistaken for the omnibox.
     */
    private AccessibilityNodeInfo findAddressNode(AccessibilityNodeInfo root) {
        AddressCandidate candidate = findBestAddressNode(root);
        if (candidate == null) return null;
        if (candidate.score < 55) {
            candidate.node.recycle();
            return null;
        }
        return candidate.node;
    }

    private AddressCandidate findBestAddressNode(AccessibilityNodeInfo node) {
        if (node == null) return null;
        int score = scoreAddressNode(node);
        AccessibilityNodeInfo bestNode = score > 0 ? AccessibilityNodeInfo.obtain(node) : null;
        int bestScore = score;

        for (int i = 0; i < node.getChildCount(); i++) {
            AccessibilityNodeInfo child = node.getChild(i);
            if (child == null) continue;
            AddressCandidate candidate = findBestAddressNode(child);
            child.recycle();
            if (candidate != null) {
                if (candidate.score > bestScore) {
                    if (bestNode != null) bestNode.recycle();
                    bestNode = candidate.node;
                    bestScore = candidate.score;
                } else {
                    candidate.node.recycle();
                }
            }
        }

        return bestNode == null ? null : new AddressCandidate(bestNode, bestScore);
    }

    private int scoreAddressNode(AccessibilityNodeInfo node) {
        int score = 0;
        CharSequence rawId = node.getViewIdResourceName();
        String id = rawId == null ? "" : rawId.toString().toLowerCase(Locale.US);

        String[] idTokens = new String[] {
                "url_bar", "urlbar", "omnibox", "location_bar", "url_view",
                "url_edit", "address_bar", "browser_toolbar_url", "search_box_text",
                "url_text", "toolbar_url", "locationbar", "omnibartextinput",
                "url_field", "origin_bar"
        };
        for (String token : idTokens) {
            if (id.contains(token)) {
                score = 120;
                break;
            }
        }

        String hint = "";
        if (Build.VERSION.SDK_INT >= 26) {
            CharSequence value = node.getHintText();
            if (value != null) hint = value.toString();
        }
        String description = node.getContentDescription() == null
                ? "" : node.getContentDescription().toString();
        if (looksLikeAddressHint(hint)) score = Math.max(score, 95);
        if (looksLikeAddressHint(description)) score = Math.max(score, 85);

        CharSequence classValue = node.getClassName();
        String className = classValue == null ? "" : classValue.toString().toLowerCase(Locale.US);
        if ((node.isEditable() || className.contains("edittext")
                || className.contains("autocompletetextview")) && score > 0) {
            score += 10;
        }
        return score;
    }

    private boolean looksLikeAddressHint(String raw) {
        if (raw == null || raw.trim().isEmpty()) return false;
        String value = raw.toLowerCase(Locale.US).trim();
        return value.contains("search or type")
                || value.contains("search or enter")
                || value.contains("search with google")
                || value.contains("web address")
                || value.contains("enter address")
                || value.equals("address bar")
                || value.equals("url");
    }

    private static final class AddressCandidate {
        final AccessibilityNodeInfo node;
        final int score;
        AddressCandidate(AccessibilityNodeInfo node, int score) {
            this.node = node;
            this.score = score;
        }
    }

    private boolean isSearchLikeAddress(String raw) {
        String value = raw.trim();
        if (value.isEmpty()) return false;
        String lower = value.toLowerCase(Locale.US);
        if (lower.equals("search or type web address") || lower.equals("search or type url")
                || lower.equals("search or enter address") || lower.equals("search or enter web address")
                || lower.equals("enter address") || lower.equals("search")) return false;
        if (value.matches("(?i)^(https?://|about:|chrome://|file://|ftp://|mailto:|intent://).*$")) return false;
        if (value.matches("(?i)^(localhost|127(?:\\.\\d{1,3}){3})(:\\d+)?([/?#].*)?$")) return false;
        // Accept a direct hostname (including an optional port/path); plain words and
        // strings with spaces remain searches.
        if (!value.contains(" ") && value.matches("(?i)^(www\\.)?[a-z0-9-]+(?:\\.[a-z0-9-]+)+(?:\\:\\d+)?(?:[/#?].*)?$")) {
            return false;
        }
        return true;
    }

    private boolean isSearchResultsUrl(String raw) {
        String candidate = raw.trim();
        if (!candidate.matches("(?i)^https?://.*")) candidate = "https://" + candidate;
        Uri uri;
        try { uri = Uri.parse(candidate); } catch (Exception e) { return false; }
        String host = uri.getHost();
        if (host == null) return false;
        host = host.toLowerCase(Locale.US);
        return host.equals("google.com") || host.endsWith(".google.com")
                || host.matches("^(www\\.)?google\\.(de|fr|es|it|ca|co\\.uk|com\\.au)$")
                || host.matches(".*\\.google\\.(de|co\\.uk|fr|es|it|ca|com\\.au)$")
                || host.equals("bing.com") || host.endsWith(".bing.com")
                || host.equals("duckduckgo.com") || host.endsWith(".duckduckgo.com")
                || host.equals("search.yahoo.com") || host.equals("yahoo.com") || host.endsWith(".yahoo.com")
                || host.equals("yandex.ru") || host.endsWith(".yandex.com")
                || host.equals("ecosia.org") || host.endsWith(".ecosia.org")
                || host.equals("search.brave.com") || host.equals("brave.com")
                || host.equals("startpage.com") || host.endsWith(".startpage.com")
                || host.equals("search.naver.com") || host.equals("qwant.com")
                || host.equals("search.aol.com");
    }

    private boolean clearNodeText(AccessibilityNodeInfo node) {
        try {
            Bundle args = new Bundle();
            args.putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "");
            return node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args);
        } catch (Exception ignored) {
            return false;
        }
    }

    @Override public boolean onKeyEvent(KeyEvent event) {
        if (event == null || event.getAction() != KeyEvent.ACTION_DOWN
                || event.getKeyCode() != KeyEvent.KEYCODE_ENTER) return false;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return false;
        CharSequence pkg = root.getPackageName();
        if (pkg == null || !AppPackages.isBrowser(pkg.toString())) {
            root.recycle();
            return false;
        }
        String packageName = pkg.toString();
        AccessibilityNodeInfo address = findAddressNode(root);
        root.recycle();
        if (address == null) return false;
        CharSequence raw = address.getText();
        if (raw == null || raw.length() == 0) raw = address.getContentDescription();
        String value = raw == null ? "" : raw.toString().trim();
        boolean block = (address.isFocused() || address.isAccessibilityFocused())
                && isSearchLikeAddress(value);
        boolean cleared = !block || clearNodeText(address);
        address.recycle();
        if (block) {
            showSearchBlocked(packageName, !cleared || AppPackages.isFirefox(packageName));
            return true;
        }
        return false;
    }

    private void showSearchBlocked(String packageName, boolean goBack) {
        // Firefox may keep its last typed search in the suggestion panel. Always
        // dismiss that panel before throttling the notice, so a quick retry is still
        // cleared/navigated away even if a notice was shown moments ago.
        if (goBack || AppPackages.isFirefox(packageName)) {
            performGlobalAction(GLOBAL_ACTION_BACK);
        }

        long now = System.currentTimeMillis();
        if (now - lastSearchNotice < 1400L) return;
        lastSearchNotice = now;
        pendingBrowser = null;
        if (pendingBrowserCheck != null) handler.removeCallbacks(pendingBrowserCheck);

        Intent intent = new Intent(this, SearchBlockedActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try { startActivity(intent); } catch (Exception ignored) { }
    }

    private void showLock(String packageName) {
        long now = System.currentTimeMillis();
        if (packageName.equals(lastLockPackage) && now - lastLockLaunch < 1100L) return;
        lastLockLaunch = now;
        lastLockPackage = packageName;
        Intent lock = new Intent(this, LockActivity.class);
        lock.putExtra(LockActivity.EXTRA_BLOCKED_PACKAGE, packageName);
        lock.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        try { startActivity(lock); } catch (Exception ignored) { }
    }

    @Override public void onInterrupt() {
        PinStore.clearSessionUnlock(this);
        DeviceOwnerController.refresh(this);
        if (pendingBrowserCheck != null) handler.removeCallbacks(pendingBrowserCheck);
        handler.removeCallbacks(policyRefresh);
        unregisterScreenOffReceiver();
    }

    @Override public void onDestroy() {
        PinStore.clearSessionUnlock(this);
        DeviceOwnerController.refresh(this);
        if (pendingBrowserCheck != null) handler.removeCallbacks(pendingBrowserCheck);
        handler.removeCallbacks(policyRefresh);
        unregisterScreenOffReceiver();
        super.onDestroy();
    }

    private void unregisterScreenOffReceiver() {
        if (!screenOffReceiverRegistered) return;
        try { unregisterReceiver(screenOffReceiver); } catch (IllegalArgumentException ignored) { }
        screenOffReceiverRegistered = false;
    }
}
