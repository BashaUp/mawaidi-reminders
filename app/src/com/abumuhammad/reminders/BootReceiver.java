package com.abumuhammad.reminders;

import android.content.*;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context c, Intent intent) {
        Scheduler.rescheduleAll(c);
        Widgets.updateAll(c);
    }
}
