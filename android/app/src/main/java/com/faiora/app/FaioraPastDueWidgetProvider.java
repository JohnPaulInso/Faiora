// (2026-07-13) Scrollable Past Due Tasks card widget with live sync. Prev: static bitmap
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

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FaioraPastDueWidgetProvider extends AppWidgetProvider {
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

    public static void updatePastDueWidgets(Context context) {
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;
        int[] ids = awm.getAppWidgetIds(new ComponentName(context, FaioraPastDueWidgetProvider.class));
        if (ids != null && ids.length > 0) {
            for (int id : ids) updateOne(context, awm, id, awm.getAppWidgetOptions(id));
            awm.notifyAppWidgetViewDataChanged(ids, R.id.widget_list_view);
        }
    }

    private static void updateOne(Context context, AppWidgetManager awm, int widgetId, Bundle options) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_pastdue);
        int minW = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280) : 280;
        int minH = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130) : 130;
        boolean isOneRow = minH < 92;

        int fgColor = WidgetPrefs.resolveForegroundColor(context);
        int pastDueCount = countPastDueTasks(context);

        views.setImageViewBitmap(
            R.id.widget_pastdue_bg,
            WidgetPrefs.renderPillBackground(context, Math.max(minW, 130), Math.max(minH, 54), !isOneRow)
        );
        String headerLabel = "PAST DUE (" + pastDueCount + ")";
        views.setImageViewBitmap(
            R.id.widget_pastdue_title,
            WidgetPrefs.renderMontserratText(context, headerLabel, minW < 185 ? 10.5f : 11.5f, Color.parseColor("#F87171"), true)
        );
        views.setInt(R.id.widget_pastdue_add, "setColorFilter", fgColor);

        Intent svcIntent = new Intent(context, FaioraWidgetListService.class);
        svcIntent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        svcIntent.putExtra(FaioraWidgetListService.EXTRA_MODE, FaioraWidgetListService.MODE_PASTDUE);
        svcIntent.setData(Uri.parse("faiora://widget/pastdue/" + widgetId));
        views.setRemoteAdapter(R.id.widget_list_view, svcIntent);
        views.setEmptyView(R.id.widget_list_view, R.id.widget_empty_view);

        PendingIntent addPi = FaioraQuickAddWidgetProvider.buildOverlayIntent(context, widgetId * 100 + 91, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_pastdue_add, addPi);

        Intent appIntent = new Intent(context, MainActivity.class);
        appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int immFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        int mutFlags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? PendingIntent.FLAG_MUTABLE : 0);
        PendingIntent appPi = PendingIntent.getActivity(context, widgetId * 100 + 92, appIntent, immFlags);
        PendingIntent templatePi = PendingIntent.getActivity(context, widgetId * 100 + 93, appIntent, mutFlags);
        views.setOnClickPendingIntent(R.id.widget_pastdue_root, appPi);
        views.setPendingIntentTemplate(R.id.widget_list_view, templatePi);

        awm.updateAppWidget(widgetId, views);
    }

    private static int countPastDueTasks(Context ctx) {
        List<JSONObject> all = FaioraUpcomingWidgetProvider.loadIncompleteTasks(ctx);
        String todayStr = FaioraUpcomingWidgetProvider.getDateOffset(0);
        String nowTime = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());
        int count = 0;
        for (JSONObject t : all) {
            String dd = t.optString("dueDate", "");
            String dt = t.optString("dueTime", "");
            if (dd.isEmpty()) continue;
            if (dd.compareTo(todayStr) < 0 || (todayStr.equals(dd) && !dt.isEmpty() && dt.compareTo(nowTime) < 0)) {
                count++;
            }
        }
        return count;
    }
}
