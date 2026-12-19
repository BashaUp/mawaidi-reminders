package com.abumuhammad.reminders;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

/** «تواصل معنا»: نموذج الاقتراحات داخل التطبيق. */
public class ContactActivity extends Activity {
    public static final String FORM_URL =
            "https://docs.google.com/forms/d/e/1FAIpQLSen9wJRoJm4QPEUHBc4h3P9maWti7H-kHK_qEynI9PNGlhgDQ/viewform";

    private WebView web;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Ui.EMERALD);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        header.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 14));

        LinearLayout row = Ui.row(this);
        Button back = Ui.button(this, "➜ رجوع", Ui.EMERALD_DARK, Color.WHITE);
        back.setOnClickListener(v -> finish());
        row.addView(back);
        TextView title = Ui.text(this, "تواصل معنا", 22, Color.WHITE, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-2, -2);
        tp.setMargins(Ui.dp(this, 12), 0, 0, 0);
        row.addView(title, tp);
        header.addView(row);
        TextView note = Ui.text(this,
                "ملحوظة: لا تحتاج تسجيل الدخول في Google لإرسال رسالتك", 13, 0xFFD9EFE6, false);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.setMargins(0, Ui.dp(this, 8), 0, 0);
        header.addView(note, np);
        root.addView(header);

        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        root.addView(progress, new LinearLayout.LayoutParams(-1, Ui.dp(this, 4)));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        web.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view, String url) {
                progress.setVisibility(View.GONE);
            }
        });
        web.loadUrl(FORM_URL);
        root.addView(web, new LinearLayout.LayoutParams(-1, 0, 1));

        setContentView(root);
    }

    @Override public void onBackPressed() {
        if (web != null && web.canGoBack()) web.goBack();
        else super.onBackPressed();
    }
}
