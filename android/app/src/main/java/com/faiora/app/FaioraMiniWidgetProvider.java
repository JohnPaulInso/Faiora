// (2026-07-13) 1x1 Faiora Quick Button widget provider. Prev: none
package com.faiora.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.os.Bundle;
import android.widget.RemoteViews;

public class FaioraMiniWidgetProvider extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            updateOne(context, appWidgetManager, id);
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
        updateOne(context, appWidgetManager, appWidgetId);
    }

    public static void updateMiniWidgets(Context context) {
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;
        int[] ids = awm.getAppWidgetIds(new ComponentName(context, FaioraMiniWidgetProvider.class));
        if (ids != null) {
            for (int id : ids) updateOne(context, awm, id);
        }
    }

    private static void updateOne(Context context, AppWidgetManager awm, int widgetId) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_mini);
        views.setImageViewBitmap(R.id.widget_mini_bg, WidgetPrefs.renderSquircleBackground(context, 64));
        PendingIntent pi = FaioraQuickAddWidgetProvider.buildOverlayIntent(context, widgetId * 100 + 50, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_mini_root, pi);
        views.setOnClickPendingIntent(R.id.widget_mini_logo, pi);
        views.setOnClickPendingIntent(R.id.widget_mini_plus, pi);
        awm.updateAppWidget(widgetId, views);
    }
}
