// (2026-07-13) Adaptive 1x2 to 2x4 Faiora Quick-Add home screen widget. Prev: none
package com.faiora.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.widget.RemoteViews;

public class FaioraQuickAddWidgetProvider extends AppWidgetProvider {

    public static final String EXTRA_PRESET = "faiora_widget_preset";
    public static final String EXTRA_AUTO_VOICE = "faiora_widget_auto_voice";
    public static final String EXTRA_FOCUS_SCHEDULE = "faiora_widget_focus_schedule";
    public static final String EXTRA_FOCUS_REMINDERS = "faiora_widget_focus_reminders";
    public static final String EXTRA_PIN_DEFAULT = "faiora_widget_pin_default";

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId, appWidgetManager.getAppWidgetOptions(appWidgetId));
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
        updateWidget(context, appWidgetManager, appWidgetId, newOptions);
    }

    public static void updateAllWidgets(Context context) {
        if (context == null) return;
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;
        int[] ids = awm.getAppWidgetIds(new ComponentName(context, FaioraQuickAddWidgetProvider.class));
        if (ids != null) {
            for (int id : ids) {
                updateWidget(context, awm, id, awm.getAppWidgetOptions(id));
            }
        }
    }

    public static void updateWidget(Context context, AppWidgetManager awm, int widgetId, Bundle options) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_quick_add);

        int minW = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260) : 260;
        int minH = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 54) : 54;
        boolean isNarrow = minW < 175;   // 1x2 compact pill
        boolean isExpanded = minH >= 96; // 2x3 or 2x4 tall card with preset bar

        int baseColor = WidgetPrefs.resolveBaseColor(context, WidgetPrefs.getTheme(context), WidgetPrefs.getCustomColor(context));
        boolean lightBg = WidgetPrefs.isColorLight(baseColor);
        int iconTint = WidgetPrefs.resolveForegroundColor(context);
        int hintColor = WidgetPrefs.resolveHintColor(context);

        views.setImageViewBitmap(
            R.id.widget_bg_image,
            WidgetPrefs.renderPillBackground(context, Math.max(minW, 140), isExpanded ? Math.max(minH, 108) : 54, isExpanded)
        );

        String prompt = isNarrow ? "Add task..." : "Add a task...";
        views.setImageViewBitmap(
            R.id.widget_hint_img,
            WidgetPrefs.renderMontserratText(context, prompt, isNarrow ? 13f : 14.5f, hintColor, false)
        );

        // Main bar tap -> opens instant translucent typing overlay directly on homescreen
        PendingIntent mainOverlayPi = buildOverlayIntent(context, widgetId * 100 + 1, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_root, mainOverlayPi);
        views.setOnClickPendingIntent(R.id.widget_bar_row, mainOverlayPi);
        views.setOnClickPendingIntent(R.id.widget_hint_img, mainOverlayPi);

        // Logo tap -> opens instant overlay (or main app if desired; overlay matches Google/Chrome widget)
        views.setOnClickPendingIntent(R.id.widget_logo, mainOverlayPi);

        // Customizable Right Shortcut 1 & Shortcut 2
        String sc1 = WidgetPrefs.getShortcut1(context);
        String sc2 = WidgetPrefs.getShortcut2(context);
        bindShortcut(context, views, R.id.widget_shortcut_1, sc1, iconTint, widgetId * 100 + 2, false);
        bindShortcut(context, views, R.id.widget_shortcut_2, sc2, iconTint, widgetId * 100 + 3, isNarrow);

        // Expanded 2x3 / 2x4 quick-schedule row
        if (isExpanded) {
            views.setViewVisibility(R.id.widget_expanded_row, View.VISIBLE);
            views.setImageViewBitmap(R.id.widget_chip_prio, WidgetPrefs.renderChipBitmap(context, "PRIO", true, lightBg));
            views.setImageViewBitmap(R.id.widget_chip_later, WidgetPrefs.renderChipBitmap(context, "LATER", false, lightBg));
            views.setImageViewBitmap(R.id.widget_chip_tomm, WidgetPrefs.renderChipBitmap(context, "TOMM", false, lightBg));
            views.setImageViewBitmap(R.id.widget_chip_pin, WidgetPrefs.renderChipBitmap(context, "PIN", false, lightBg));
            views.setInt(R.id.widget_chip_config, "setColorFilter", iconTint);

            views.setOnClickPendingIntent(R.id.widget_chip_prio, buildOverlayIntent(context, widgetId * 100 + 11, "prio", false, false, false, false));
            views.setOnClickPendingIntent(R.id.widget_chip_later, buildOverlayIntent(context, widgetId * 100 + 12, "later", false, false, false, false));
            views.setOnClickPendingIntent(R.id.widget_chip_tomm, buildOverlayIntent(context, widgetId * 100 + 13, "tomorrow", false, false, false, false));
            views.setOnClickPendingIntent(R.id.widget_chip_pin, buildOverlayIntent(context, widgetId * 100 + 14, null, false, false, false, true));
            views.setOnClickPendingIntent(R.id.widget_chip_config, buildConfigIntent(context, widgetId * 100 + 15, widgetId));
        } else {
            views.setViewVisibility(R.id.widget_expanded_row, View.GONE);
        }

        awm.updateAppWidget(widgetId, views);
    }

    private static void bindShortcut(Context context, RemoteViews views, int viewId, String shortcut, int tintColor, int reqCode, boolean forceHide) {
        int drawable = WidgetPrefs.getShortcutDrawable(shortcut);
        if (forceHide || drawable == 0 || WidgetPrefs.SHORTCUT_NONE.equals(shortcut)) {
            views.setViewVisibility(viewId, View.GONE);
            return;
        }
        views.setViewVisibility(viewId, View.VISIBLE);
        views.setImageViewResource(viewId, drawable);
        views.setInt(viewId, "setColorFilter", tintColor);

        if (WidgetPrefs.SHORTCUT_SETTINGS.equals(shortcut)) {
            views.setOnClickPendingIntent(viewId, buildConfigIntent(context, reqCode, AppWidgetManager.INVALID_APPWIDGET_ID));
        } else if (WidgetPrefs.SHORTCUT_MIC.equals(shortcut)) {
            views.setOnClickPendingIntent(viewId, buildOverlayIntent(context, reqCode, null, true, false, false, false));
        } else if (WidgetPrefs.SHORTCUT_SCHEDULE.equals(shortcut)) {
            views.setOnClickPendingIntent(viewId, buildOverlayIntent(context, reqCode, null, false, true, false, false));
        } else if (WidgetPrefs.SHORTCUT_REMINDER.equals(shortcut)) {
            views.setOnClickPendingIntent(viewId, buildOverlayIntent(context, reqCode, null, false, false, true, false));
        } else if (WidgetPrefs.SHORTCUT_PIN.equals(shortcut)) {
            views.setOnClickPendingIntent(viewId, buildOverlayIntent(context, reqCode, null, false, false, false, true));
        }
    }

    private static PendingIntent buildOverlayIntent(
        Context context,
        int reqCode,
        String preset,
        boolean autoVoice,
        boolean focusSchedule,
        boolean focusReminders,
        boolean pinDefault
    ) {
        Intent intent = new Intent(context, WidgetQuickAddActivity.class);
        intent.setAction("com.faiora.app.WIDGET_QUICK_ADD_" + reqCode);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (preset != null) intent.putExtra(EXTRA_PRESET, preset);
        if (autoVoice) intent.putExtra(EXTRA_AUTO_VOICE, true);
        if (focusSchedule) intent.putExtra(EXTRA_FOCUS_SCHEDULE, true);
        if (focusReminders) intent.putExtra(EXTRA_FOCUS_REMINDERS, true);
        if (pinDefault) intent.putExtra(EXTRA_PIN_DEFAULT, true);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getActivity(context, reqCode, intent, flags);
    }

    private static PendingIntent buildConfigIntent(Context context, int reqCode, int widgetId) {
        Intent intent = new Intent(context, WidgetConfigActivity.class);
        intent.setAction("com.faiora.app.WIDGET_CONFIG_" + reqCode);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId);
        }
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        return PendingIntent.getActivity(context, reqCode, intent, flags);
    }
}
