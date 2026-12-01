package com.amin.tablock;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class LockActivity extends Activity {
    public static final String EXTRA_BLOCKED_PACKAGE = "blocked_package";
    private String blockedPackage = "";
    private EditText pinInput;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                | WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        blockedPackage = getIntent().getStringExtra(EXTRA_BLOCKED_PACKAGE);
        if (blockedPackage == null) blockedPackage = "";
        buildScreen();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        String value = intent.getStringExtra(EXTRA_BLOCKED_PACKAGE);
        if (value != null) blockedPackage = value;
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(24), dp(18), dp(24), dp(28));
        root.setBackgroundColor(0xFF0B2433);

        FrameLayout header = new FrameLayout(this);
        TextView title = new TextView(this);
        title.setText("Tab Lock");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(25);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        header.addView(title, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(52)));

        TextView close = new TextView(this);
        close.setText("×");
        close.setTextColor(0xFFFFFFFF);
        close.setTextSize(30);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("رفتن به صفحه اصلی");
        close.setBackground(makeCircle(0xFF1E5364));
        close.setOnClickListener(v -> goHomeAndDismiss());
        FrameLayout.LayoutParams closeParams = new FrameLayout.LayoutParams(dp(46), dp(46), Gravity.END | Gravity.CENTER_VERTICAL);
        header.addView(close, closeParams);
        root.addView(header, matchWrap());

        TextView icon = new TextView(this);
        icon.setText("🔒");
        icon.setTextSize(46);
        icon.setGravity(Gravity.CENTER);
        icon.setPadding(0, dp(34), 0, dp(16));
        root.addView(icon, matchWrap());

        TextView message = new TextView(this);
        message.setText("این برنامه قفل است\nبرای ادامه، PIN مدیر را وارد کن.");
        message.setTextColor(0xFFE2F6F8);
        message.setTextSize(17);
        message.setGravity(Gravity.CENTER);
        message.setLineSpacing(dp(5), 1f);
        message.setPadding(0, dp(8), 0, dp(28));
        root.addView(message, matchWrap());

        pinInput = new EditText(this);
        pinInput.setSingleLine(true);
        pinInput.setInputType(2 | 16);
        pinInput.setHint("PIN مدیر");
        pinInput.setTextColor(0xFFFFFFFF);
        pinInput.setHintTextColor(0xFF9EB8C2);
        pinInput.setGravity(Gravity.CENTER);
        pinInput.setTextSize(22);
        pinInput.setPadding(dp(12), 0, dp(12), 0);
        pinInput.setBackground(makeRounded(0xFF163747, dp(14), 0xFF397E8C, dp(1)));
        root.addView(pinInput, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(58)));

        Button unlock = new Button(this);
        unlock.setText("بازکردن با PIN");
        unlock.setTextColor(0xFF052B36);
        unlock.setAllCaps(false);
        unlock.setTextSize(16);
        unlock.setBackground(makeRounded(0xFF62D5D0, dp(14), 0x00000000, 0));
        unlock.setOnClickListener(v -> verifyAndUnlock());
        LinearLayout.LayoutParams buttonParams = matchWrap();
        buttonParams.topMargin = dp(18);
        root.addView(unlock, buttonParams);

        TextView hint = new TextView(this);
        hint.setText("×  بستن این پنجره، تو را به صفحه اصلی می‌برد؛ برنامه قفل‌شده باز نمی‌شود.");
        hint.setTextColor(0xFF9AB7C2);
        hint.setTextSize(12);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(4), dp(22), dp(4), 0);
        root.addView(hint, matchWrap());

        setContentView(root);
    }

    private void verifyAndUnlock() {
        if (PinStore.isLockedOut(this)) {
            long seconds = Math.max(1L, PinStore.getLockoutRemainingMs(this) / 1000L);
            Toast.makeText(this, "تلاش‌ها موقتاً محدود شده‌اند؛ " + seconds + " ثانیه صبر کن.", Toast.LENGTH_LONG).show();
            return;
        }
        String pin = pinInput.getText().toString();
        if (PinStore.verifyPin(this, pin)) {
            PinStore.unlockPackageForSession(this, blockedPackage);
            DeviceOwnerController.refresh(this);
            Toast.makeText(this, "برنامه تا زمان خروج باز است.", Toast.LENGTH_SHORT).show();
            finish();
        } else {
            pinInput.setText("");
            String message = PinStore.isLockedOut(this)
                    ? "تلاش‌های ناموفق زیاد شد؛ ورود موقتاً قفل شد."
                    : "PIN اشتباه است";
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
        }
    }

    private void goHomeAndDismiss() {
        // Never just finish this Activity: doing so could reveal the blocked app behind it.
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            home.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            startActivity(home);
            finish();
        } catch (Exception e) {
            Toast.makeText(this, "بازکردن صفحه اصلی ممکن نشد؛ قفل همچنان فعال است.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onBackPressed() {
        // Back is intentionally disabled; use the close control to return safely home.
    }

    private android.graphics.drawable.GradientDrawable makeCircle(int color) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        drawable.setColor(color);
        return drawable;
    }

    private android.graphics.drawable.GradientDrawable makeRounded(int color, int radius, int strokeColor, int strokeWidth) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(radius);
        if (strokeWidth > 0) drawable.setStroke(strokeWidth, strokeColor);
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
