// (2026-07-13) Smart size-adaptive Faiora Pro widget; hides chips when narrow. Prev: squeezed small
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

    protected boolean allowExpandedChips() {
        return true;
    }

    protected boolean preferMinimalMode() {
        return false;
    }

    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        for (int appWidgetId : appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId, appWidgetManager.getAppWidgetOptions(appWidgetId), allowExpandedChips(), preferMinimalMode());
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
        updateWidget(context, appWidgetManager, appWidgetId, newOptions, allowExpandedChips(), preferMinimalMode());
    }

    // (2026-07-13) Refresh all 4 Faiora widget designs after customization. Prev: single provider
    public static void updateAllWidgets(Context context) {
        if (context == null) return;
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;

        int[] proIds = awm.getAppWidgetIds(new ComponentName(context, FaioraQuickAddWidgetProvider.class));
        if (proIds != null) {
            for (int id : proIds) updateWidget(context, awm, id, awm.getAppWidgetOptions(id), true, false);
        }

        int[] barIds = awm.getAppWidgetIds(new ComponentName(context, FaioraBarWidgetProvider.class));
        if (barIds != null) {
            for (int id : barIds) updateWidget(context, awm, id, awm.getAppWidgetOptions(id), false, false);
        }

        int[] compactIds = awm.getAppWidgetIds(new ComponentName(context, FaioraCompactWidgetProvider.class));
        if (compactIds != null) {
            for (int id : compactIds) updateWidget(context, awm, id, awm.getAppWidgetOptions(id), false, true);
        }

        FaioraMiniWidgetProvider.updateMiniWidgets(context);
        FaioraUpcomingWidgetProvider.updateUpcomingWidgets(context);
        FaioraScheduleWidgetProvider.updateScheduleWidgets(context);
        FaioraPastDueWidgetProvider.updatePastDueWidgets(context);
    }

    public static void updateWidget(
        Context context,
        AppWidgetManager awm,
        int widgetId,
        Bundle options,
        boolean allowChips,
        boolean minimalMode
    ) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_quick_add);

        int minW = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, minimalMode ? 140 : 280) : (minimalMode ? 140 : 280);
        int minH = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, allowChips ? 110 : 52) : (allowChips ? 110 : 52);

        // (2026-07-13) Show mic shortcut on 2x1 compact pill too. Prev: hidden on <185dp
        boolean showChips = allowChips && minH >= 96 && minW >= 250;
        boolean hideAllShortcuts = (minW < 95);
        boolean hideSecondShortcut = hideAllShortcuts || (minW < 240) || minimalMode;

        int baseColor = WidgetPrefs.resolveBaseColor(context, WidgetPrefs.getTheme(context), WidgetPrefs.getCustomColor(context));
        boolean lightBg = WidgetPrefs.isColorLight(baseColor);
        int iconTint = WidgetPrefs.resolveForegroundColor(context);
        int hintColor = WidgetPrefs.resolveHintColor(context);

        views.setImageViewBitmap(
            R.id.widget_bg_image,
            WidgetPrefs.renderPillBackground(
                context,
                Math.max(minW, 130),
                showChips ? Math.max(minH, 108) : 54,
                showChips
            )
        );

        String prompt = minW < 195 ? "Add task..." : "Add a task...";
        float textSp = minW < 195 ? 13.5f : 14.5f;
        views.setImageViewBitmap(
            R.id.widget_hint_img,
            WidgetPrefs.renderMontserratText(context, prompt, textSp, hintColor, false)
        );

        PendingIntent mainOverlayPi = buildOverlayIntent(context, widgetId * 100 + 1, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_root, mainOverlayPi);
        views.setOnClickPendingIntent(R.id.widget_bar_row, mainOverlayPi);
        views.setOnClickPendingIntent(R.id.widget_hint_img, mainOverlayPi);
        views.setOnClickPendingIntent(R.id.widget_logo, mainOverlayPi);

        // (2026-07-13) Always bind mic on 2x1 compact pill. Prev: user shortcut only
        String sc1 = minimalMode ? WidgetPrefs.SHORTCUT_MIC : WidgetPrefs.getShortcut1(context);
        String sc2 = WidgetPrefs.getShortcut2(context);
        bindShortcut(context, views, R.id.widget_shortcut_1, sc1, iconTint, widgetId * 100 + 2, hideAllShortcuts);
        bindShortcut(context, views, R.id.widget_shortcut_2, sc2, iconTint, widgetId * 100 + 3, hideSecondShortcut);

        if (showChips) {
            views.setViewVisibility(R.id.widget_expanded_row, View.VISIBLE);
            views.setImageViewBitmap(R.id.widget_chip_prio, WidgetPrefs.renderChipBitmap(context, "PRIO", R.drawable.ic_widget_bolt, true, lightBg));
            views.setImageViewBitmap(R.id.widget_chip_later, WidgetPrefs.renderChipBitmap(context, "LATER", R.drawable.ic_widget_clock, false, lightBg));
            views.setImageViewBitmap(R.id.widget_chip_tomm, WidgetPrefs.renderChipBitmap(context, "TOMM", R.drawable.ic_widget_sun, false, lightBg));
            views.setImageViewBitmap(R.id.widget_chip_pin, WidgetPrefs.renderChipBitmap(context, "PIN", R.drawable.ic_widget_pin, false, lightBg));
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

    public static PendingIntent buildOverlayIntent(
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

    public static PendingIntent buildConfigIntent(Context context, int reqCode, int widgetId) {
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
