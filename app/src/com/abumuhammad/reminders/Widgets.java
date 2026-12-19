package com.abumuhammad.reminders;

import android.app.PendingIntent;
import android.appwidget.*;
import android.content.*;
import android.view.View;
import android.widget.RemoteViews;
import java.util.List;

public class Widgets {
    public static void updateAll(Context c) {
        try {
            AppWidgetManager mgr = AppWidgetManager.getInstance(c);
            update(c, mgr, mgr.getAppWidgetIds(new ComponentName(c, WidgetSmall.class)), false);
            update(c, mgr, mgr.getAppWidgetIds(new ComponentName(c, WidgetLarge.class)), true);
        } catch (Exception ignored) {}
    }

    static void update(Context c, AppWidgetManager mgr, int[] ids, boolean large) {
        if (ids == null || ids.length == 0) return;
        List<Store.Reminder> list = Store.sortedUpcoming(c);
        for (int id : ids) {
            RemoteViews rv = new RemoteViews(c.getPackageName(),
                    large ? R.layout.widget_large : R.layout.widget_small);
            Intent open = new Intent(c, MainActivity.class);
            PendingIntent pi = PendingIntent.getActivity(c, id, open,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            rv.setOnClickPendingIntent(R.id.widget_root, pi);

            int rows = large ? 3 : 1;
            int[] titleIds = {R.id.w_title1, R.id.w_title2, R.id.w_title3};
            int[] subIds = {R.id.w_sub1, R.id.w_sub2, R.id.w_sub3};
            int[] barIds = {R.id.w_bar1, R.id.w_bar2, R.id.w_bar3};
            int[] rowIds = {R.id.w_row1, R.id.w_row2, R.id.w_row3};
            for (int i = 0; i < rows; i++) {
                if (i < list.size()) {
                    Store.Reminder r = list.get(i);
                    rv.setViewVisibility(rowIds[i], View.VISIBLE);
                    rv.setTextViewText(titleIds[i], (r.pinned ? "📌 " : "") + r.title);
                    rv.setTextViewText(subIds[i], Store.countdownText(r.daysUntilNext()) + " • " + Store.fmtHijri(r.nextOccurrence()));
                    rv.setInt(barIds[i], "setBackgroundColor", r.color);
                } else if (i == 0) {
                    rv.setViewVisibility(rowIds[i], View.VISIBLE);
                    rv.setTextViewText(titleIds[i], "لا مواعيد قادمة");
                    rv.setTextViewText(subIds[i], "اضغط للإضافة");
                    rv.setInt(barIds[i], "setBackgroundColor", 0xFF0E7A5F);
                } else {
                    rv.setViewVisibility(rowIds[i], View.GONE);
                }
            }
            mgr.updateAppWidget(id, rv);
        }
    }

    public static class WidgetSmall extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c, m, ids, false); }
    }
    public static class WidgetLarge extends AppWidgetProvider {
        @Override public void onUpdate(Context c, AppWidgetManager m, int[] ids) { update(c, m, ids, true); }
    }
}
