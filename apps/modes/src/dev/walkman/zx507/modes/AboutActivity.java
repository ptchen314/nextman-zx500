package dev.walkman.zx507.modes;

import android.app.Activity;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.StatFs;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.AbsoluteSizeSpan;
import android.text.style.ForegroundColorSpan;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * nextman-zx500's About page, after Nextman's Device information for the NW-ZX300
 * (kevin0216/Patchman): the header (AboutHeader), the versions the system runs, and the
 * credits at the end. Settings, About phone, links here: the manifest puts this activity in
 * that page's tiles (IA_SETTINGS, category my_device_info), first, with the version as its
 * summary.
 */
public class AboutActivity extends Activity {
    /** Projects this build stands on, and who made them; the last column of the README's list. */
    private static final String[][] CREDITS = {
        {"walkman-zx507", "RedHatOnTop"},
        {"Nextman", "Kevinowo"},
        {"ZX500-USB-DAC", "remove"},
        {"TrebleDroid", "phhusson"},
        {"microG", "microG Project"},
        {"tinyalsa", "tinyalsa"},
    };

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setBackgroundDrawable(new ColorDrawable(Style.BLACK));
        getWindow().setStatusBarColor(Style.BLACK);
        getWindow().setNavigationBarColor(Style.BLACK);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Style.BLACK);
        page.setPadding(0, Style.dp(this, 12), 0, Style.dp(this, 32));
        int side = Style.dp(this, 20);

        // The title, as on the mode screens.
        TextView title = Style.text(this, 13, Style.GOLD, Style.MEDIUM);
        title.setLetterSpacing(0.16f);
        title.setAllCaps(true);
        title.setText(R.string.about_title);
        title.setPadding(side, 0, side, 0);
        title.setGravity(Gravity.CENTER_VERTICAL);
        page.addView(title, new LinearLayout.LayoutParams(-1, Style.dp(this, 28)));
        View rule = new View(this);
        rule.setBackgroundColor(Style.LINE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, Math.max(1, Style.dp(this, 0.7f)));
        lp.topMargin = Style.dp(this, 6);
        lp.leftMargin = side;
        lp.rightMargin = side;
        page.addView(rule, lp);

        page.addView(new AboutHeader(this, model(), getString(R.string.about_by),
                getString(R.string.nextman_version),
                getString(R.string.about_android, Build.VERSION.RELEASE)),
                new LinearLayout.LayoutParams(-1, -2));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(side, Style.dp(this, 8), side, 0);
        row(body, getString(R.string.about_kernel), System.getProperty("os.version", "–"));
        row(body, getString(R.string.about_sony), sonyVersion());

        TextView credits = Style.text(this, 13, Style.MUTED, Style.LIGHT);
        credits.setText(R.string.about_credits);
        lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Style.dp(this, 28);
        lp.bottomMargin = Style.dp(this, 4);
        body.addView(credits, lp);
        for (String[] c : CREDITS) {
            SpannableStringBuilder s = new SpannableStringBuilder(c[0]);
            int start = s.length();
            s.append("  ").append(c[1]);
            s.setSpan(new AbsoluteSizeSpan(13, true), start, s.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new ForegroundColorSpan(Style.MUTED), start, s.length(),
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            TextView t = Style.text(this, 21, Style.TEXT, Style.LIGHT);
            t.setText(s);
            lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = Style.dp(this, 8);
            body.addView(t, lp);
        }
        page.addView(body, new LinearLayout.LayoutParams(-1, -2));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Style.BLACK);
        scroll.setFillViewport(true);
        scroll.addView(page, new ScrollView.LayoutParams(-1, -2));
        setContentView(scroll);
    }

    /** A title in grey over its value, as Settings' and Sony's info rows. */
    private void row(LinearLayout parent, String title, String value) {
        TextView t = Style.text(this, 13, Style.MUTED, Style.LIGHT);
        t.setText(title);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Style.dp(this, 16);
        parent.addView(t, lp);
        TextView v = Style.text(this, 19, Style.TEXT, Style.LIGHT);
        v.setText(value);
        lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = Style.dp(this, 4);
        parent.addView(v, lp);
    }

    /**
     * The model. Both players of the series report NW-ZX500Series; they differ in storage,
     * 16 GB for the NW-ZX505 and 64 GB for the NW-ZX507.
     */
    private static String model() {
        long data = new StatFs(Environment.getDataDirectory().getPath()).getTotalBytes();
        return data > 24L << 30 ? "NW–ZX507" : "NW–ZX505";
    }

    /** The Sony firmware the vendor partition came from: 4.06.00 in its fingerprint. */
    private static String sonyVersion() {
        String[] f = Props.get("ro.vendor.build.fingerprint").split("/");
        return f.length > 3 && !f[3].isEmpty() ? f[3] : "–";
    }
}
