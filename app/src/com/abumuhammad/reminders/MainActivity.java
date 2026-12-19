package com.abumuhammad.reminders;

import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.chrono.HijrahDate;
import java.util.*;

public class MainActivity extends Activity {
    private FrameLayout container;
    private LinearLayout navBar;
    private int screen = 0; // 0 calendar 1 list 2 settings
    private boolean hijriMode = true;
    private int viewYear, viewMonth; // in current mode calendar
    private String filter = "الكل";
    private float downX, downY;
    private Updater updater;

    private static final int REQ_EXPORT = 41, REQ_IMPORT = 42;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        Scheduler.ensureChannels(this);
        Scheduler.rescheduleAll(this);
        requestPermissionsIfNeeded();
        initViewDate();

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        container = new FrameLayout(this);
        root.addView(container, new LinearLayout.LayoutParams(-1, 0, 1));

        navBar = new LinearLayout(this);
        navBar.setOrientation(LinearLayout.HORIZONTAL);
        navBar.setBackgroundColor(Color.WHITE);
        navBar.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        navBar.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 10));
        root.addView(navBar, new LinearLayout.LayoutParams(-1, -2));

        setContentView(root);
        showScreen(0);
    }

    @Override protected void onResume() {
        super.onResume();
        showScreen(screen);
        if (updater == null) updater = new Updater(this);
        updater.maybeResumeInstall();
    }

    private void initViewDate() {
        if (hijriMode) {
            HijrahDate h = HijrahDate.now();
            viewYear = h.get(java.time.temporal.ChronoField.YEAR);
            viewMonth = h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR);
        } else {
            LocalDate d = LocalDate.now();
            viewYear = d.getYear(); viewMonth = d.getMonthValue();
        }
    }

    private void requestPermissionsIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    // ---------- navigation ----------
    private void buildNav() {
        navBar.removeAllViews();
        String[] labels = {"📅 التقويم", "🔔 المواعيد", "⚙ الإعدادات"};
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            Button btn = Ui.button(this, labels[i], screen == i ? Ui.EMERALD : 0xFFEDF3F0,
                    screen == i ? Color.WHITE : Ui.TEXT);
            btn.setOnClickListener(v -> showScreen(idx));
            styleAligned(btn);
            navBar.addView(btn, alignedParams(0, 0));
        }
    }

    private void showScreen(int s) {
        screen = s;
        buildNav();
        container.removeAllViews();
        View v = s == 0 ? calendarScreen() : s == 1 ? listScreen() : settingsScreen();
        container.addView(v);
    }

    @Override public boolean dispatchTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) { downX = e.getX(); downY = e.getY(); }
        if (e.getAction() == MotionEvent.ACTION_UP) {
            float dx = e.getX() - downX, dy = e.getY() - downY;
            if (Math.abs(dx) > Ui.dp(this, 90) && Math.abs(dx) > Math.abs(dy) * 2) {
                // swipe left->right goes to reminders from calendar; reverse returns
                if (dx > 0 && screen == 0) { showScreen(1); return true; }
                if (dx < 0 && screen == 1) { showScreen(0); return true; }
            }
        }
        return super.dispatchTouchEvent(e);
    }

    @Override public void onBackPressed() {
        if (screen != 0) showScreen(0);
        else super.onBackPressed();
    }

    private LinearLayout header(String title, String subtitle) {
        LinearLayout h = new LinearLayout(this);
        h.setOrientation(LinearLayout.VERTICAL);
        h.setBackgroundColor(Ui.EMERALD);
        h.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        h.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 14));
        LinearLayout row = Ui.row(this);
        if (screen != 0) {
            Button back = Ui.button(this, "➜ رجوع", Ui.EMERALD_DARK, Color.WHITE);
            back.setOnClickListener(v -> showScreen(0));
            row.addView(back);
            Space sp = new Space(this);
            row.addView(sp, new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        }
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.addView(Ui.text(this, title, 22, Color.WHITE, true));
        if (subtitle != null) titles.addView(Ui.text(this, subtitle, 13, 0xFFCFE8DD, false));
        row.addView(titles);
        h.addView(row);
        return h;
    }

    private ScrollView scrollWith(LinearLayout content) {
        ScrollView sv = new ScrollView(this);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sv.addView(content);
        return sv;
    }

    private void openEdit(long id, long presetMillis, boolean voice) {
        Intent i = new Intent(this, EditActivity.class);
        i.putExtra("id", id);
        i.putExtra("presetMillis", presetMillis);
        i.putExtra("voice", voice);
        startActivity(i);
    }

    // One aligned row cell: fixed height, equal width, uniform spacing, centred text.
    private LinearLayout.LayoutParams alignedParams(int topDp, int bottomDp) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1);
        lp.setMargins(Ui.dp(this, 3), Ui.dp(this, topDp), Ui.dp(this, 3), Ui.dp(this, bottomDp));
        return lp;
    }

    private void styleAligned(View v) {
        int h = Ui.dp(this, 52);
        v.setMinimumHeight(h);
        if (v instanceof TextView) {
            TextView t = (TextView) v;
            t.setGravity(Gravity.CENTER);
            t.setSingleLine(true);
            t.setMinHeight(h);
            t.setMinWidth(0);
            t.setMinimumWidth(0);
            t.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        }
    }

    // ---------- calendar screen ----------
    private View calendarScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LocalDate today = LocalDate.now();
        root.addView(header("مواعيدي", "اليوم: " + Store.fmtHijri(System.currentTimeMillis()) + " • " + Store.fmtGreg(System.currentTimeMillis())));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 90));

        // toggle hijri/greg
        LinearLayout toggleCard = Ui.card(this);
        LinearLayout toggleRow = Ui.row(this);
        Button bH = Ui.button(this, "هجري", hijriMode ? Ui.EMERALD : 0xFFEDF3F0, hijriMode ? Color.WHITE : Ui.TEXT);
        Button bG = Ui.button(this, "ميلادي", !hijriMode ? Ui.EMERALD : 0xFFEDF3F0, !hijriMode ? Color.WHITE : Ui.TEXT);
        bH.setOnClickListener(v -> { if (!hijriMode) { hijriMode = true; initViewDate(); showScreen(0); } });
        bG.setOnClickListener(v -> { if (hijriMode) { hijriMode = false; initViewDate(); showScreen(0); } });
        toggleRow.setGravity(Gravity.CENTER_VERTICAL);
        styleAligned(bH); styleAligned(bG);
        toggleRow.addView(bH, alignedParams(0, 0));
        toggleRow.addView(bG, alignedParams(0, 0));
        toggleCard.addView(toggleRow);
        body.addView(toggleCard);

        // quick jump
        LinearLayout jumpCard = Ui.card(this);
        jumpCard.addView(Ui.text(this, "انتقال سريع إلى تاريخ", 15, Ui.TEXT, true));
        LinearLayout jumpRow = Ui.row(this);
        jumpRow.setGravity(Gravity.CENTER_VERTICAL);
        EditText inDay = Ui.input(this, "اليوم", true);
        EditText inMonth = Ui.input(this, "الشهر", true);
        EditText inYear = Ui.input(this, "السنة", true);
        Button go = Ui.button(this, "اذهب", Ui.EMERALD, Color.WHITE);
        // One aligned row: identical height, equal widths, uniform spacing.
        int jumpHeight = Ui.dp(this, 52);
        for (EditText in : new EditText[]{inDay, inMonth, inYear}) {
            in.setSingleLine(true);
            in.setGravity(Gravity.CENTER);
            in.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
            in.setMinHeight(jumpHeight);
        }
        go.setGravity(Gravity.CENTER);
        go.setMinWidth(0);
        go.setMinimumWidth(0);
        go.setMinHeight(jumpHeight);
        go.setMinimumHeight(jumpHeight);
        go.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        for (View v : new View[]{inDay, inMonth, inYear, go}) {
            LinearLayout.LayoutParams jp = new LinearLayout.LayoutParams(0, jumpHeight, 1);
            jp.setMargins(Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 4));
            jumpRow.addView(v, jp);
        }
        jumpCard.addView(jumpRow);
        jumpCard.addView(Ui.text(this, hijriMode ? "أدخل التاريخ الهجري، وسيفتح نموذج موعد جديد في ذلك اليوم" : "أدخل التاريخ الميلادي، وسيفتح نموذج موعد جديد في ذلك اليوم", 12, Ui.MUTED, false));
        go.setOnClickListener(v -> {
            try {
                int d = Integer.parseInt(inDay.getText().toString().trim());
                int m = Integer.parseInt(inMonth.getText().toString().trim());
                int y = Integer.parseInt(inYear.getText().toString().trim());
                LocalDate date = hijriMode ? Store.fromHijri(y, m, d) : LocalDate.of(y, m, d);
                viewYear = y; viewMonth = m;
                long millis = date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
                openEdit(-1, millis, false);
            } catch (Exception e) {
                Toast.makeText(this, "تأكد من صحة التاريخ", Toast.LENGTH_SHORT).show();
            }
        });
        body.addView(jumpCard);

        // month header + grid
        LinearLayout calCard = Ui.card(this);
        LinearLayout monthRow = Ui.row(this);
        Button prev = Ui.button(this, "‹ السابق", 0xFFEDF3F0, Ui.TEXT);
        Button next = Ui.button(this, "التالي ›", 0xFFEDF3F0, Ui.TEXT);
        String monthName = hijriMode ? Store.HIJRI_MONTHS[viewMonth-1] : Store.GREG_MONTHS[viewMonth-1];
        TextView monthTitle = Ui.text(this, monthName + " " + viewYear + (hijriMode ? "هـ" : "م"), 18, Ui.TEXT, true);
        monthTitle.setGravity(Gravity.CENTER);
        prev.setOnClickListener(v -> { shiftMonth(-1); showScreen(0); });
        next.setOnClickListener(v -> { shiftMonth(1); showScreen(0); });
        monthRow.setGravity(Gravity.CENTER_VERTICAL);
        styleAligned(prev); styleAligned(monthTitle); styleAligned(next);
        monthRow.addView(prev, alignedParams(0, 0));
        LinearLayout.LayoutParams titleParams = alignedParams(0, 0);
        titleParams.weight = 1.6f; // wider centre so the month name never truncates
        monthRow.addView(monthTitle, titleParams);
        monthRow.addView(next, alignedParams(0, 0));
        calCard.addView(monthRow);

        // weekday header (Sunday first)
        LinearLayout wd = Ui.row(this);
        String[] shortDays = {"أحد","اثنين","ثلاثاء","أربعاء","خميس","جمعة","سبت"};
        for (String s : shortDays) {
            TextView t = Ui.text(this, s, 12, Ui.MUTED, true);
            t.setGravity(Gravity.CENTER);
            wd.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        }
        LinearLayout.LayoutParams wdp = new LinearLayout.LayoutParams(-1, -2);
        wdp.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        calCard.addView(wd, wdp);

        // compute first day (gregorian) and length
        LocalDate firstGreg;
        int daysInMonth;
        if (hijriMode) {
            firstGreg = Store.fromHijri(viewYear, viewMonth, 1);
            daysInMonth = HijrahDate.of(viewYear, viewMonth, 1).lengthOfMonth();
        } else {
            firstGreg = LocalDate.of(viewYear, viewMonth, 1);
            daysInMonth = firstGreg.lengthOfMonth();
        }
        LocalDate lastGreg = firstGreg.plusDays(daysInMonth - 1);
        long rangeFrom = firstGreg.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        long rangeTo = lastGreg.plusDays(1).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli() - 1;

        Map<Integer, List<Store.Reminder>> byDay = new HashMap<>();
        for (Store.Reminder r : Store.load(this)) {
            for (long occ : r.occurrencesBetween(rangeFrom, rangeTo)) {
                LocalDate od = Instant.ofEpochMilli(occ).atZone(ZoneId.systemDefault()).toLocalDate();
                int dayNum = (int) (od.toEpochDay() - firstGreg.toEpochDay()) + 1;
                byDay.computeIfAbsent(dayNum, k -> new ArrayList<>()).add(r);
            }
        }

        int startOffset = firstGreg.getDayOfWeek().getValue() % 7; // Sunday=0
        int cells = startOffset + daysInMonth;
        int rows = (cells + 6) / 7;
        for (int row = 0; row < rows; row++) {
            LinearLayout rowL = Ui.row(this);
            for (int col = 0; col < 7; col++) {
                int idx = row * 7 + col;
                int dayNum = idx - startOffset + 1;
                FrameLayout cell = new FrameLayout(this);
                LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, Ui.dp(this, 52), 1);
                cp.setMargins(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2));
                cell.setLayoutParams(cp);
                if (dayNum >= 1 && dayNum <= daysInMonth) {
                    LocalDate cellDate = firstGreg.plusDays(dayNum - 1);
                    boolean isToday = cellDate.equals(today);
                    List<Store.Reminder> dayReminders = byDay.getOrDefault(dayNum, Collections.emptyList());
                    int bg = Color.WHITE;
                    int fg = Ui.TEXT;
                    if (!dayReminders.isEmpty()) {
                        bg = dayReminders.get(0).color;
                        fg = Ui.textOn(bg);
                    }
                    if (isToday) cell.setBackground(Ui.roundedStroke(bg, Ui.EMERALD, 12, this));
                    else if (!dayReminders.isEmpty()) cell.setBackground(Ui.rounded(bg, 12, this));
                    else cell.setBackground(Ui.rounded(0xFFF7FAF8, 12, this));

                    LinearLayout inner = new LinearLayout(this);
                    inner.setOrientation(LinearLayout.VERTICAL);
                    inner.setGravity(Gravity.CENTER);
                    TextView num = Ui.text(this, String.valueOf(dayNum), 16, isToday && dayReminders.isEmpty() ? Ui.EMERALD : fg, true);
                    num.setGravity(Gravity.CENTER);
                    inner.addView(num);
                    if (dayReminders.size() > 1) {
                        LinearLayout dots = Ui.row(this);
                        dots.setGravity(Gravity.CENTER);
                        for (int i = 1; i < Math.min(dayReminders.size(), 4); i++) {
                            View dot = new View(this);
                            dot.setBackground(Ui.rounded(dayReminders.get(i).color, 4, this));
                            LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(Ui.dp(this, 7), Ui.dp(this, 7));
                            dp2.setMargins(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), 0);
                            dots.addView(dot, dp2);
                        }
                        inner.addView(dots);
                    }
                    if (isToday) {
                        TextView t = Ui.text(this, "اليوم", 10, dayReminders.isEmpty() ? Ui.EMERALD : fg, true);
                        t.setGravity(Gravity.CENTER);
                        inner.addView(t);
                    }
                    cell.addView(inner, new FrameLayout.LayoutParams(-1, -1));
                    final LocalDate cd = cellDate;
                    final List<Store.Reminder> dr = dayReminders;
                    cell.setOnClickListener(v -> dayDialog(cd, dr));
                }
                rowL.addView(cell);
            }
            calCard.addView(rowL);
        }
        body.addView(calCard);

        // next appointment
        List<Store.Reminder> upcoming = Store.sortedUpcoming(this);
        if (!upcoming.isEmpty()) {
            Store.Reminder r = upcoming.get(0);
            LinearLayout nextCard = Ui.card(this);
            nextCard.addView(Ui.text(this, "الموعد القادم", 13, Ui.MUTED, true));
            LinearLayout nr = Ui.row(this);
            View bar = new View(this);
            bar.setBackground(Ui.rounded(r.color, 4, this));
            nr.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 44)));
            LinearLayout texts = new LinearLayout(this);
            texts.setOrientation(LinearLayout.VERTICAL);
            texts.setPadding(Ui.dp(this, 10), 0, 0, 0);
            texts.addView(Ui.text(this, r.title, 17, Ui.TEXT, true));
            texts.addView(Ui.text(this, Store.countdownText(r.daysUntilNext()) + " • " + Store.fmtHijri(r.nextOccurrence()) + " • " + Store.fmtGreg(r.nextOccurrence()), 13, Ui.MUTED, false));
            nr.addView(texts);
            nextCard.addView(nr);
            nextCard.setOnClickListener(v -> openEdit(r.id, 0, false));
            body.addView(nextCard);
        }

        // converter + duration
        body.addView(converterCard());

        // add buttons
        LinearLayout addRow = Ui.row(this);
        addRow.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), 0);
        Button add = Ui.button(this, "＋ إضافة موعد", Ui.EMERALD, Color.WHITE);
        add.setOnClickListener(v -> openEdit(-1, 0, false));
        Button mic = Ui.button(this, "🎙 بالصوت", Ui.EMERALD_DARK, Color.WHITE);
        mic.setOnClickListener(v -> openEdit(-1, 0, true));
        addRow.setGravity(Gravity.CENTER_VERTICAL);
        styleAligned(add); styleAligned(mic);
        addRow.addView(add, alignedParams(0, 0));
        addRow.addView(mic, alignedParams(0, 0));
        body.addView(addRow);
        body.addView(centerHint("اسحب الشاشة من اليسار إلى اليمين لعرض قائمة المواعيد"));

        root.addView(scrollWith(body), new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    private TextView centerHint(String s) {
        TextView t = Ui.text(this, s, 12, Ui.MUTED, false);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 12), 0, 0);
        return t;
    }

    private void shiftMonth(int delta) {
        viewMonth += delta;
        if (viewMonth < 1) { viewMonth = 12; viewYear--; }
        if (viewMonth > 12) { viewMonth = 1; viewYear++; }
    }

    private void dayDialog(LocalDate date, List<Store.Reminder> reminders) {
        long millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        AlertDialog.Builder b = new AlertDialog.Builder(this);
        b.setTitle(Store.fmtHijri(millis) + "\n" + Store.fmtGreg(millis));
        if (reminders.isEmpty()) {
            b.setMessage("لا مواعيد في هذا اليوم");
        } else {
            String[] items = new String[reminders.size()];
            for (int i = 0; i < reminders.size(); i++) {
                Store.Reminder r = reminders.get(i);
                items[i] = r.title + " • " + Store.fmtTime(r.nextOccurrence() > 0 ? r.nextOccurrence() : r.epochMillis) + " • " + r.category;
            }
            b.setItems(items, (d, which) -> openEdit(reminders.get(which).id, 0, false));
        }
        b.setPositiveButton("＋ إضافة موعد في هذا اليوم", (d, w) ->
                openEdit(-1, date.atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), false));
        b.setNegativeButton("إغلاق", null);
        b.show();
    }

    private LinearLayout converterCard() {
        LinearLayout card = Ui.card(this);
        card.addView(Ui.text(this, "تحويل التاريخ وحساب المدة", 15, Ui.TEXT, true));
        // Converter fields: one aligned row, same treatment as quick jump.
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        EditText inD = Ui.input(this, "اليوم", true);
        EditText inM = Ui.input(this, "الشهر", true);
        EditText inY = Ui.input(this, "السنة", true);
        for (EditText in : new EditText[]{inD, inM, inY}) {
            styleAligned(in);
            row.addView(in, alignedParams(8, 4));
        }
        card.addView(row);
        TextView result = Ui.text(this, "", 14, Ui.EMERALD_DARK, true);
        result.setPadding(0, Ui.dp(this, 10), 0, 0);
        // Direction buttons: one aligned row, equal widths, uniform spacing.
        LinearLayout btnRow = Ui.row(this);
        btnRow.setGravity(Gravity.CENTER_VERTICAL);
        Button fromHijri = Ui.button(this, "من هجري", 0xFFEDF3F0, Ui.TEXT);
        Button fromGreg = Ui.button(this, "من ميلادي", 0xFFEDF3F0, Ui.TEXT);
        styleAligned(fromHijri); styleAligned(fromGreg);
        btnRow.addView(fromHijri, alignedParams(4, 0));
        btnRow.addView(fromGreg, alignedParams(4, 0));
        card.addView(btnRow);
        card.addView(result);

        View.OnClickListener conv = v -> {
            try {
                int d = Integer.parseInt(inD.getText().toString().trim());
                int m = Integer.parseInt(inM.getText().toString().trim());
                int y = Integer.parseInt(inY.getText().toString().trim());
                LocalDate date = v == fromHijri ? Store.fromHijri(y, m, d) : LocalDate.of(y, m, d);
                long millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
                long days = date.toEpochDay() - LocalDate.now().toEpochDay();
                String dur;
                if (days == 0) dur = "هذا اليوم هو اليوم";
                else if (days > 0) dur = Store.countdownText(days) + " على هذا اليوم (" + days + " يوماً)";
                else dur = "مرّ على هذا اليوم " + (-days) + " يوماً";
                result.setText("الهجري: " + Store.fmtHijri(millis) + "\nالميلادي: " + Store.fmtGreg(millis) + "\n" + dur);
            } catch (Exception e) {
                result.setText("تأكد من صحة التاريخ");
            }
        };
        fromHijri.setOnClickListener(conv);
        fromGreg.setOnClickListener(conv);
        return card;
    }

    // ---------- list screen ----------
    private View listScreen() {
        FrameLayout frame = new FrameLayout(this);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(header("المواعيد والتنبيهات", "اسحب عكسياً للعودة إلى التقويم"));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 110));

        LinearLayout chips = Ui.row(this);
        chips.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        for (String f : new String[]{"الكل", "القادمة", "المثبتة", "المنتهية"}) {
            Button chip = Ui.button(this, f, filter.equals(f) ? Ui.EMERALD : 0xFFEDF3F0,
                    filter.equals(f) ? Color.WHITE : Ui.TEXT);
            chip.setOnClickListener(v -> { filter = f; showScreen(1); });
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(0, -2, 1);
            cp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
            chips.addView(chip, cp);
        }
        body.addView(chips);

        List<Store.Reminder> all = Store.load(this);
        List<Store.Reminder> shown = new ArrayList<>();
        for (Store.Reminder r : all) {
            boolean ended = r.isEnded();
            if (filter.equals("القادمة") && ended) continue;
            if (filter.equals("المثبتة") && !r.pinned) continue;
            if (filter.equals("المنتهية") && !ended) continue;
            shown.add(r);
        }
        shown.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            long ao = a.nextOccurrence(), bo = b.nextOccurrence();
            if (ao < 0 && bo < 0) return Long.compare(b.epochMillis, a.epochMillis);
            if (ao < 0) return 1;
            if (bo < 0) return -1;
            return Long.compare(ao, bo);
        });

        if (shown.isEmpty()) {
            body.addView(centerHint("لا مواعيد هنا بعد\nاضغط زر الإضافة لإنشاء أول موعد"));
        }
        for (Store.Reminder r : shown) body.addView(reminderCard(r));

        root.addView(scrollWith(body), new LinearLayout.LayoutParams(-1, 0, 1));
        frame.addView(root);

        Button fab = Ui.button(this, "＋", Ui.EMERALD, Color.WHITE);
        fab.setTextSize(26);
        FrameLayout.LayoutParams fp = new FrameLayout.LayoutParams(Ui.dp(this, 64), Ui.dp(this, 64));
        fp.gravity = Gravity.BOTTOM | Gravity.START;
        fp.setMargins(Ui.dp(this, 20), 0, 0, Ui.dp(this, 24));
        fab.setLayoutParams(fp);
        fab.setElevation(Ui.dp(this, 6));
        fab.setOnClickListener(v -> openEdit(-1, 0, false));
        frame.addView(fab);

        Button mic = Ui.button(this, "🎙", Ui.EMERALD_DARK, Color.WHITE);
        mic.setTextSize(20);
        FrameLayout.LayoutParams mp = new FrameLayout.LayoutParams(Ui.dp(this, 56), Ui.dp(this, 56));
        mp.gravity = Gravity.BOTTOM | Gravity.START;
        mp.setMargins(Ui.dp(this, 96), 0, 0, Ui.dp(this, 28));
        mic.setLayoutParams(mp);
        mic.setElevation(Ui.dp(this, 6));
        mic.setOnClickListener(v -> openEdit(-1, 0, true));
        frame.addView(mic);
        return frame;
    }

    private LinearLayout reminderCard(Store.Reminder r) {
        LinearLayout card = Ui.card(this);
        if (r.pinned) card.setBackground(Ui.roundedStroke(Color.WHITE, r.color, 18, this));
        LinearLayout row = Ui.row(this);
        View bar = new View(this);
        bar.setBackground(Ui.rounded(r.color, 4, this));
        row.addView(bar, new LinearLayout.LayoutParams(Ui.dp(this, 6), Ui.dp(this, 58)));
        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        texts.setPadding(Ui.dp(this, 10), 0, 0, 0);
        texts.addView(Ui.text(this, (r.pinned ? "📌 " : "") + r.title, 17, Ui.TEXT, true));
        long occ = r.nextOccurrence();
        String sub = occ > 0
                ? Store.fmtHijri(occ) + " • " + Store.fmtGreg(occ) + " • " + Store.fmtTime(occ)
                : Store.fmtHijri(r.epochMillis) + " • " + Store.fmtGreg(r.epochMillis);
        texts.addView(Ui.text(this, sub, 13, Ui.MUTED, false));
        String meta = r.category;
        if (r.repeat == 1) meta += " • يتكرر شهرياً";
        if (r.repeat == 2) meta += " • يتكرر سنوياً";
        texts.addView(Ui.text(this, meta, 12, Ui.MUTED, false));
        row.addView(texts, new LinearLayout.LayoutParams(0, -2, 1));
        TextView cd = Ui.text(this, Store.countdownText(r.daysUntilNext()), 13,
                r.isEnded() ? Ui.MUTED : Ui.EMERALD_DARK, true);
        cd.setBackground(Ui.rounded(0xFFEDF3F0, 10, this));
        cd.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        cd.setGravity(Gravity.CENTER);
        row.addView(cd);
        card.addView(row);
        card.setOnClickListener(v -> openEdit(r.id, 0, false));
        card.setOnLongClickListener(v -> {
            new AlertDialog.Builder(this)
                    .setTitle(r.title)
                    .setItems(new String[]{"تعديل", r.pinned ? "إلغاء التثبيت" : "تثبيت في الأعلى", "حذف"}, (d, w) -> {
                        if (w == 0) openEdit(r.id, 0, false);
                        else if (w == 1) {
                            List<Store.Reminder> list = Store.load(this);
                            for (Store.Reminder x : list) if (x.id == r.id) x.pinned = !x.pinned;
                            Store.save(this, list);
                            showScreen(1);
                        } else {
                            new AlertDialog.Builder(this)
                                    .setMessage("حذف هذا الموعد نهائياً؟")
                                    .setPositiveButton("حذف", (d2, w2) -> {
                                        List<Store.Reminder> list = Store.load(this);
                                        list.removeIf(x -> x.id == r.id);
                                        Store.save(this, list);
                                        showScreen(1);
                                    })
                                    .setNegativeButton("إلغاء", null).show();
                        }
                    }).show();
            return true;
        });
        return card;
    }

    // ---------- settings screen ----------
    private View settingsScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.addView(header("الإعدادات", "النسخ الاحتياطي والأذونات"));

        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 60));

        LinearLayout backup = Ui.card(this);
        backup.addView(Ui.text(this, "النسخ الاحتياطي", 16, Ui.TEXT, true));
        backup.addView(Ui.text(this, "صدّر مواعيدك إلى ملف واحفظه، واستورده عند تغيير الجوال.", 13, Ui.MUTED, false));
        Button export = Ui.button(this, "تصدير المواعيد إلى ملف", Ui.EMERALD, Color.WHITE);
        export.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.setType("application/json");
            i.putExtra(Intent.EXTRA_TITLE, "mawaiidi-backup.json");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, REQ_EXPORT);
        });
        Button imp = Ui.button(this, "استيراد مواعيد من ملف", 0xFFEDF3F0, Ui.TEXT);
        imp.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("*/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            startActivityForResult(i, REQ_IMPORT);
        });
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 8));
        backup.addView(export, bp);
        backup.addView(imp, new LinearLayout.LayoutParams(-1, -2));
        body.addView(backup);

        LinearLayout perm = Ui.card(this);
        perm.addView(Ui.text(this, "أذونات التنبيه", 16, Ui.TEXT, true));
        boolean exact = Scheduler.canExact(this);
        perm.addView(Ui.text(this, "المنبهات الدقيقة: " + (exact ? "مفعّلة ✓" : "غير مفعّلة، قد يتأخر التنبيه"), 14, Ui.TEXT, false));
        if (!exact && Build.VERSION.SDK_INT >= 31) {
            Button b = Ui.button(this, "تفعيل المنبهات الدقيقة", Ui.EMERALD, Color.WHITE);
            b.setOnClickListener(v -> {
                try {
                    Intent i = new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(i);
                } catch (Exception e) { Toast.makeText(this, "افتح إعدادات التطبيق يدوياً", Toast.LENGTH_SHORT).show(); }
            });
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
            pp.setMargins(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            perm.addView(b, pp);
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        boolean dnd = nm != null && nm.isNotificationPolicyAccessGranted();
        perm.addView(Ui.text(this, "تجاوز «عدم الإزعاج»: " + (dnd ? "مفعّل ✓" : "غير مفعّل"), 14, Ui.TEXT, false));
        perm.addView(Ui.text(this, "لخيار «يرن حتى لو الجهاز صامت» مع وضع عدم الإزعاج، فعّل هذا الإذن مرة واحدة.", 12, Ui.MUTED, false));
        if (!dnd) {
            Button b = Ui.button(this, "تفعيل تجاوز عدم الإزعاج", 0xFFEDF3F0, Ui.TEXT);
            b.setOnClickListener(v -> {
                try { startActivity(new Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)); }
                catch (Exception e) { Toast.makeText(this, "افتح الإعدادات يدوياً", Toast.LENGTH_SHORT).show(); }
            });
            LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
            pp.setMargins(0, Ui.dp(this, 8), 0, 0);
            perm.addView(b, pp);
        }
        body.addView(perm);

        LinearLayout about = Ui.card(this);
        about.addView(Ui.text(this, "حول التطبيق", 16, Ui.TEXT, true));
        about.addView(Ui.text(this, "مواعيدي 1.0\nتذكير بالمواعيد البعيدة بالتقويمين الهجري والميلادي.\nبدون إعلانات ولا تتبع ولا حسابات، وبياناتك محلية على جهازك.", 13, Ui.MUTED, false));
        Button update = Ui.button(this, "التحقق من التحديثات", Ui.EMERALD, Color.WHITE);
        update.setOnClickListener(v -> {
            if (updater == null) updater = new Updater(this);
            updater.check();
        });
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, -2);
        up.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        about.addView(update, up);
        about.addView(Ui.text(this, "يفحص أحدث إصدار وينزّله داخل التطبيق ثم يفتح المثبّت.", 12, Ui.MUTED, false));
        Button contact = Ui.button(this, "تواصل معنا", Ui.EMERALD, Color.WHITE);
        contact.setOnClickListener(v -> startActivity(new Intent(this, ContactActivity.class)));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.setMargins(0, Ui.dp(this, 10), 0, Ui.dp(this, 4));
        about.addView(contact, cp);
        about.addView(Ui.text(this, "ملحوظة: لا تحتاج تسجيل الدخول في Google لإرسال رسالتك", 12, Ui.MUTED, false));
        Button github = Ui.button(this, "GitHub", 0xFFEDF3F0, Ui.TEXT);
        github.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse("https://github.com/BashaUp/mawaidi-reminders")));
            } catch (Exception e) { Toast.makeText(this, "تعذّر فتح الرابط", Toast.LENGTH_SHORT).show(); }
        });
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, -2);
        gp.setMargins(0, Ui.dp(this, 10), 0, 0);
        about.addView(github, gp);
        body.addView(about);

        root.addView(scrollWith(body), new LinearLayout.LayoutParams(-1, 0, 1));
        return root;
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (req == REQ_EXPORT) {
                OutputStream os = getContentResolver().openOutputStream(uri);
                os.write(Store.exportJson(this).getBytes(StandardCharsets.UTF_8));
                os.close();
                Toast.makeText(this, "تم تصدير النسخة الاحتياطية ✓", Toast.LENGTH_LONG).show();
            } else if (req == REQ_IMPORT) {
                InputStream is = getContentResolver().openInputStream(uri);
                String s = new String(Store.readAll(is), StandardCharsets.UTF_8);
                int n = Store.importJson(this, s);
                Toast.makeText(this, "تم استيراد " + n + " موعداً ✓", Toast.LENGTH_LONG).show();
                showScreen(1);
            }
        } catch (Exception e) {
            Toast.makeText(this, "تعذّرت العملية، تأكد من الملف", Toast.LENGTH_LONG).show();
        }
    }
}
