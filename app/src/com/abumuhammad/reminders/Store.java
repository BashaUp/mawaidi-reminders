package com.abumuhammad.reminders;

import android.content.Context;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.time.chrono.HijrahDate;
import java.util.*;

public class Store {
    public static class Reminder {
        public long id;
        public String title = "";
        public long epochMillis;          // base occurrence (date+time)
        public String category = "عام";
        public int color = 0xFF795548;
        public long leadMinutes = 1440;   // 0,60,1440,10080,43200
        public int repeat = 0;            // 0 none 1 monthly 2 yearly
        public boolean pinned, ongoing, bypassSilent;
        public String sound = "tone1";    // default|tone1|tone2|tone3|uri:...
        public String note = "";
        public long lastFiredTrigger = 0;

        public JSONObject toJson() throws Exception {
            JSONObject o = new JSONObject();
            o.put("id", id); o.put("title", title); o.put("epochMillis", epochMillis);
            o.put("category", category); o.put("color", color); o.put("leadMinutes", leadMinutes);
            o.put("repeat", repeat); o.put("pinned", pinned); o.put("ongoing", ongoing);
            o.put("bypassSilent", bypassSilent); o.put("sound", sound); o.put("note", note);
            o.put("lastFiredTrigger", lastFiredTrigger);
            return o;
        }
        public static Reminder fromJson(JSONObject o) {
            Reminder r = new Reminder();
            r.id = o.optLong("id", System.currentTimeMillis());
            r.title = o.optString("title", "");
            r.epochMillis = o.optLong("epochMillis", System.currentTimeMillis());
            r.category = o.optString("category", "عام");
            r.color = o.optInt("color", 0xFF795548);
            r.leadMinutes = o.optLong("leadMinutes", 1440);
            r.repeat = o.optInt("repeat", 0);
            r.pinned = o.optBoolean("pinned", false);
            r.ongoing = o.optBoolean("ongoing", false);
            r.bypassSilent = o.optBoolean("bypassSilent", false);
            r.sound = o.optString("sound", "tone1");
            r.note = o.optString("note", "");
            r.lastFiredTrigger = o.optLong("lastFiredTrigger", 0);
            return r;
        }
        /** occurrence millis at index k (0=base) */
        public long occurrenceAt(int k) {
            if (repeat == 0 || k == 0) return epochMillis;
            LocalDateTime dt = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), ZoneId.systemDefault());
            LocalDateTime n = (repeat == 1) ? dt.plusMonths(k) : dt.plusYears(k);
            return n.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli();
        }
        /** first occurrence whose date is today or later; -1 if ended */
        public long nextOccurrence() {
            long todayStart = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
            if (repeat == 0) return epochMillis >= todayStart ? epochMillis : -1;
            for (int k = 0; k < 600; k++) {
                long occ = occurrenceAt(k);
                if (occ >= todayStart) return occ;
            }
            return -1;
        }
        public boolean isEnded() { return nextOccurrence() < 0; }
        /** all occurrence millis within [from,to] */
        public List<Long> occurrencesBetween(long from, long to) {
            List<Long> out = new ArrayList<>();
            if (repeat == 0) {
                if (epochMillis >= from && epochMillis <= to) out.add(epochMillis);
                return out;
            }
            for (int k = 0; k < 600; k++) {
                long occ = occurrenceAt(k);
                if (occ > to) break;
                if (occ >= from) out.add(occ);
            }
            return out;
        }
        public long daysUntilNext() {
            long occ = nextOccurrence();
            if (occ < 0) return -1;
            LocalDate d = Instant.ofEpochMilli(occ).atZone(ZoneId.systemDefault()).toLocalDate();
            return ChronoUnitDays.between(LocalDate.now(), d);
        }
    }

    static class ChronoUnitDays {
        static long between(LocalDate a, LocalDate b) { return b.toEpochDay() - a.toEpochDay(); }
    }

    private static File file(Context c) { return new File(c.getFilesDir(), "reminders.json"); }

    public static synchronized List<Reminder> load(Context c) {
        List<Reminder> out = new ArrayList<>();
        try {
            File f = file(c);
            if (!f.exists()) return out;
            String s = new String(readAll(new FileInputStream(f)), StandardCharsets.UTF_8);
            JSONArray arr = new JSONArray(s);
            for (int i = 0; i < arr.length(); i++) out.add(Reminder.fromJson(arr.getJSONObject(i)));
        } catch (Exception ignored) {}
        return out;
    }

    public static synchronized void save(Context c, List<Reminder> list) {
        try {
            JSONArray arr = new JSONArray();
            for (Reminder r : list) arr.put(r.toJson());
            FileOutputStream fos = new FileOutputStream(file(c));
            fos.write(arr.toString().getBytes(StandardCharsets.UTF_8));
            fos.close();
        } catch (Exception ignored) {}
        Scheduler.rescheduleAll(c);
        Widgets.updateAll(c);
    }

    public static String exportJson(Context c) {
        try {
            JSONArray arr = new JSONArray();
            for (Reminder r : load(c)) arr.put(r.toJson());
            JSONObject root = new JSONObject();
            root.put("app", "mawaiidi"); root.put("version", 1); root.put("reminders", arr);
            return root.toString(2);
        } catch (Exception e) { return "{}"; }
    }

    public static int importJson(Context c, String s) throws Exception {
        JSONObject root = new JSONObject(s);
        JSONArray arr = root.has("reminders") ? root.getJSONArray("reminders") : new JSONArray(s);
        List<Reminder> list = load(c);
        int n = 0;
        for (int i = 0; i < arr.length(); i++) {
            Reminder r = Reminder.fromJson(arr.getJSONObject(i));
            r.id = System.currentTimeMillis() + i * 7 + n;
            r.lastFiredTrigger = 0;
            list.add(r); n++;
        }
        save(c, list);
        return n;
    }

    public static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[8192]; int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return bos.toByteArray();
    }

    // ---------- dates ----------
    public static final String[] HIJRI_MONTHS = {"محرم","صفر","ربيع الأول","ربيع الآخر","جمادى الأولى","جمادى الآخرة","رجب","شعبان","رمضان","شوال","ذو القعدة","ذو الحجة"};
    public static final String[] GREG_MONTHS = {"يناير","فبراير","مارس","أبريل","مايو","يونيو","يوليو","أغسطس","سبتمبر","أكتوبر","نوفمبر","ديسمبر"};
    public static final String[] WEEKDAYS = {"الأحد","الاثنين","الثلاثاء","الأربعاء","الخميس","الجمعة","السبت"};

    public static HijrahDate toHijri(LocalDate d) { return HijrahDate.from(d); }
    public static LocalDate fromHijri(int y, int m, int d) {
        HijrahDate h = HijrahDate.of(y, m, Math.min(d, HijrahDate.of(y, m, 1).lengthOfMonth()));
        return LocalDate.from(h);
    }
    public static String fmtGreg(long millis) {
        LocalDate d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
        return d.getDayOfMonth() + " " + GREG_MONTHS[d.getMonthValue()-1] + " " + d.getYear() + "م";
    }
    public static String fmtHijri(long millis) {
        LocalDate d = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
        HijrahDate h = toHijri(d);
        return h.get(java.time.temporal.ChronoField.DAY_OF_MONTH) + " " +
               HIJRI_MONTHS[h.get(java.time.temporal.ChronoField.MONTH_OF_YEAR)-1] + " " +
               h.get(java.time.temporal.ChronoField.YEAR) + "هـ";
    }
    public static String fmtTime(long millis) {
        LocalTime t = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalTime();
        int h = t.getHour(); String ap = h < 12 ? "ص" : "م";
        int h12 = h % 12; if (h12 == 0) h12 = 12;
        return h12 + ":" + String.format(Locale.US, "%02d", t.getMinute()) + " " + ap;
    }
    public static String countdownText(long days) {
        if (days < 0) return "منتهٍ";
        if (days == 0) return "اليوم";
        if (days == 1) return "غداً";
        if (days == 2) return "بعد يومين";
        if (days <= 10) return "باقي " + days + " أيام";
        if (days < 30) return "باقي " + days + " يوماً";
        long months = days / 30, rem = days % 30;
        String s = "باقي " + (months == 1 ? "شهر" : months == 2 ? "شهران" : months + " أشهر");
        if (rem > 0) s += " و" + rem + (rem == 1 ? " يوم" : rem == 2 ? " يومان" : rem <= 10 ? " أيام" : " يوماً");
        return s;
    }
    public static List<Reminder> sortedUpcoming(Context c) {
        List<Reminder> list = load(c);
        list.removeIf(Reminder::isEnded);
        list.sort((a, b) -> {
            if (a.pinned != b.pinned) return a.pinned ? -1 : 1;
            return Long.compare(a.nextOccurrence(), b.nextOccurrence());
        });
        return list;
    }
}
