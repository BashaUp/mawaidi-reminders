package com.abumuhammad.reminders;

import android.content.*;
import android.os.Build;
import java.util.List;

public class AlarmReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        long id = intent.getLongExtra("id", -1);
        long trigger = intent.getLongExtra("trigger", System.currentTimeMillis());
        List<Store.Reminder> list = Store.load(c);
        Store.Reminder found = null;
        for (Store.Reminder r : list) if (r.id == id) { found = r; break; }
        if (found == null) return;
        found.lastFiredTrigger = Math.max(found.lastFiredTrigger, trigger);
        // persist without triggering full reschedule loop first
        Store.save(c, list);

        Intent svc = new Intent(c, AlarmService.class);
        svc.putExtra("id", found.id);
        svc.putExtra("title", found.title);
        svc.putExtra("sound", found.sound);
        svc.putExtra("bypass", found.bypassSilent);
        long occ = found.nextOccurrence();
        svc.putExtra("body", (occ > 0 ? Store.countdownText(found.daysUntilNext()) + " • " + Store.fmtHijri(occ) + " • " + Store.fmtGreg(occ) + " • " + Store.fmtTime(occ) : ""));
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(svc);
        else c.startService(svc);
    }
}
