package com.faiora.app;

import android.appwidget.AppWidgetManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.webkit.JavascriptInterface;

final class NativeAlarmBridge {
    private final MainActivity activity;

    NativeAlarmBridge(MainActivity activity) {
        this.activity = activity;
    }

    @JavascriptInterface
    public boolean scheduleAlarm(String alarmId, String label, String time, long triggerAtMillis, boolean repeatDaily) {
        return NativeAlarmScheduler.scheduleAlarm(
            activity.getApplicationContext(),
            new NativeAlarmScheduler.AlarmRecord(alarmId, label, time, triggerAtMillis, repeatDaily)
        );
    }

    @JavascriptInterface
    public void cancelAlarm(String alarmId) {
        NativeAlarmScheduler.cancelAlarm(activity.getApplicationContext(), alarmId);
    }

    @JavascriptInterface
    public boolean hasOverlayPermission() {
        return NativeAlarmScheduler.canDrawOverlays(activity.getApplicationContext());
    }

    @JavascriptInterface
    public void requestOverlayPermission() {
        activity.runOnUiThread(() -> NativeAlarmScheduler.requestOverlayPermission(activity));
    }

    @JavascriptInterface
    public String consumeEvents() {
        return AlarmStore.consumeEvents(activity.getApplicationContext());
    }

    @JavascriptInterface
    public void dismissActiveAlarm() {
        NativeAlarmScheduler.stopAlarmPlayback();
    }

    @JavascriptInterface
    public void startActiveAlarm() {
        NativeAlarmScheduler.startAlarmPlayback(activity.getApplicationContext());
    }

    // (2026-07-13) Purge alarms on complete & clear flag on reopen. Prev: only set true
    @JavascriptInterface
    public void markTaskCompleted(String taskId, boolean completed) {
        if (taskId == null || taskId.isEmpty()) return;
        Context appCtx = activity.getApplicationContext();
        if (completed) {
            FaioraBackgroundTaskSync.cancelAllNotificationsForTask(appCtx, taskId);
        } else {
            SharedPreferences sp = appCtx.getSharedPreferences(TaskActionReceiver.PREFS_COMPLETED, Context.MODE_PRIVATE);
            sp.edit().remove(taskId).apply();
        }
    }

    // (2026-07-13) Bulk sync completed task IDs & purge zombie reminders. Prev: none
    @JavascriptInterface
    public void syncCompletedTasks(String completedIdsJson) {
        FaioraBackgroundTaskSync.syncCompletedTasks(activity.getApplicationContext(), completedIdsJson);
    }

    // (2026-07-13) Save Firebase auth/metadata for bg sync & Home Widget. Prev: none
    @JavascriptInterface
    public void syncAuthContext(
        String uid,
        String collection,
        String idToken,
        String refreshToken,
        String apiKey,
        String projectId,
        String categoriesJson,
        String customSectionsJson
    ) {
        Context appCtx = activity.getApplicationContext();
        FaioraBackgroundTaskSync.saveAuthContext(
            appCtx,
            uid,
            collection,
            idToken,
            refreshToken,
            apiKey,
            projectId,
            categoriesJson,
            customSectionsJson
        );
        FaioraQuickAddWidgetProvider.updateAllWidgets(appCtx);
    }

    // (2026-07-13) Flush widget cache & refresh all widgets on UI thread. Prev: bg thread
    @JavascriptInterface
    public void syncWidgetTasks(String tasksJson) {
        Context appCtx = activity.getApplicationContext();
        FaioraBackgroundTaskSync.saveWidgetTasksCache(appCtx, tasksJson);
        activity.runOnUiThread(() -> FaioraQuickAddWidgetProvider.updateAllWidgets(appCtx));
    }

    // (2026-07-13) Open Faiora widget customization screen from app. Prev: none
    @JavascriptInterface
    public void openWidgetConfig() {
        activity.runOnUiThread(() -> {
            Intent intent = new Intent(activity, WidgetConfigActivity.class);
            activity.startActivity(intent);
        });
    }

    // (2026-07-13) Request OS launcher to pin Faiora widget to home screen. Prev: none
    @JavascriptInterface
    public boolean pinWidget() {
        Context appCtx = activity.getApplicationContext();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            AppWidgetManager awm = AppWidgetManager.getInstance(appCtx);
            ComponentName provider = new ComponentName(appCtx, FaioraQuickAddWidgetProvider.class);
            if (awm != null && awm.isRequestPinAppWidgetSupported()) {
                activity.runOnUiThread(() -> awm.requestPinAppWidget(provider, null, null));
                return true;
            }
        }
        FaioraBackgroundTaskSync.showSystemToast(appCtx, "Long-press home screen > Widgets > Faiora");
        return false;
    }

    // (2026-07-13) Expose background task actions to WebView. Prev: none
    @JavascriptInterface
    public String consumeTaskActions() {
        SharedPreferences sp = activity.getApplicationContext().getSharedPreferences("faiora_pending_task_actions", Context.MODE_PRIVATE);
        String actions = sp.getString("actions", "[]");
        sp.edit().remove("actions").apply();
        return actions == null ? "[]" : actions;
    }
}
