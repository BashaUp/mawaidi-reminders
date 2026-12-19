package com.abumuhammad.reminders;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.media.*;
import android.net.Uri;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.view.*;
import android.widget.*;
import java.time.*;
import java.time.chrono.HijrahDate;
import java.util.*;
import java.util.regex.*;

public class EditActivity extends Activity {
    private Store.Reminder r;
    private boolean isNew;
    private LocalDate date;
    private LocalTime time;
    private boolean hijriInput = true;
    private int chosenColor;
    private String chosenSound;
    private MediaPlayer previewPlayer;

    private EditText titleIn, noteIn, categoryIn;
    private TextView dateLabel, timeLabel, colorLabel, soundLabel;
    private Spinner leadSp, repeatSp, soundSp;
    private Switch bypassSw, pinSw, ongoingSw;
    private Button hijriBtn, gregBtn;

    private static final long[] LEADS = {43200, 10080, 1440, 60, 0};
    private static final String[] LEAD_NAMES = {"قبل شهر", "قبل أسبوع", "قبل يوم", "قبل ساعة", "عند الموعد"};
    private static final String[] REPEATS = {"بدون تكرار", "يتكرر شهرياً", "يتكرر سنوياً"};
    private static final String[] CATEGORIES = {"عام", "اشتراكات", "مواعيد طبية", "تجديدات رسمية", "مناسبات", "فواتير", "سفر", "عمل"};
    private static final int REQ_VOICE = 51, REQ_SOUND = 52;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        long id = getIntent().getLongExtra("id", -1);
        long preset = getIntent().getLongExtra("presetMillis", 0);
        isNew = id < 0;
        if (isNew) {
            r = new Store.Reminder();
            r.id = System.currentTimeMillis();
            long base = preset > 0 ? preset : LocalDate.now().plusDays(7).atTime(9, 0)
                    .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
            r.epochMillis = base;
        } else {
            for (Store.Reminder x : Store.load(this)) if (x.id == id) r = x;
            if (r == null) { finish(); return; }
        }
        LocalDateTime dt = LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(r.epochMillis), ZoneId.systemDefault());
        date = dt.toLocalDate();
        time = dt.toLocalTime();
        chosenColor = r.color;
        chosenSound = r.sound;

        buildUi();
        if (getIntent().getBooleanExtra("voice", false)) startVoice();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Ui.BG);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.VERTICAL);
        header.setBackgroundColor(Ui.EMERALD);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        header.setPadding(Ui.dp(this, 18), Ui.dp(this, 16), Ui.dp(this, 18), Ui.dp(this, 14));
        LinearLayout hrow = Ui.row(this);
        Button back = Ui.button(this, "➜ رجوع", Ui.EMERALD_DARK, Color.WHITE);
        back.setOnClickListener(v -> finish());
        hrow.addView(back);
        Space sp = new Space(this);
        hrow.addView(sp, new LinearLayout.LayoutParams(Ui.dp(this, 10), 1));
        hrow.addView(Ui.text(this, isNew ? "موعد جديد" : "تعديل الموعد", 21, Color.WHITE, true));
        header.addView(hrow);
        root.addView(header);

        ScrollView sv = new ScrollView(this);
        sv.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        body.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 40));

        // title + voice
        LinearLayout c1 = Ui.card(this);
        c1.addView(Ui.text(this, "اسم الموعد", 14, Ui.MUTED, true));
        LinearLayout titleRow = Ui.row(this);
        titleIn = Ui.input(this, "مثال: تجديد الاشتراك", false);
        titleIn.setText(r.title);
        titleRow.addView(titleIn, new LinearLayout.LayoutParams(0, -2, 1));
        Button mic = Ui.button(this, "🎙", Ui.EMERALD, Color.WHITE);
        mic.setTextSize(18);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(Ui.dp(this, 56), -2);
        mp.setMargins(Ui.dp(this, 8), 0, 0, 0);
        mic.setLayoutParams(mp);
        mic.setOnClickListener(v -> startVoice());
        titleRow.addView(mic);
        c1.addView(titleRow);
        c1.addView(Ui.text(this, "أو قل بالصوت مثل: «موعد أسنان بعد شهرين»", 12, Ui.MUTED, false));
        body.addView(c1);

        // date
        LinearLayout c2 = Ui.card(this);
        c2.addView(Ui.text(this, "التاريخ", 14, Ui.MUTED, true));
        LinearLayout modeRow = Ui.row(this);
        hijriBtn = Ui.button(this, "هجري", Ui.EMERALD, Color.WHITE);
        gregBtn = Ui.button(this, "ميلادي", 0xFFEDF3F0, Ui.TEXT);
        hijriBtn.setOnClickListener(v -> { hijriInput = true; refreshDateUi(); });
        gregBtn.setOnClickListener(v -> { hijriInput = false; refreshDateUi(); });
        modeRow.addView(hijriBtn, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(0, -2, 1);
        gp.setMargins(Ui.dp(this, 8), Ui.dp(this, 8), 0, Ui.dp(this, 8));
        modeRow.addView(gregBtn, gp);
        c2.addView(modeRow);
        dateLabel = Ui.text(this, "", 17, Ui.TEXT, true);
        dateLabel.setGravity(Gravity.CENTER);
        dateLabel.setBackground(Ui.roundedStroke(0xFFF9FBFA, Ui.LINE, 12, this));
        dateLabel.setPadding(Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14));
        dateLabel.setOnClickListener(v -> pickDate());
        c2.addView(dateLabel);
        c2.addView(Ui.text(this, "اضغط التاريخ لتغييره", 12, Ui.MUTED, false));

        LinearLayout timeRow = Ui.row(this);
        timeRow.setPadding(0, Ui.dp(this, 10), 0, 0);
        timeRow.addView(Ui.text(this, "الوقت: ", 15, Ui.TEXT, true));
        timeLabel = Ui.text(this, "", 16, Ui.EMERALD_DARK, true);
        timeLabel.setBackground(Ui.rounded(0xFFEDF3F0, 10, this));
        timeLabel.setPadding(Ui.dp(this, 14), Ui.dp(this, 8), Ui.dp(this, 14), Ui.dp(this, 8));
        timeLabel.setOnClickListener(v -> pickTime());
        timeRow.addView(timeLabel);
        c2.addView(timeRow);
        body.addView(c2);

        // category
        LinearLayout c3 = Ui.card(this);
        c3.addView(Ui.text(this, "التصنيف", 14, Ui.MUTED, true));
        Spinner catSp = Ui.spinner(this, CATEGORIES);
        int catIdx = Arrays.asList(CATEGORIES).indexOf(r.category);
        catSp.setSelection(Math.max(catIdx, 0));
        c3.addView(catSp);
        categoryIn = Ui.input(this, "أو اكتب تصنيفاً خاصاً (اختياري)", false);
        if (catIdx < 0) categoryIn.setText(r.category);
        LinearLayout.LayoutParams cip = new LinearLayout.LayoutParams(-1, -2);
        cip.setMargins(0, Ui.dp(this, 8), 0, 0);
        c3.addView(categoryIn, cip);
        c3.setTag(catSp);
        body.addView(c3);

        // color
        LinearLayout c4 = Ui.card(this);
        LinearLayout colorHead = Ui.row(this);
        colorHead.addView(Ui.text(this, "لون الموعد في التقويم", 14, Ui.MUTED, true), new LinearLayout.LayoutParams(0, -2, 1));
        colorLabel = Ui.text(this, "  ", 14, Color.WHITE, true);
        colorLabel.setPadding(Ui.dp(this, 18), Ui.dp(this, 8), Ui.dp(this, 18), Ui.dp(this, 8));
        colorHead.addView(colorLabel);
        c4.addView(colorHead);
        int[] palette = {
            0xFF795548, 0xFF8D6E63, 0xFFA1887F, 0xFF5D4037, 0xFF0E7A5F, 0xFF2E7D32, 0xFF43A047, 0xFF00897B,
            0xFF1565C0, 0xFF1E88E5, 0xFF039BE5, 0xFF00ACC1, 0xFF6A1B9A, 0xFF8E24AA, 0xFFAD1457, 0xFFD81B60,
            0xFFC62828, 0xFFE53935, 0xFFEF6C00, 0xFFFB8C00, 0xFFF9A825, 0xFFFDD835, 0xFF7CB342, 0xFF3949AB,
            0xFF5E35B1, 0xFF00838F, 0xFF00695C, 0xFF4E342E, 0xFF37474F, 0xFF546E7A, 0xFFAD8B00, 0xFF880E4F
        };
        for (int rowI = 0; rowI < 4; rowI++) {
            LinearLayout prow = Ui.row(this);
            prow.setPadding(0, Ui.dp(this, 6), 0, 0);
            for (int colI = 0; colI < 8; colI++) {
                final int col = palette[rowI * 8 + colI];
                View sw = new View(this);
                sw.setBackground(Ui.rounded(col, 10, this));
                LinearLayout.LayoutParams swp = new LinearLayout.LayoutParams(0, Ui.dp(this, 40), 1);
                swp.setMargins(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
                sw.setLayoutParams(swp);
                sw.setOnClickListener(v -> { chosenColor = col; refreshColorUi(); });
                prow.addView(sw);
            }
            c4.addView(prow);
        }
        Button customColor = Ui.button(this, "🎨 لون مخصص من منتقي الألوان الكامل", 0xFFEDF3F0, Ui.TEXT);
        customColor.setOnClickListener(v -> customColorDialog());
        LinearLayout.LayoutParams ccp = new LinearLayout.LayoutParams(-1, -2);
        ccp.setMargins(0, Ui.dp(this, 12), 0, 0);
        c4.addView(customColor, ccp);
        c4.addView(Ui.text(this, "ألوان كثيرة بلا حد، اختر أي لون يعجبك", 12, Ui.MUTED, false));
        body.addView(c4);

        // alert options
        LinearLayout c5 = Ui.card(this);
        c5.addView(Ui.text(this, "التنبيه قبل الموعد", 14, Ui.MUTED, true));
        leadSp = Ui.spinner(this, LEAD_NAMES);
        int leadIdx = 2;
        for (int i = 0; i < LEADS.length; i++) if (LEADS[i] == r.leadMinutes) leadIdx = i;
        leadSp.setSelection(leadIdx);
        c5.addView(leadSp);
        c5.addView(Ui.text(this, "التكرار", 14, Ui.MUTED, true));
        repeatSp = Ui.spinner(this, REPEATS);
        repeatSp.setSelection(r.repeat);
        c5.addView(repeatSp);

        c5.addView(Ui.text(this, "صوت التنبيه", 14, Ui.MUTED, true));
        soundSp = Ui.spinner(this, Sounds.NAMES);
        int sIdx = Arrays.asList(Sounds.KEYS).indexOf(chosenSound);
        soundSp.setSelection(Math.max(sIdx, 0));
        soundSp.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            public void onItemSelected(AdapterView<?> p, View v, int pos, long id) {
                if (!(chosenSound != null && chosenSound.startsWith("uri:") && pos == 0 && sIdx < 0))
                    chosenSound = Sounds.KEYS[pos];
                refreshSoundUi();
            }
            public void onNothingSelected(AdapterView<?> p) {}
        });
        c5.addView(soundSp);
        soundLabel = Ui.text(this, "", 13, Ui.EMERALD_DARK, true);
        c5.addView(soundLabel);
        LinearLayout soundRow = Ui.row(this);
        Button preview = Ui.button(this, "▶ تجربة الصوت", 0xFFEDF3F0, Ui.TEXT);
        preview.setOnClickListener(v -> previewSound());
        Button addSound = Ui.button(this, "＋ إضافة صوت من الجهاز", 0xFFEDF3F0, Ui.TEXT);
        addSound.setOnClickListener(v -> {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.setType("audio/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
            startActivityForResult(i, REQ_SOUND);
        });
        soundRow.addView(preview, new LinearLayout.LayoutParams(0, -2, 1));
        LinearLayout.LayoutParams asp = new LinearLayout.LayoutParams(0, -2, 1);
        asp.setMargins(Ui.dp(this, 8), Ui.dp(this, 8), 0, 0);
        soundRow.addView(addSound, asp);
        c5.addView(soundRow);

        bypassSw = Ui.switchRow(this, "يرن حتى لو الجهاز صامت", r.bypassSilent);
        pinSw = Ui.switchRow(this, "تثبيت في أعلى القائمة", r.pinned);
        ongoingSw = Ui.switchRow(this, "إشعار ثابت ما يروح", r.ongoing);
        c5.addView(bypassSw);
        c5.addView(pinSw);
        c5.addView(ongoingSw);
        body.addView(c5);

        // note
        LinearLayout c6 = Ui.card(this);
        c6.addView(Ui.text(this, "ملحوظة (اختياري)", 14, Ui.MUTED, true));
        noteIn = Ui.input(this, "اكتب أي تفاصيل إضافية", false);
        noteIn.setText(r.note);
        noteIn.setMinLines(2);
        c6.addView(noteIn);
        body.addView(c6);

        Button save = Ui.button(this, isNew ? "حفظ الموعد" : "حفظ التعديلات", Ui.EMERALD, Color.WHITE);
        save.setTextSize(17);
        LinearLayout.LayoutParams svp = new LinearLayout.LayoutParams(-1, -2);
        svp.setMargins(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 8));
        save.setLayoutParams(svp);
        save.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        save.setOnClickListener(v -> saveReminder(catSp));
        body.addView(save);

        if (!isNew) {
            Button del = Ui.button(this, "حذف الموعد", 0xFFFDECEA, 0xFFC62828);
            LinearLayout.LayoutParams dp2 = new LinearLayout.LayoutParams(-1, -2);
            dp2.setMargins(Ui.dp(this, 14), 0, Ui.dp(this, 14), 0);
            del.setLayoutParams(dp2);
            del.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setMessage("حذف هذا الموعد نهائياً؟")
                    .setPositiveButton("حذف", (d, w) -> {
                        List<Store.Reminder> list = Store.load(this);
                        list.removeIf(x -> x.id == r.id);
                        Store.save(this, list);
                        Toast.makeText(this, "تم الحذف", Toast.LENGTH_SHORT).show();
                        finish();
                    })
                    .setNegativeButton("إلغاء", null).show());
            body.addView(del);
        }

        sv.addView(body);
        root.addView(sv, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);
        refreshDateUi();
        refreshColorUi();
        refreshSoundUi();
    }

    private void refreshDateUi() {
        hijriBtn.setBackground(Ui.rounded(hijriInput ? Ui.EMERALD : 0xFFEDF3F0, 14, this));
        hijriBtn.setTextColor(hijriInput ? Color.WHITE : Ui.TEXT);
        gregBtn.setBackground(Ui.rounded(!hijriInput ? Ui.EMERALD : 0xFFEDF3F0, 14, this));
        gregBtn.setTextColor(!hijriInput ? Color.WHITE : Ui.TEXT);
        long millis = date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        dateLabel.setText(Store.fmtHijri(millis) + "  •  " + Store.fmtGreg(millis));
        timeLabel.setText(Store.fmtTime(date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()));
    }

    private void refreshColorUi() {
        colorLabel.setBackground(Ui.rounded(chosenColor, 10, this));
        colorLabel.setText("اللون المختار");
        colorLabel.setTextColor(Ui.textOn(chosenColor));
    }

    private void refreshSoundUi() {
        soundLabel.setText("الصوت الحالي: " + Sounds.displayName(chosenSound));
    }

    private void pickDate() {
        if (!hijriInput) {
            DatePickerDialog dlg = new DatePickerDialog(this, (v, y, m, d) -> {
                date = LocalDate.of(y, m + 1, d);
                refreshDateUi();
            }, date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
            dlg.show();
        } else {
            HijrahDate h = HijrahDate.from(date);
            int hy = h.get(java.time.temporal.ChronoField.YEAR);
            int hm = h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR);
            int hd = h.get(java.time.temporal.ChronoField.DAY_OF_MONTH);
            LinearLayout wrap = new LinearLayout(this);
            wrap.setOrientation(LinearLayout.HORIZONTAL);
            wrap.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            wrap.setPadding(Ui.dp(this, 16), Ui.dp(this, 10), Ui.dp(this, 16), 0);
            NumberPicker dayP = new NumberPicker(this);
            dayP.setMinValue(1); dayP.setMaxValue(30); dayP.setValue(hd);
            NumberPicker monthP = new NumberPicker(this);
            monthP.setMinValue(1); monthP.setMaxValue(12); monthP.setValue(hm);
            monthP.setDisplayedValues(Store.HIJRI_MONTHS);
            NumberPicker yearP = new NumberPicker(this);
            yearP.setMinValue(hy - 5); yearP.setMaxValue(hy + 30); yearP.setValue(hy);
            wrap.addView(dayP, new LinearLayout.LayoutParams(0, -2, 1));
            wrap.addView(monthP, new LinearLayout.LayoutParams(0, -2, 1.6f));
            wrap.addView(yearP, new LinearLayout.LayoutParams(0, -2, 1));
            new AlertDialog.Builder(this)
                    .setTitle("اختر التاريخ الهجري (يوم / شهر / سنة)")
                    .setView(wrap)
                    .setPositiveButton("تم", (d, w) -> {
                        date = Store.fromHijri(yearP.getValue(), monthP.getValue(), dayP.getValue());
                        refreshDateUi();
                    })
                    .setNegativeButton("إلغاء", null)
                    .show();
        }
    }

    private void pickTime() {
        new TimePickerDialog(this, (v, h, m) -> {
            time = LocalTime.of(h, m);
            refreshDateUi();
        }, time.getHour(), time.getMinute(), false).show();
    }

    private void customColorDialog() {
        float[] hsv = new float[3];
        Color.colorToHSV(chosenColor, hsv);
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        wrap.setPadding(Ui.dp(this, 20), Ui.dp(this, 12), Ui.dp(this, 20), 0);
        View preview = new View(this);
        preview.setLayoutParams(new LinearLayout.LayoutParams(-1, Ui.dp(this, 56)));
        wrap.addView(preview);
        String[] names = {"درجة اللون", "التشبع", "السطوع"};
        SeekBar[] bars = new SeekBar[3];
        int[] maxes = {360, 100, 100};
        for (int i = 0; i < 3; i++) {
            wrap.addView(Ui.text(this, names[i], 13, Ui.MUTED, true));
            SeekBar sb = new SeekBar(this);
            sb.setMax(maxes[i]);
            sb.setProgress(i == 0 ? (int) hsv[0] : (int) (hsv[i] * 100));
            bars[i] = sb;
            wrap.addView(sb);
        }
        Runnable update = () -> {
            float[] h2 = {bars[0].getProgress(), bars[1].getProgress() / 100f, bars[2].getProgress() / 100f};
            preview.setBackground(Ui.rounded(Color.HSVToColor(h2), 12, this));
        };
        for (SeekBar sb : bars) sb.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            public void onProgressChanged(SeekBar s, int p, boolean u) { update.run(); }
            public void onStartTrackingTouch(SeekBar s) {}
            public void onStopTrackingTouch(SeekBar s) {}
        });
        update.run();
        new AlertDialog.Builder(this)
                .setTitle("منتقي الألوان الكامل")
                .setView(wrap)
                .setPositiveButton("اختيار هذا اللون", (d, w) -> {
                    float[] h2 = {bars[0].getProgress(), bars[1].getProgress() / 100f, bars[2].getProgress() / 100f};
                    chosenColor = Color.HSVToColor(h2);
                    refreshColorUi();
                })
                .setNegativeButton("إلغاء", null)
                .show();
    }

    private void previewSound() {
        try {
            if (previewPlayer != null) { previewPlayer.release(); previewPlayer = null; }
            previewPlayer = new MediaPlayer();
            previewPlayer.setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(bypassSw.isChecked() ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build());
            previewPlayer.setDataSource(this, Sounds.uriFor(this, chosenSound));
            previewPlayer.setOnCompletionListener(mp -> { mp.release(); previewPlayer = null; });
            previewPlayer.prepare();
            previewPlayer.start();
            Toast.makeText(this, "تشغيل تجريبي: " + Sounds.displayName(chosenSound), Toast.LENGTH_SHORT).show();
        } catch (Exception e) {
            Toast.makeText(this, "تعذّر تشغيل الصوت", Toast.LENGTH_SHORT).show();
        }
    }

    private void saveReminder(Spinner catSp) {
        String title = titleIn.getText().toString().trim();
        if (title.isEmpty()) {
            Toast.makeText(this, "اكتب اسم الموعد أولاً", Toast.LENGTH_SHORT).show();
            titleIn.requestFocus();
            return;
        }
        r.title = title;
        r.epochMillis = date.atTime(time).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        String customCat = categoryIn.getText().toString().trim();
        r.category = customCat.isEmpty() ? CATEGORIES[catSp.getSelectedItemPosition()] : customCat;
        r.color = chosenColor;
        r.leadMinutes = LEADS[leadSp.getSelectedItemPosition()];
        r.repeat = repeatSp.getSelectedItemPosition();
        r.sound = chosenSound;
        r.bypassSilent = bypassSw.isChecked();
        r.pinned = pinSw.isChecked();
        r.ongoing = ongoingSw.isChecked();
        r.note = noteIn.getText().toString().trim();
        // if edited into the future, allow firing again
        if (r.epochMillis - r.leadMinutes * 60000L > System.currentTimeMillis())
            r.lastFiredTrigger = Math.min(r.lastFiredTrigger, r.epochMillis - r.leadMinutes * 60000L - 1);

        List<Store.Reminder> list = Store.load(this);
        boolean replaced = false;
        for (int i = 0; i < list.size(); i++)
            if (list.get(i).id == r.id) { list.set(i, r); replaced = true; }
        if (!replaced) list.add(r);
        Store.save(this, list);
        Toast.makeText(this, "تم حفظ الموعد ✓ " + Store.countdownText(r.daysUntilNext()), Toast.LENGTH_LONG).show();
        finish();
    }

    // ---------- voice ----------
    private void startVoice() {
        try {
            Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-SA");
            i.putExtra(RecognizerIntent.EXTRA_PROMPT, "قل الموعد مثل: موعد أسنان بعد شهرين");
            startActivityForResult(i, REQ_VOICE);
        } catch (Exception e) {
            Toast.makeText(this, "التعرف الصوتي غير متاح على هذا الجهاز", Toast.LENGTH_LONG).show();
        }
    }

    static String normalizeArabic(String s) {
        return s.replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا')
                .replace('ة', 'ه').replace('ى', 'ي')
                .replaceAll("[ً-ٰٟ]", "")
                .replace('٠','0').replace('١','1').replace('٢','2').replace('٣','3').replace('٤','4')
                .replace('٥','5').replace('٦','6').replace('٧','7').replace('٨','8').replace('٩','9')
                .trim();
    }

    private void parseVoice(String raw) {
        String s = normalizeArabic(raw);
        LocalDate target = null;
        String rest = s;

        Map<String, Integer> numWords = new HashMap<>();
        numWords.put("واحد", 1); numWords.put("اثنين", 2); numWords.put("ثلاثه", 3); numWords.put("ثلاث", 3);
        numWords.put("اربعه", 4); numWords.put("اربع", 4); numWords.put("خمسه", 5); numWords.put("خمس", 5);
        numWords.put("سته", 6); numWords.put("ست", 6); numWords.put("سبعه", 7); numWords.put("سبع", 7);
        numWords.put("ثمانيه", 8); numWords.put("ثمان", 8); numWords.put("تسعه", 9); numWords.put("تسع", 9);
        numWords.put("عشره", 10); numWords.put("عشر", 10);

        // explicit date d/m/y or d-m-y
        Matcher dm = Pattern.compile("(\\d{1,2})[/\\-](\\d{1,2})[/\\-](\\d{2,4})").matcher(s);
        if (dm.find()) {
            try {
                int d = Integer.parseInt(dm.group(1)), m = Integer.parseInt(dm.group(2)), y = Integer.parseInt(dm.group(3));
                target = y < 1700 ? Store.fromHijri(y, m, d) : LocalDate.of(y, m, d);
                rest = s.replace(dm.group(0), " ");
            } catch (Exception ignored) {}
        }
        if (target == null) {
            // بعد N وحدة / بعد وحدة
            Matcher m = Pattern.compile("بعد\\s+(\\d+|\\S+)?\\s*(يومين|يوم|ايام|اسبوعين|اسبوع|اسابيع|شهرين|شهر|شهور|اشهر|سنتين|سنه|سنوات|عامين|عام)?").matcher(s);
            if (s.contains("بعد") && m.find()) {
                String numPart = m.group(1), unit = m.group(2);
                if (unit == null && numPart != null) { unit = numPart; numPart = null; }
                int n = 1;
                if (numPart != null) {
                    if (numPart.matches("\\d+")) n = Integer.parseInt(numPart);
                    else if (numWords.containsKey(numPart)) n = numWords.get(numPart);
                    else if (unit == null) { /* بعد + unknown */ }
                }
                if (unit != null) {
                    switch (unit) {
                        case "يومين": target = LocalDate.now().plusDays(2); break;
                        case "يوم": case "ايام": target = LocalDate.now().plusDays(n); break;
                        case "اسبوعين": target = LocalDate.now().plusWeeks(2); break;
                        case "اسبوع": case "اسابيع": target = LocalDate.now().plusWeeks(n); break;
                        case "شهرين": target = LocalDate.now().plusMonths(2); break;
                        case "شهر": case "شهور": case "اشهر": target = LocalDate.now().plusMonths(n); break;
                        case "سنتين": case "عامين": target = LocalDate.now().plusYears(2); break;
                        case "سنه": case "سنوات": case "عام": target = LocalDate.now().plusYears(n); break;
                    }
                    rest = s.substring(0, m.start()) + " " + s.substring(m.end());
                }
            }
        }
        if (target == null && (s.contains("غدا") || s.contains("بكره") || s.contains("بكرا"))) {
            target = LocalDate.now().plusDays(1);
            rest = s.replace("غدا", " ").replace("بكره", " ").replace("بكرا", " ");
        }
        if (target == null && s.contains("اليوم")) {
            target = LocalDate.now();
            rest = s.replace("اليوم", " ");
        }

        String title = rest.replaceAll("\\s+", " ").trim();
        title = title.replaceFirst("^(موعد|تذكير|ذكرني ب|ذكرني)\\s*", "").trim();
        if (!title.isEmpty()) titleIn.setText(title);
        if (target != null) {
            date = target;
            refreshDateUi();
            Toast.makeText(this, "فهمت الموعد بتاريخ " + Store.fmtHijri(
                    date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()) + "، راجع واحفظ", Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, "كتبت الاسم، اختر التاريخ يدوياً", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null) return;
        if (req == REQ_VOICE) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) parseVoice(results.get(0));
        } else if (req == REQ_SOUND && data.getData() != null) {
            Uri uri = data.getData();
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
            } catch (Exception ignored) {}
            chosenSound = "uri:" + uri.toString();
            refreshSoundUi();
            Toast.makeText(this, "تم اختيار صوت من الجهاز ✓ اضغط تجربة لسماعه", Toast.LENGTH_LONG).show();
        }
    }

    @Override protected void onDestroy() {
        if (previewPlayer != null) { previewPlayer.release(); previewPlayer = null; }
        super.onDestroy();
    }
}
