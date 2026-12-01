package com.amin.tablock;

import android.app.admin.DeviceAdminReceiver;

public class TabLockAdminReceiver extends DeviceAdminReceiver {
    // Being an active device administrator helps prevent ordinary uninstall until deactivated.
    // It does not make the app impossible to remove in recovery, safe mode or with privileged access.
}
