// (2026-07-13) Scrollable Upcoming Tasks card widget with live sync. Prev: static bitmap
package com.faiora.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FaioraUpcomingWidgetProvider extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        FaioraBackgroundTaskSync.refreshWidgetCacheFromFirestore(context, false);
        for (int id : appWidgetIds) {
            updateOne(context, appWidgetManager, id, appWidgetManager.getAppWidgetOptions(id));
        }
        if (appWidgetIds != null && appWidgetIds.length > 0) {
            appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetIds, R.id.widget_list_view);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
        updateOne(context, appWidgetManager, appWidgetId, newOptions);
        appWidgetManager.notifyAppWidgetViewDataChanged(appWidgetId, R.id.widget_list_view);
    }

    public static void updateUpcomingWidgets(Context context) {
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;
        int[] ids = awm.getAppWidgetIds(new ComponentName(context, FaioraUpcomingWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            for (int id : ids) updateOne(context, awm, id, awm.getAppWidgetOptions(id));
            awm.notifyAppWidgetViewDataChanged(ids, R.id.widget_list_view);
        }
    }

    private static void updateOne(Context context, AppWidgetManager awm, int widgetId, Bundle options) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_upcoming);
        int minW = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280) : 280;
        int minH = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130) : 130;
        boolean isOneRow = minH < 92;

        int fgColor = WidgetPrefs.resolveForegroundColor(context);

        views.setImageViewBitmap(
            R.id.widget_upcoming_bg,
            WidgetPrefs.renderPillBackground(context, Math.max(minW, 130), Math.max(minH, 54), !isOneRow)
        );
        views.setImageViewBitmap(
            R.id.widget_upcoming_title,
            WidgetPrefs.renderMontserratText(context, minW < 185 ? "Upcoming" : "Upcoming Tasks", minW < 185 ? 11.5f : 12.5f, fgColor, true)
        );
        views.setInt(R.id.widget_upcoming_add, "setColorFilter", fgColor);

        Intent svcIntent = new Intent(context, FaioraWidgetListService.class);
        svcIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        svcIntent.putExtra(FaioraWidgetListService.EXTRA_MODE, FaioraWidgetListService.MODE_UPCOMING);
        svcIntent.setData(Uri.parse("faiora://widget/upcoming/" + widgetId));
        views.setRemoteAdapter(R.id.widget_list_view, svcIntent);
        views.setEmptyView(R.id.widget_list_view, R.id.widget_empty_view);

        PendingIntent addPi = FaioraQuickAddWidgetProvider.buildOverlayIntent(context, widgetId * 100 + 71, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_upcoming_add, addPi);

        Intent appIntent = new Intent(context, MainActivity.class);
        appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int immFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        int mutFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);
        PendingIntent appPi = PendingIntent.getActivity(context, widgetId * 100 + 72, appIntent, immFlags);
        PendingIntent templatePi = PendingIntent.getActivity(context, widgetId * 100 + 73, appIntent, mutFlags);
        views.setOnClickPendingIntent(R.id.widget_upcoming_root, appPi);
        views.setPendingIntentTemplate(R.id.widget_list_view, templatePi);

        awm.updateAppWidget(widgetId, views);
    }

    public static List<JSONObject> loadIncompleteTasks(Context ctx) {
        List<JSONObject> list = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(FaioraBackgroundTaskSync.getWidgetTasksCache(ctx));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                if (o.optBoolean("completed", false) || o.optInt("progress", 0) >= 100) continue;
                list.add(o);
            }
        } catch (Exception ignored) {}
        return list;
    }

    public static void sortByDateAndTime(List<JSONObject> list) {
        Collections.sort(list, (a, b) -> {
            String da = a.optString("dueDate", "");
            String db = b.optString("dueDate", "");
            if (!da.equals(db)) {
                if (da.isEmpty()) return 1;
                if (db.isEmpty()) return -1;
                return da.compareTo(db);
            }
            String ta = a.optString("dueTime", "23:59");
            String tb = b.optString("dueTime", "23:59");
            if (ta.isEmpty()) ta = "23:59";
            if (tb.isEmpty()) tb = "23:59";
            return ta.compareTo(tb);
        });
    }

    public static String getDateOffset(int deltaDays) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, deltaDays);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    public static String buildSectionHeaderLabel(String dateStr, String yestStr, String todayStr, String tmrwStr) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr);
            if (d == null) return dateStr.toUpperCase(Locale.US);
            String monDay = new SimpleDateFormat("MMM d", Locale.US).format(d).toUpperCase(Locale.US);
            String dow = new SimpleDateFormat("EEE", Locale.US).format(d).toUpperCase(Locale.US);
            if (todayStr.equals(dateStr)) return "TODAY (" + monDay + " - " + dow + ")";
            if (tmrwStr.equals(dateStr)) return "TOMORROW (" + monDay + " - " + dow + ")";
            if (yestStr.equals(dateStr)) return "YESTERDAY (" + monDay + " - " + dow + ")";
            return monDay + " (" + dow + ")";
        } catch (Exception e) {
            return dateStr.toUpperCase(Locale.US);
        }
    }

    public static String formatTime12Hour(String timeStr) {
        if (timeStr == null || timeStr.trim().isEmpty()) return "";
        try {
            Date parsed = new SimpleDateFormat("HH:mm", Locale.US).parse(timeStr.trim());
            if (parsed != null) {
                return new SimpleDateFormat("h:mm a", Locale.US).format(parsed).toUpperCase(Locale.US);
            }
        } catch (Exception ignored) {}
        return timeStr.trim();
    }

    public static String formatShortMonthDay(String dateStr) {
        if (dateStr == null || dateStr.isEmpty()) return "";
        try {
            Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr);
            if (parsed != null) return new SimpleDateFormat("MMM d", Locale.US).format(parsed).toUpperCase(Locale.US);
        } catch (Exception ignored) {}
        return dateStr;
    }

    public static String formatShortTimeOrDate(String dd, String dt, String todayStr, String tmrwStr) {
        String t12 = formatTime12Hour(dt);
        if (todayStr.equals(dd) || dd == null || dd.isEmpty()) {
            return t12.isEmpty() ? "TODAY" : t12;
        }
        if (tmrwStr.equals(dd)) {
            return t12.isEmpty() ? "TOMM" : ("TOMM · " + t12);
        }
        String md = formatShortMonthDay(dd);
        return t12.isEmpty() ? md : (md + " · " + t12);
    }
}
