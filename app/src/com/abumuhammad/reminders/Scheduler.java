package com.abumuhammad.reminders;

import android.app.*;
import android.content.*;
import android.os.Build;
import java.util.List;

public class Scheduler {
    public static final String CH_NORMAL = "reminders_normal";
    public static final String CH_ALARM = "reminders_alarm";
    public static final String CH_ONGOING = "reminders_ongoing";

    public static void ensureChannels(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        NotificationChannel normal = new NotificationChannel(CH_NORMAL, "تنبيهات المواعيد", NotificationManager.IMPORTANCE_HIGH);
        normal.setDescription("تنبيهات المواعيد العادية");
        normal.enableVibration(true);
        nm.createNotificationChannel(normal);

        NotificationChannel alarm = new NotificationChannel(CH_ALARM, "تنبيهات ترن حتى لو الجهاز صامت", NotificationManager.IMPORTANCE_HIGH);
        alarm.setDescription("تنبيهات تتخطى وضع الصامت");
        alarm.enableVibration(true);
        try { alarm.setBypassDnd(true); } catch (Exception ignored) {}
        nm.createNotificationChannel(alarm);

        NotificationChannel ongoing = new NotificationChannel(CH_ONGOING, "مواعيد مثبتة", NotificationManager.IMPORTANCE_LOW);
        ongoing.setDescription("إشعارات ثابتة للمواعيد المثبتة");
        nm.createNotificationChannel(ongoing);
    }

    public static boolean canExact(Context c) {
        if (Build.VERSION.SDK_INT < 31) return true;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        return am != null && am.canScheduleExactAlarms();
    }

    private static PendingIntent pending(Context c, Store.Reminder r, long trigger) {
        Intent i = new Intent(c, AlarmReceiver.class);
        i.setAction("com.abumuhammad.reminders.FIRE");
        i.putExtra("id", r.id);
        i.putExtra("trigger", trigger);
        return PendingIntent.getBroadcast(c, (int) (r.id & 0x3fffffff), i,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    public static void rescheduleAll(Context c) {
        ensureChannels(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        long now = System.currentTimeMillis();
        for (Store.Reminder r : Store.load(c)) {
            // cancel existing first
            try { am.cancel(pending(c, r, 0)); } catch (Exception ignored) {}
            long occ = r.nextOccurrence();
            if (occ < 0) continue;
            long trigger = occ - r.leadMinutes * 60000L;
            if (trigger <= r.lastFiredTrigger) {
                // already fired for this occurrence; schedule next cycle if repeating
                if (r.repeat == 0) continue;
                // find following occurrence
                long occ2 = -1;
                for (int k = 0; k < 600; k++) {
                    long o = r.occurrenceAt(k);
                    if (o - r.leadMinutes * 60000L > r.lastFiredTrigger && o - r.leadMinutes * 60000L > now) { occ2 = o; break; }
                }
                if (occ2 < 0) continue;
                trigger = occ2 - r.leadMinutes * 60000L;
            }
            if (trigger <= now) {
                // lead time already passed but appointment still ahead: fire shortly once
                if (occ > now && trigger > r.lastFiredTrigger) trigger = now + 5000;
                else continue;
            }
            PendingIntent pi = pending(c, r, trigger);
            try {
                if (canExact(c)) {
                    if (Build.VERSION.SDK_INT >= 23)
                        am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi);
                    else
                        am.setExact(AlarmManager.RTC_WAKEUP, trigger, pi);
                } else {
                    am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi);
                }
            } catch (Exception e) {
                try { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi); } catch (Exception ignored) {}
            }
        }
        updateOngoing(c);
    }

    public static void updateOngoing(Context c) {
        ensureChannels(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        for (Store.Reminder r : Store.load(c)) {
            int nid = 900000 + (int) (r.id & 0xffff);
            if (r.ongoing && !r.isEnded()) {
                Intent open = new Intent(c, MainActivity.class);
                PendingIntent pi = PendingIntent.getActivity(c, nid, open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                Notification n = new Notification.Builder(c, CH_ONGOING)
                        .setSmallIcon(android.R.drawable.ic_dialog_info)
                        .setContentTitle("📌 " + r.title)
                        .setContentText(Store.countdownText(r.daysUntilNext()) + " • " + Store.fmtHijri(r.nextOccurrence()) + " • " + Store.fmtGreg(r.nextOccurrence()))
                        .setOngoing(true)
                        .setContentIntent(pi)
                        .build();
                try { nm.notify(nid, n); } catch (Exception ignored) {}
            } else {
                nm.cancel(nid);
            }
        }
    }
}
