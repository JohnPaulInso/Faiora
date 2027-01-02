// (2026-07-13) Background receiver with direct Firestore sync & Toast. Prev: queue only
package com.faiora.app;

import android.app.NotificationManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import com.getcapacitor.JSObject;
import org.json.JSONArray;
import org.json.JSONObject;

public class TaskActionReceiver extends BroadcastReceiver {
    public static final String ACTION_TASK_NOTIFICATION = "com.faiora.app.ACTION_TASK_NOTIFICATION";
    public static final String PREFS_COMPLETED = "faiora_completed_tasks";
    public static final String PREFS_ACTIONS = "faiora_pending_task_actions";
    public static final String KEY_ACTIONS = "actions";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) return;
        try {
            int notificationId = intent.getIntExtra("notificationId", 0);
            String actionId = intent.getStringExtra("actionId");
            String taskId = intent.getStringExtra("taskId");
            String taskName = intent.getStringExtra("taskText");

            if (taskId == null || taskId.isEmpty() || taskName == null || taskName.isEmpty()) {
                String notificationJsonStr = intent.getStringExtra("notification");
                if (notificationJsonStr != null && !notificationJsonStr.isEmpty()) {
                    try {
                        JSObject json = new JSObject(notificationJsonStr);
                        JSObject extra = json.getJSObject("extra");
                        if (extra == null) extra = json.getJSObject("data");
                        if (extra != null) {
                            if (taskId == null || taskId.isEmpty()) taskId = extra.getString("taskId");
                            if (taskName == null || taskName.isEmpty()) taskName = extra.getString("taskText");
                        }
                        if (taskName == null || taskName.isEmpty()) {
                            String body = json.getString("body");
                            if (body != null) {
                                taskName = body.replaceFirst("^[^:]+:\\s*", "").trim();
                            }
                        }
                    } catch (Exception ignored) {}
                }
            }

            NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

            // (2026-07-13) Inline Add New adds directly in bg with system Toast. Prev: waited for open
            if ("add_new".equals(actionId)) {
                android.os.Bundle results = androidx.core.app.RemoteInput.getResultsFromIntent(intent);
                CharSequence typed = results != null ? results.getCharSequence("LocalNotificationRemoteInput") : null;
                if (nm != null) {
                    if (notificationId != 0) nm.cancel(notificationId);
                    if (taskId != null && !taskId.isEmpty()) {
                        int hash = ("faiora-task-" + taskId).hashCode();
                        nm.cancel(Math.abs(hash != 0 ? hash : 1));
                    }
                }
                String text = typed != null ? typed.toString().trim() : "";
                if (!text.isEmpty()) {
                    final PendingResult pr = goAsync();
                    FaioraBackgroundTaskSync.addTaskInBackground(
                        context,
                        text,
                        null,
                        null,
                        null,
                        null,
                        false,
                        null,
                        true,
                        pr::finish
                    );
                }
                return;
            }

            if (nm != null) {
                if (notificationId != 0) {
                    nm.cancel(notificationId);
                }
                if (taskId != null && !taskId.isEmpty()) {
                    int hash = ("faiora-task-" + taskId).hashCode();
                    nm.cancel(Math.abs(hash != 0 ? hash : 1));
                    try {
                        nm.cancel(Math.abs(("faiora-sched-1h-" + taskId).hashCode()));
                        nm.cancel(Math.abs(("faiora-sched-due-" + taskId).hashCode()));
                        nm.cancel(Math.abs(("faiora-sched-24h-" + taskId).hashCode()));
                    } catch (Exception ignored) {}
                }
            }

            if (taskId != null && !taskId.isEmpty() && actionId != null) {
                // (2026-07-13) Purge all future AlarmManager reminders on complete. Prev: prefs only
                if ("complete_task".equals(actionId)) {
                    FaioraBackgroundTaskSync.cancelAllNotificationsForTask(context, taskId);
                }

                SharedPreferences actSp = context.getSharedPreferences(PREFS_ACTIONS, Context.MODE_PRIVATE);
                String existing = actSp.getString(KEY_ACTIONS, "[]");
                JSONArray array;
                try {
                    array = new JSONArray(existing);
                } catch (Exception e) {
                    array = new JSONArray();
                }
                JSONObject item = new JSONObject();
                item.put("taskId", taskId);
                item.put("action", actionId);
                item.put("timestamp", System.currentTimeMillis());
                array.put(item);
                actSp.edit().putString(KEY_ACTIONS, array.toString()).apply();

                final PendingResult pr = goAsync();
                FaioraBackgroundTaskSync.applyTaskActionInBackground(context, taskId, taskName, actionId, pr::finish);
            }
        } catch (Exception ignored) {}
    }
}
