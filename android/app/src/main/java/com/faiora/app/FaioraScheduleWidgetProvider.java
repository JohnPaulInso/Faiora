// (2026-07-13) Scrollable Task Schedule card widget with live sync. Prev: static bitmap
package com.faiora.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.widget.RemoteViews;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class FaioraScheduleWidgetProvider extends AppWidgetProvider {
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

    public static void updateScheduleWidgets(Context context) {
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;
        int[] ids = awm.getAppWidgetIds(new ComponentName(context, FaioraScheduleWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            for (int id : ids) updateOne(context, awm, id, awm.getAppWidgetOptions(id));
            awm.notifyAppWidgetViewDataChanged(ids, R.id.widget_list_view);
        }
    }

    private static void updateOne(Context context, AppWidgetManager awm, int widgetId, Bundle options) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_schedule);
        int minW = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160) : 160;
        int minH = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140) : 140;
        boolean isOneRow = minH < 92;

        views.setImageViewBitmap(
            R.id.widget_schedule_bg,
            WidgetPrefs.renderPillBackground(context, Math.max(minW, 130), Math.max(minH, 54), !isOneRow)
        );

        String monDay = new SimpleDateFormat("MMM d", Locale.US).format(new Date()).toUpperCase(Locale.US);
        String dow = new SimpleDateFormat("EEE", Locale.US).format(new Date()).toUpperCase(Locale.US);
        String headerText = minW >= 210 ? ("TODAY (" + monDay + " - " + dow + ")") : ("TODAY (" + monDay + ")");
        views.setImageViewBitmap(
            R.id.widget_schedule_date,
            WidgetPrefs.renderMontserratText(context, headerText, minW >= 210 ? 11f : 10f, Color.parseColor("#F97316"), true)
        );
        views.setInt(R.id.widget_schedule_add, "setColorFilter", Color.parseColor("#FB923C"));

        Intent svcIntent = new Intent(context, FaioraWidgetListService.class);
        svcIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        svcIntent.putExtra(FaioraWidgetListService.EXTRA_MODE, FaioraWidgetListService.MODE_SCHEDULE);
        svcIntent.setData(Uri.parse("faiora://widget/schedule/" + widgetId));
        views.setRemoteAdapter(R.id.widget_list_view, svcIntent);
        views.setEmptyView(R.id.widget_list_view, R.id.widget_empty_view);

        PendingIntent addPi = FaioraQuickAddWidgetProvider.buildOverlayIntent(context, widgetId * 100 + 81, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_schedule_add, addPi);

        Intent appIntent = new Intent(context, MainActivity.class);
        appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int immFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        int mutFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);
        PendingIntent appPi = PendingIntent.getActivity(context, widgetId * 100 + 82, appIntent, immFlags);
        PendingIntent templatePi = PendingIntent.getActivity(context, widgetId * 100 + 83, appIntent, mutFlags);
        views.setOnClickPendingIntent(R.id.widget_schedule_root, appPi);
        views.setPendingIntentTemplate(R.id.widget_list_view, templatePi);

        awm.updateAppWidget(widgetId, views);
    }
}
