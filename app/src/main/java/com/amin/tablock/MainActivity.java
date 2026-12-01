package com.amin.tablock;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class MainActivity extends Activity {

    private static final int COLOR_BACKGROUND = 0xFFF1F8FA;
    private static final int COLOR_TEXT = 0xFF153442;
    private static final int COLOR_MUTED = 0xFF647D87;
    private static final int COLOR_TEAL = 0xFF087F8C;
    private static final int COLOR_AQUA = 0xFF62D5D0;

    private boolean authenticated = false;
    private boolean reauthRequired = false;
    private LinearLayout content;
    private LinearLayout activeCard;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (PinStore.isPinSet(this)) {
            askForMainPin();
        } else {
            askToCreatePin();
        }
    }

    @Override protected void onResume() {
        super.onResume();
        PinStore.clearSessionUnlock(this);
        DeviceOwnerController.refresh(this);
        if (reauthRequired && authenticated) {
            reauthRequired = false;
            authenticated = false;
            askForMainPin();
        }
    }

    @Override protected void onStop() {
        super.onStop();
        if (authenticated && !isFinishing()) reauthRequired = true;
    }

    private void askToCreatePin() {
        final EditText first = new EditText(this);
        first.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        first.setHint("PIN (حداقل ۶ رقم)");
        final EditText second = new EditText(this);
        second.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        second.setHint("تکرار PIN");
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), 0);
        form.addView(first);
        form.addView(second);

        new AlertDialog.Builder(this)
                .setTitle("ساخت PIN مدیر")
                .setMessage("یک PIN عددی انتخاب کن. آن را در جای امنی نگه دار؛ بازیابی خودکار PIN وجود ندارد.")
                .setView(form)
                .setCancelable(false)
                .setPositiveButton("ذخیره", (dialog, which) -> {
                    String a = first.getText().toString();
                    String b = second.getText().toString();
                    if (a.length() < 6 || !a.equals(b)) {
                        Toast.makeText(this, "PIN باید حداقل ۶ رقم باشد و دو ورودی یکسان باشند.", Toast.LENGTH_LONG).show();
                        askToCreatePin();
                        return;
                    }
                    try {
                        PinStore.setPin(this, a);
                        authenticated = true;
                        renderDashboard();
                    } catch (Exception e) {
                        Toast.makeText(this, "ذخیره PIN انجام نشد.", Toast.LENGTH_LONG).show();
                        askToCreatePin();
                    }
                })
                .show();
    }

    private void askForMainPin() {
        final EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setHint("PIN مدیر");
        String lockMessage = PinStore.isLockedOut(this)
                ? "به‌دلیل چند تلاش ناموفق، ورود موقتاً محدود شده است. زمان باقی‌مانده: "
                    + Math.max(1L, PinStore.getLockoutRemainingMs(this) / 1000L) + " ثانیه."
                : "برای تغییر تنظیمات، PIN را وارد کن.";
        new AlertDialog.Builder(this)
                .setTitle("ورود به Tab Lock")
                .setMessage(lockMessage)
                .setView(input)
                .setCancelable(false)
                .setPositiveButton("ورود", (dialog, which) -> {
                    if (PinStore.verifyPin(this, input.getText().toString())) {
                        authenticated = true;
                        renderDashboard();
                    } else {
                        String msg = PinStore.isLockedOut(this)
                                ? "ورود موقتاً قفل شد. چند لحظه بعد دوباره تلاش کن."
                                : "PIN اشتباه است.";
                        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
                        askForMainPin();
                    }
                })
                .show();
    }

    private void renderDashboard() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(COLOR_BACKGROUND);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(18), dp(18), dp(18), dp(28));
        scroll.addView(content);

        addHero();

        addSection("وضعیت محافظت", "نمای کلی سرویس‌ها و مرورگرهای شناسایی‌شده");
        addStatusLine("سرویس دسترس‌پذیری", isAccessibilityServiceEnabled());
        addStatusLine("Device Administrator", isDeviceAdminActive());
        addStatusLine("Device Owner", DeviceOwnerController.isDeviceOwner(this));
        addInfo("تعداد برنامه‌های انتخاب‌شده برای قفل: " + PinStore.getUserLockedPackages(this).size());

        addSection("مرورگرها و کنترل جست‌وجو", "بازکردن سایت با نشانی مستقیم مجاز است؛ جست‌وجوی عبارتی مسدود می‌شود.");
        addBrowserInfo("Google Chrome", browserVersion(new String[] {
                AppPackages.CHROME, "com.chrome.beta", "com.chrome.dev", "com.chrome.canary",
                "com.google.android.apps.chrome", "org.chromium.chrome"
        }));
        addBrowserInfo("Mozilla Firefox", browserVersion(new String[] {
                AppPackages.FIREFOX, "org.mozilla.firefox_beta", "org.mozilla.fenix",
                "org.mozilla.firefox_nightly", "org.mozilla.fennec_aurora"
        }));
        addInfo("نسخه‌های قدیمی‌تر Chrome مثل 95 هم از طریق شناسه‌های جایگزین نوار آدرس بررسی می‌شوند.");
        addInfo("در Firefox هنگام تشخیص جست‌وجو، پنل پیشنهادها بسته می‌شود تا با بستن پیام، نتیجهٔ جست‌وجو باقی نماند.");
        addButton("بازکردن تنظیمات دسترس‌پذیری", v -> openAccessibilitySettings());

        addSection("قفل برنامه‌ها", "برنامه‌هایی را که می‌خواهی هنگام اجرا PIN بخواهند انتخاب کن.");
        addButton("انتخاب برنامه‌های قفل‌شونده", v -> showInstalledAppsPicker());
        addInfo("مرورگرها در این فهرست نیستند؛ کنترل آن‌ها از بخش مرورگرها انجام می‌شود.");

        addSection("مدیریت نصب و حذف", "برای محدودیت سیستمی نصب/حذف، Device Owner لازم است.");
        addButton("راهنمای فعال‌سازی Device Owner", v -> showDeviceOwnerGuide());
        addButton("فعال‌کردن Device Administrator", v -> activateDeviceAdmin());
        if (DeviceOwnerController.isDeviceOwner(this)) {
            addInfo("وضعیت: Device Owner فعال است؛ محدودیت‌های سیستمی نصب و حذف اعمال می‌شوند.");
            addButton("خروج از حالت Device Owner", v -> exitDeviceOwner());
        } else {
            addInfo("وضعیت: Device Owner فعال نیست. Device Administrator به‌تنهایی قفل کامل نصب/حذف ایجاد نمی‌کند.");
        }

        addSection("امنیت مدیر", "مدیریت رمز ورود به تنظیمات Tab Lock.");
        addButton("تغییر PIN مدیر", v -> changePin());

        TextView footer = new TextView(this);
        footer.setText("Tab Lock · نسخهٔ ۱٫۳\nانضباط، آزادی می‌آفریند.");
        footer.setTextColor(COLOR_MUTED);
        footer.setTextSize(12);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, dp(18), 0, dp(8));
        content.addView(footer, matchWrap());

        setContentView(scroll);
    }

    private void addHero() {
        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(dp(22), dp(22), dp(22), dp(22));
        hero.setBackground(gradient(new int[] { 0xFF07384B, 0xFF087F8C, 0xFF17A9A7 }, dp(24)));

        LinearLayout brandRow = new LinearLayout(this);
        brandRow.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = new TextView(this);
        mark.setText("🔒");
        mark.setTextSize(30);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(circle(0x335CE0DC));
        LinearLayout.LayoutParams markParams = new LinearLayout.LayoutParams(dp(54), dp(54));
        brandRow.addView(mark, markParams);

        LinearLayout brandText = new LinearLayout(this);
        brandText.setOrientation(LinearLayout.VERTICAL);
        brandText.setPadding(dp(12), 0, 0, 0);
        TextView brand = new TextView(this);
        brand.setText("TAB LOCK");
        brand.setTextColor(0xFFFFFFFF);
        brand.setTextSize(13);
        brand.setLetterSpacing(0.12f);
        brand.setTypeface(null, Typeface.BOLD);
        brandText.addView(brand, matchWrap());
        TextView tagline = new TextView(this);
        tagline.setText("کنترل آگاهانهٔ فضای دیجیتال");
        tagline.setTextColor(0xFFD8F4F3);
        tagline.setTextSize(12);
        brandText.addView(tagline, matchWrap());
        brandRow.addView(brandText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        hero.addView(brandRow, matchWrap());

        TextView headline = new TextView(this);
        headline.setText("تمرکز، انتخاب توست.");
        headline.setTextColor(0xFFFFFFFF);
        headline.setTextSize(25);
        headline.setTypeface(null, Typeface.BOLD);
        headline.setPadding(0, dp(22), 0, dp(6));
        hero.addView(headline, matchWrap());

        TextView description = new TextView(this);
        description.setText("برنامه‌های مزاحم را مدیریت کن و برای استفاده از آن‌ها یک مرز روشن داشته باش.");
        description.setTextColor(0xFFE0F5F4);
        description.setTextSize(14);
        description.setLineSpacing(dp(3), 1f);
        hero.addView(description, matchWrap());

        TextView quote = new TextView(this);
        quote.setText("انضباط، آزادی می‌آفریند.");
        quote.setTextColor(0xFFFFFFFF);
        quote.setTextSize(13);
        quote.setTypeface(null, Typeface.BOLD);
        quote.setPadding(0, dp(18), 0, 0);
        hero.addView(quote, matchWrap());

        LinearLayout.LayoutParams params = matchWrap();
        params.bottomMargin = dp(18);
        content.addView(hero, params);
    }

    private void addSection(String title, String subtitle) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(15), dp(16), dp(16));
        card.setBackground(rounded(0xFFFFFFFF, dp(20), 0xFFE1ECEF, dp(1)));
        LinearLayout.LayoutParams cardParams = matchWrap();
        cardParams.bottomMargin = dp(14);
        content.addView(card, cardParams);
        activeCard = card;

        TextView heading = new TextView(this);
        heading.setText(title);
        heading.setTextColor(COLOR_TEXT);
        heading.setTextSize(17);
        heading.setTypeface(null, Typeface.BOLD);
        activeCard.addView(heading, matchWrap());
        TextView hint = new TextView(this);
        hint.setText(subtitle);
        hint.setTextColor(COLOR_MUTED);
        hint.setTextSize(12);
        hint.setPadding(0, dp(4), 0, dp(10));
        activeCard.addView(hint, matchWrap());
    }

    private void addStatusLine(String label, boolean enabled) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(5), 0, dp(5));

        TextView name = new TextView(this);
        name.setText(label);
        name.setTextColor(COLOR_TEXT);
        name.setTextSize(13);
        row.addView(name, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));

        TextView state = new TextView(this);
        state.setText(enabled ? "فعال" : "غیرفعال");
        state.setTextSize(11);
        state.setTypeface(null, Typeface.BOLD);
        state.setTextColor(enabled ? 0xFF176B56 : 0xFF8A5A31);
        state.setGravity(Gravity.CENTER);
        state.setPadding(dp(12), dp(5), dp(12), dp(5));
        state.setBackground(rounded(enabled ? 0xFFE0F4EC : 0xFFFFF0DF, dp(30), 0x00000000, 0));
        row.addView(state, new LinearLayout.LayoutParams(dp(88), LinearLayout.LayoutParams.WRAP_CONTENT));
        activeCard.addView(row, matchWrap());
    }

    private void addBrowserInfo(String browser, String status) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(0, dp(7), 0, dp(7));
        TextView name = new TextView(this);
        name.setText(browser);
        name.setTextColor(COLOR_TEXT);
        name.setTextSize(14);
        name.setTypeface(null, Typeface.BOLD);
        row.addView(name, matchWrap());
        TextView detail = new TextView(this);
        detail.setText(status);
        detail.setTextColor(COLOR_MUTED);
        detail.setTextSize(12);
        detail.setPadding(0, dp(2), 0, 0);
        row.addView(detail, matchWrap());
        activeCard.addView(row, matchWrap());
    }

    private String browserVersion(String[] packages) {
        PackageManager pm = getPackageManager();
        for (String packageName : packages) {
            try {
                PackageInfo info = pm.getPackageInfo(packageName, 0);
                String version = info.versionName == null ? "نسخه نامشخص" : "نسخه " + info.versionName;
                return "نصب‌شده · " + version;
            } catch (PackageManager.NameNotFoundException ignored) { }
        }
        return "در دستگاه پیدا نشد";
    }

    private void addInfo(String text) {
        TextView item = new TextView(this);
        item.setText("•  " + text);
        item.setTextSize(12);
        item.setTextColor(COLOR_MUTED);
        item.setLineSpacing(dp(2), 1f);
        item.setPadding(0, dp(5), 0, dp(5));
        activeCard.addView(item, matchWrap());
    }

    private void addButton(String text, View.OnClickListener listener) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(14);
        button.setTypeface(null, Typeface.BOLD);
        button.setTextColor(0xFFFFFFFF);
        button.setPadding(dp(14), dp(5), dp(14), dp(5));
        button.setBackground(rounded(COLOR_TEAL, dp(14), 0x00000000, 0));
        button.setOnClickListener(listener);
        LinearLayout.LayoutParams params = matchWrap();
        params.topMargin = dp(8);
        activeCard.addView(button, params);
    }

    private void openAccessibilitySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Exception e) {
            Toast.makeText(this, "بازکردن تنظیمات دسترس‌پذیری ممکن نشد.", Toast.LENGTH_LONG).show();
        }
    }

    private void showInstalledAppsPicker() {
        final List<ApplicationInfo> apps = new ArrayList<>();
        PackageManager pm = getPackageManager();
        for (ApplicationInfo app : pm.getInstalledApplications(PackageManager.GET_META_DATA)) {
            if (app.packageName.equals(getPackageName())) continue;
            if ((app.flags & ApplicationInfo.FLAG_SYSTEM) != 0) continue;
            if (AppPackages.isCoreLockedPackage(app.packageName) || AppPackages.isBrowser(app.packageName)) continue;
            apps.add(app);
        }
        Collections.sort(apps, new Comparator<ApplicationInfo>() {
            @Override public int compare(ApplicationInfo a, ApplicationInfo b) {
                Collator collator = Collator.getInstance();
                return collator.compare(pm.getApplicationLabel(a).toString(), pm.getApplicationLabel(b).toString());
            }
        });

        final CharSequence[] labels = new CharSequence[apps.size()];
        final boolean[] checked = new boolean[apps.size()];
        final Set<String> selected = PinStore.getUserLockedPackages(this);
        for (int i = 0; i < apps.size(); i++) {
            labels[i] = pm.getApplicationLabel(apps.get(i));
            checked[i] = selected.contains(apps.get(i).packageName);
        }

        new AlertDialog.Builder(this)
                .setTitle("برنامه‌های قفل‌شونده")
                .setMultiChoiceItems(labels, checked, (dialog, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton("ذخیره", (dialog, which) -> {
                    Set<String> result = new HashSet<>();
                    for (int i = 0; i < apps.size(); i++) {
                        if (checked[i]) result.add(apps.get(i).packageName);
                    }
                    PinStore.setUserLockedPackages(this, result);
                    Toast.makeText(this, "فهرست برنامه‌ها ذخیره شد.", Toast.LENGTH_SHORT).show();
                    renderDashboard();
                })
                .setNegativeButton("انصراف", null)
                .show();
    }

    private void activateDeviceAdmin() {
        DevicePolicyManager manager = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        ComponentName admin = new ComponentName(this, TabLockAdminReceiver.class);
        if (manager != null && manager.isAdminActive(admin)) {
            Toast.makeText(this, "Device Administrator از قبل فعال است.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent intent = new Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
        intent.putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, admin);
        intent.putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "برای دشوارکردن حذف عادی Tab Lock، مدیر دستگاه را فعال کن.");
        startActivity(intent);
    }

    private void showDeviceOwnerGuide() {
        String command = "adb shell dpm set-device-owner com.amin.tablock.debug/com.amin.tablock.TabLockAdminReceiver";
        new AlertDialog.Builder(this)
                .setTitle("فعال‌سازی قفل سیستمی")
                .setMessage("این مرحله از داخل برنامه قابل اعطا نیست. Device Owner معمولاً باید روی دستگاه تازه‌راه‌اندازی‌شده و پیش از افزودن حساب‌ها تنظیم شود. فعال‌سازی می‌تواند به راه‌اندازی مجدد کارخانه‌ای و رایانه با ADB نیاز داشته باشد.\n\nپس از نصب APK و اتصال USB با USB debugging، دستور زیر را اجرا کن:\n\n" + command + "\n\nقبل از انجام این کار از اطلاعات تبلت پشتیبان بگیر. اگر Device Owner فعال شود، نصب و حذف برنامه‌ها به‌صورت سیستمی محدود می‌شود و محدودیت فقط در نشست PIN ابزارهای مدیریت نصب/حذف برداشته می‌شود.")
                .setPositiveButton("متوجه شدم", null)
                .show();
    }

    private void exitDeviceOwner() {
        new AlertDialog.Builder(this)
                .setTitle("خروج از Device Owner")
                .setMessage("این کار محافظت Device Owner را غیرفعال می‌کند. در نسخه‌های جدید اندروید ممکن است همهٔ محدودیت‌های باقی‌مانده پاک نشوند و گاهی بازنشانی کارخانه‌ای لازم شود. فقط در صورت اطمینان ادامه بده.")
                .setNegativeButton("انصراف", null)
                .setPositiveButton("خروج", (dialog, which) -> {
                    DeviceOwnerController.setInstallManagementLocked(this, false);
                    DeviceOwnerController.allowTabLockUninstall(this);
                    try {
                        DevicePolicyManager dpm = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
                        if (dpm != null && dpm.isDeviceOwnerApp(getPackageName())) {
                            dpm.clearDeviceOwnerApp(getPackageName());
                            Toast.makeText(this, "مدیریت Device Owner غیرفعال شد.", Toast.LENGTH_LONG).show();
                            renderDashboard();
                        }
                    } catch (Exception e) {
                        DeviceOwnerController.refresh(this);
                        Toast.makeText(this, "خروج انجام نشد؛ وضعیت دستگاه را بررسی کن.", Toast.LENGTH_LONG).show();
                    }
                })
                .show();
    }

    private boolean isDeviceAdminActive() {
        DevicePolicyManager manager = (DevicePolicyManager) getSystemService(DEVICE_POLICY_SERVICE);
        return manager != null && manager.isAdminActive(new ComponentName(this, TabLockAdminReceiver.class));
    }

    private boolean isAccessibilityServiceEnabled() {
        String enabled = Settings.Secure.getString(getContentResolver(),
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null) return false;
        ComponentName expected = new ComponentName(this, GuardAccessibilityService.class);
        return enabled.toLowerCase().contains(expected.flattenToString().toLowerCase());
    }

    private void changePin() {
        final EditText current = new EditText(this);
        current.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        current.setHint("PIN فعلی");
        final EditText next = new EditText(this);
        next.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        next.setHint("PIN جدید (حداقل ۶ رقم)");
        final EditText confirm = new EditText(this);
        confirm.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        confirm.setHint("تکرار PIN جدید");
        LinearLayout form = new LinearLayout(this);
        form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(18), dp(4), dp(18), 0);
        form.addView(current);
        form.addView(next);
        form.addView(confirm);
        new AlertDialog.Builder(this)
                .setTitle("تغییر PIN")
                .setView(form)
                .setPositiveButton("ذخیره", (dialog, which) -> {
                    String a = current.getText().toString();
                    String b = next.getText().toString();
                    if (!PinStore.verifyPin(this, a)) {
                        Toast.makeText(this, "PIN فعلی اشتباه است.", Toast.LENGTH_LONG).show();
                    } else if (b.length() < 6 || !b.equals(confirm.getText().toString())) {
                        Toast.makeText(this, "PIN جدید باید حداقل ۶ رقم باشد و با تکرار آن یکسان باشد.", Toast.LENGTH_LONG).show();
                    } else {
                        try {
                            PinStore.setPin(this, b);
                            Toast.makeText(this, "PIN تغییر کرد.", Toast.LENGTH_SHORT).show();
                        } catch (Exception e) {
                            Toast.makeText(this, "تغییر PIN انجام نشد.", Toast.LENGTH_LONG).show();
                        }
                    }
                })
                .setNegativeButton("انصراف", null)
                .show();
    }

    private GradientDrawable gradient(int[] colors, int radius) {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, colors);
        drawable.setCornerRadius(radius);
        return drawable;
    }

    private GradientDrawable rounded(int fillColor, int radius, int strokeColor, int strokeWidth) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fillColor);
        drawable.setCornerRadius(radius);
        if (strokeWidth > 0) drawable.setStroke(strokeWidth, strokeColor);
        return drawable;
    }

    private GradientDrawable circle(int fillColor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(fillColor);
        return drawable;
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
