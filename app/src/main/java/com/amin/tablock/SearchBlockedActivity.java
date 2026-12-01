package com.amin.tablock;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/** A short notice shown after a browser search attempt has been cleared or navigated back. */
public class SearchBlockedActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setPadding(dp(22), dp(18), dp(22), dp(28));
        root.setBackgroundColor(0xFF0B2433);

        FrameLayout header = new FrameLayout(this);
        TextView close = new TextView(this);
        close.setText("×");
        close.setTextColor(0xFFFFFFFF);
        close.setTextSize(30);
        close.setGravity(Gravity.CENTER);
        close.setContentDescription("بستن پیام");
        android.graphics.drawable.GradientDrawable circle = new android.graphics.drawable.GradientDrawable();
        circle.setShape(android.graphics.drawable.GradientDrawable.OVAL);
        circle.setColor(0xFF1E5364);
        close.setBackground(circle);
        close.setOnClickListener(v -> finish());
        header.addView(close, new FrameLayout.LayoutParams(dp(46), dp(46), Gravity.END | Gravity.CENTER_VERTICAL));
        root.addView(header, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(52)));

        TextView icon = new TextView(this);
        icon.setText("🔒");
        icon.setTextSize(42);
        icon.setGravity(Gravity.CENTER);
        icon.setPadding(0, dp(24), 0, dp(14));
        root.addView(icon, matchWrap());

        TextView title = new TextView(this);
        title.setText("جست‌وجو مسدود شد");
        title.setTextColor(0xFFFFFFFF);
        title.setTextSize(23);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title, matchWrap());

        TextView message = new TextView(this);
        message.setText("در نوار آدرس فقط می‌توانی نشانی مستقیم یک سایت را وارد کنی.\nعبارت جست‌وجو پاک یا لغو شد؛ برای ادامه، نشانی مستقیم سایت را وارد کن.");
        message.setTextColor(0xFFD8EAF0);
        message.setTextSize(15);
        message.setGravity(Gravity.CENTER);
        message.setLineSpacing(dp(5), 1f);
        message.setPadding(0, dp(18), 0, dp(26));
        root.addView(message, matchWrap());

        TextView hint = new TextView(this);
        hint.setText("برای بستن این پیام، × را لمس کن.");
        hint.setTextColor(0xFF9AB7C2);
        hint.setTextSize(13);
        hint.setGravity(Gravity.CENTER);
        root.addView(hint, matchWrap());
        setContentView(root);
    }

    private LinearLayout.LayoutParams matchWrap() {
        return new LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
