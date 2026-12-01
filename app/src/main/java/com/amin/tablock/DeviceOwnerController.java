package com.amin.tablock;

import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.os.UserManager;

/** Applies system install/uninstall restrictions only when TabLock is Device Owner. */
public final class DeviceOwnerController {
    private DeviceOwnerController() { }

    private static DevicePolicyManager manager(Context context) {
        return (DevicePolicyManager) context.getSystemService(Context.DEVICE_POLICY_SERVICE);
    }

    private static ComponentName admin(Context context) {
        return new ComponentName(context, TabLockAdminReceiver.class);
    }

    public static boolean isDeviceOwner(Context context) {
        DevicePolicyManager dpm = manager(context);
        return dpm != null && dpm.isDeviceOwnerApp(context.getPackageName());
    }

    public static void refresh(Context context) {
        if (!isDeviceOwner(context)) return;
        setInstallManagementLocked(context, !PinStore.isInstallAdminUnlockedForSession(context));
    }

    public static void setInstallManagementLocked(Context context, boolean locked) {
        DevicePolicyManager dpm = manager(context);
        if (dpm == null || !dpm.isDeviceOwnerApp(context.getPackageName())) return;
        ComponentName admin = admin(context);

        applyRestriction(dpm, admin, UserManager.DISALLOW_INSTALL_APPS, locked);
        applyRestriction(dpm, admin, UserManager.DISALLOW_UNINSTALL_APPS, locked);
        applyRestriction(dpm, admin, UserManager.DISALLOW_APPS_CONTROL, locked);

        // The guard itself must stay protected even while another manager app is
        // PIN-unlocked. Only the authenticated Device Owner exit clears this block.
        try {
            dpm.setUninstallBlocked(admin, context.getPackageName(), true);
        } catch (SecurityException ignored) {
            // Device Owner provisioning or OS policy support is missing.
        } catch (IllegalArgumentException ignored) {
            // Some OEM builds may not implement this policy identically.
        }
    }

    private static void applyRestriction(DevicePolicyManager dpm, ComponentName admin,
                                         String restriction, boolean locked) {
        try {
            if (locked) dpm.addUserRestriction(admin, restriction);
            else dpm.clearUserRestriction(admin, restriction);
        } catch (SecurityException ignored) {
            // The caller can still use the Accessibility PIN gate.
        } catch (IllegalArgumentException ignored) {
            // Continue applying the remaining policies on OEM-specific builds.
        }
    }

    public static void allowTabLockUninstall(Context context) {
        DevicePolicyManager dpm = manager(context);
        if (dpm == null || !dpm.isDeviceOwnerApp(context.getPackageName())) return;
        try {
            dpm.setUninstallBlocked(admin(context), context.getPackageName(), false);
        } catch (SecurityException ignored) {
            // The app remains protected if the policy cannot be changed.
        } catch (IllegalArgumentException ignored) {
            // Some OEM builds may not implement this policy identically.
        }
    }
}
