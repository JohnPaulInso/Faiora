// (2026-07-13) Native background Firestore sync, Toast & notif purge. Prev: app-open only
package com.faiora.app;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Iterator;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class FaioraBackgroundTaskSync {
    public static final String PREFS_BG_SYNC = "faiora_bg_sync";
    private static final String PREFS_NOTIF_STORE = "NOTIFICATION_STORE";
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor();
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private FaioraBackgroundTaskSync() {}

    public static void showSystemToast(Context context, String message) {
        if (context == null || message == null || message.isEmpty()) return;
        final Context appCtx = context.getApplicationContext();
        MAIN_HANDLER.post(() -> Toast.makeText(appCtx, message, Toast.LENGTH_SHORT).show());
    }

    public static void saveAuthContext(
        Context context,
        String uid,
        String collection,
        String idToken,
        String refreshToken,
        String apiKey,
        String projectId,
        String categoriesJson,
        String customSectionsJson
    ) {
        if (context == null) return;
        SharedPreferences sp = context.getApplicationContext().getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE);
        SharedPreferences.Editor ed = sp.edit();
        if (uid != null && !uid.isEmpty()) ed.putString("uid", uid);
        if (collection != null && !collection.isEmpty()) ed.putString("collection", collection);
        if (idToken != null && !idToken.isEmpty()) {
            ed.putString("idToken", idToken);
            ed.putLong("idTokenSavedAt", System.currentTimeMillis());
        }
        if (refreshToken != null && !refreshToken.isEmpty()) ed.putString("refreshToken", refreshToken);
        if (apiKey != null && !apiKey.isEmpty()) ed.putString("apiKey", apiKey);
        if (projectId != null && !projectId.isEmpty()) ed.putString("projectId", projectId);
        if (categoriesJson != null) ed.putString("categoriesJson", categoriesJson);
        if (customSectionsJson != null) ed.putString("customSectionsJson", customSectionsJson);
        ed.apply();
    }

    public static String getCategoriesJson(Context context) {
        if (context == null) return "[]";
        return context.getApplicationContext()
            .getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE)
            .getString("categoriesJson", "[]");
    }

    public static String getCustomSectionsJson(Context context) {
        if (context == null) return "[]";
        return context.getApplicationContext()
            .getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE)
            .getString("customSectionsJson", "[]");
    }

    // (2026-07-13) Purge all AlarmManager & tray alerts for completed task. Prev: tray only
    public static void cancelAllNotificationsForTask(Context context, String taskId) {
        if (context == null || taskId == null || taskId.isEmpty()) return;
        Context appCtx = context.getApplicationContext();

        SharedPreferences compSp = appCtx.getSharedPreferences(TaskActionReceiver.PREFS_COMPLETED, Context.MODE_PRIVATE);
        compSp.edit().putBoolean(taskId, true).apply();

        NotificationManager nm = (NotificationManager) appCtx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            String[] seeds = new String[] {
                "faiora-task-" + taskId,
                "faiora-sched-1h-" + taskId,
                "faiora-sched-due-" + taskId,
                "faiora-sched-24h-" + taskId,
                "faiora-1h-" + taskId,
                "faiora-due-" + taskId,
                "faiora-24h-" + taskId
            };
            for (String s : seeds) {
                try {
                    int h = Math.abs(s.hashCode() != 0 ? s.hashCode() : 1);
                    nm.cancel(h);
                } catch (Exception ignored) {}
            }
        }

        // Scan Capacitor LocalNotifications store and cancel matching AlarmManager PendingIntents
        try {
            SharedPreferences store = appCtx.getSharedPreferences(PREFS_NOTIF_STORE, Context.MODE_PRIVATE);
            Map<String, ?> all = store.getAll();
            if (all != null && !all.isEmpty()) {
                SharedPreferences.Editor ed = store.edit();
                AlarmManager am = (AlarmManager) appCtx.getSystemService(Context.ALARM_SERVICE);
                Class<?> publisherClass = null;
                try {
                    publisherClass = Class.forName("com.capacitorjs.plugins.localnotifications.TimedNotificationPublisher");
                } catch (Exception ignored) {}

                boolean modified = false;
                for (Map.Entry<String, ?> entry : all.entrySet()) {
                    Object val = entry.getValue();
                    if (!(val instanceof String)) continue;
                    String raw = (String) val;
                    if (!raw.contains(taskId)) continue;
                    try {
                        JSONObject obj = new JSONObject(raw);
                        JSONObject extra = obj.optJSONObject("extra");
                        if (extra == null) extra = obj.optJSONObject("data");
                        String storedTaskId = extra != null ? extra.optString("taskId", "") : "";
                        if (taskId.equals(storedTaskId)) {
                            ed.remove(entry.getKey());
                            modified = true;
                            int notifId = Integer.parseInt(entry.getKey());
                            if (nm != null) nm.cancel(notifId);
                            if (am != null && publisherClass != null) {
                                Intent i = new Intent(appCtx, publisherClass);
                                int flags = PendingIntent.FLAG_NO_CREATE | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
                                PendingIntent pi = PendingIntent.getBroadcast(appCtx, notifId, i, flags);
                                if (pi != null) {
                                    am.cancel(pi);
                                    pi.cancel();
                                }
                            }
                        }
                    } catch (Exception ignored) {}
                }
                if (modified) ed.apply();
            }
        } catch (Exception ignored) {}
    }

    public static void syncCompletedTasks(Context context, String jsonArrayStr) {
        if (context == null || jsonArrayStr == null) return;
        Context appCtx = context.getApplicationContext();
        try {
            JSONArray arr = new JSONArray(jsonArrayStr);
            SharedPreferences compSp = appCtx.getSharedPreferences(TaskActionReceiver.PREFS_COMPLETED, Context.MODE_PRIVATE);
            SharedPreferences.Editor ed = compSp.edit();
            ed.clear();
            for (int i = 0; i < arr.length(); i++) {
                String tid = arr.optString(i, "");
                if (!tid.isEmpty()) ed.putBoolean(tid, true);
            }
            ed.apply();
            for (int i = 0; i < arr.length(); i++) {
                String tid = arr.optString(i, "");
                if (!tid.isEmpty()) cancelAllNotificationsForTask(appCtx, tid);
            }
        } catch (Exception ignored) {}
    }

    public static String[] computeLaterSlot() {
        Calendar now = Calendar.getInstance();
        int h = now.get(Calendar.HOUR_OF_DAY);
        int m = now.get(Calendar.MINUTE);
        SimpleDateFormat dateFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        SimpleDateFormat timeFmt = new SimpleDateFormat("HH:mm", Locale.US);

        Calendar tomorrow = (Calendar) now.clone();
        tomorrow.add(Calendar.DAY_OF_YEAR, 1);
        String tmrwDate = dateFmt.format(tomorrow.getTime());

        boolean isLateNight = (h >= 22) || (h == 0 && m > 30) || (h > 0 && h < 6);
        if (!isLateNight) {
            boolean isNight1h = (h >= 20 && h < 22) || (h == 0 && m <= 30);
            Calendar later = (Calendar) now.clone();
            later.add(Calendar.HOUR_OF_DAY, isNight1h ? 1 : 4);
            int mins = later.get(Calendar.MINUTE);
            int rounded = Math.round(mins / 10.0f) * 10;
            later.set(Calendar.MINUTE, 0);
            later.set(Calendar.SECOND, 0);
            later.set(Calendar.MILLISECOND, 0);
            later.add(Calendar.MINUTE, rounded);
            String todayStr = dateFmt.format(now.getTime());
            if (todayStr.equals(dateFmt.format(later.getTime())) && later.get(Calendar.HOUR_OF_DAY) < 22) {
                return new String[] { todayStr, timeFmt.format(later.getTime()) };
            }
        }
        return new String[] { tmrwDate, "10:00" };
    }

    // (2026-07-13) Capitalize first letter of every word & word boundary. Prev: space-split only
    public static String formatTaskTitle(String raw) {
        if (raw == null) return "";
        String t = raw.trim();
        if (t.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(t.length());
        boolean nextUpper = true;
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            if (Character.isLetterOrDigit(ch) || ch == '_') {
                if (nextUpper && Character.isLetter(ch)) {
                    sb.append(Character.toUpperCase(ch));
                } else {
                    sb.append(ch);
                }
                nextUpper = false;
            } else {
                sb.append(ch);
                nextUpper = true;
            }
        }
        return sb.toString();
    }

    public static String shortTaskLabel(String taskName) {
        String clean = formatTaskTitle(taskName);
        if (clean.isEmpty()) return "Task";
        return clean.length() > 22 ? clean.substring(0, 19) + "..." : clean;
    }

    // (2026-07-13) Commit widget cache synchronously so RemoteViews reads fresh data. Prev: apply()
    public static void saveWidgetTasksCache(Context context, String tasksJson) {
        if (context == null || tasksJson == null) return;
        context.getApplicationContext()
            .getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE)
            .edit()
            .putString("widgetTasksJson", tasksJson)
            .commit();
    }

    public static String getWidgetTasksCache(Context context) {
        if (context == null) return "[]";
        return context.getApplicationContext()
            .getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE)
            .getString("widgetTasksJson", "[]");
    }

    private static void updateWidgetCacheWithAddedTasks(Context appCtx, JSONArray addedTasks) {
        if (addedTasks == null || addedTasks.length() == 0) return;
        try {
            JSONArray existing = new JSONArray(getWidgetTasksCache(appCtx));
            JSONArray next = new JSONArray();
            for (int i = 0; i < addedTasks.length(); i++) {
                next.put(addedTasks.getJSONObject(i));
            }
            for (int i = 0; i < existing.length(); i++) {
                next.put(existing.getJSONObject(i));
            }
            saveWidgetTasksCache(appCtx, next.toString());
            FaioraQuickAddWidgetProvider.updateAllWidgets(appCtx);
        } catch (Exception ignored) {}
    }

    private static void updateWidgetCacheOnAction(Context appCtx, String taskId, String actionId) {
        try {
            JSONArray existing = new JSONArray(getWidgetTasksCache(appCtx));
            JSONArray next = new JSONArray();
            for (int i = 0; i < existing.length(); i++) {
                JSONObject obj = existing.optJSONObject(i);
                if (obj == null) continue;
                if (taskId.equals(obj.optString("id", ""))) {
                    if ("complete_task".equals(actionId)) {
                        continue; // remove completed task from widget preview
                    }
                    if ("snooze_1h".equals(actionId)) {
                        long now = System.currentTimeMillis();
                        long baseMs = now;
                        long parsed = parseDueTimestamp(obj.optString("dueDate", ""), obj.optString("dueTime", ""));
                        if (parsed > baseMs) baseMs = parsed;
                        Date d = new Date(baseMs + 60L * 60L * 1000L);
                        obj.put("dueDate", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d));
                        obj.put("dueTime", new SimpleDateFormat("HH:mm", Locale.US).format(d));
                    } else if ("tomorrow".equals(actionId)) {
                        Calendar cal = Calendar.getInstance();
                        cal.add(Calendar.DAY_OF_YEAR, 1);
                        obj.put("dueDate", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime()));
                        obj.put("dueTime", "10:00");
                    }
                }
                next.put(obj);
            }
            saveWidgetTasksCache(appCtx, next.toString());
            FaioraQuickAddWidgetProvider.updateAllWidgets(appCtx);
        } catch (Exception ignored) {}
    }

    // (2026-07-13) Support multiline batch add + named instant toasts. Prev: single line only
    public static void addTaskInBackground(
        Context context,
        String rawText,
        String dueDate,
        String dueTime,
        JSONArray categories,
        JSONObject reminders,
        boolean pinned,
        String notepadSectionId,
        boolean showToasts,
        Runnable onFinished
    ) {
        if (context == null || rawText == null) {
            if (onFinished != null) onFinished.run();
            return;
        }
        final Context appCtx = context.getApplicationContext();
        String[] rawLines = rawText.split("\\r?\\n");
        final java.util.List<String> lines = new java.util.ArrayList<>();
        for (String line : rawLines) {
            String formatted = formatTaskTitle(line);
            if (!formatted.isEmpty()) lines.add(formatted);
        }
        if (lines.isEmpty()) {
            if (onFinished != null) onFinished.run();
            return;
        }

        // (2026-07-13) Quote task name in add progress toast. Prev: unquoted
        final String firstDisplay = shortTaskLabel(lines.get(0));
        if (showToasts) {
            showSystemToast(
                appCtx,
                lines.size() == 1 ? ("Adding \"" + firstDisplay + "\"...") : ("Adding " + lines.size() + " Tasks...")
            );
        }

        final long now = System.currentTimeMillis();
        final String finalDueDate;
        final String finalDueTime;
        if (dueDate == null) {
            if (pinned) {
                finalDueDate = "";
                finalDueTime = "";
            } else {
                String[] slot = computeLaterSlot();
                finalDueDate = slot[0];
                finalDueTime = slot[1];
            }
        } else {
            finalDueDate = dueDate;
            finalDueTime = dueTime != null ? dueTime : "";
        }

        final long dueTimestamp = parseDueTimestamp(finalDueDate, finalDueTime);
        final JSONArray finalCats = categories != null ? categories : new JSONArray();
        final JSONObject finalRems = reminders != null ? reminders : defaultReminders();
        final String finalSecId = pinned ? "" : (notepadSectionId != null ? notepadSectionId : "");

        final JSONArray newTasksArr = new JSONArray();
        for (int i = 0; i < lines.size(); i++) {
            try {
                String rand = Long.toString(10000 + new Random().nextInt(89999), 36);
                String taskId = "qt_" + (now + i) + "_" + rand;
                JSONObject taskObj = new JSONObject();
                taskObj.put("id", taskId);
                taskObj.put("text", lines.get(i));
                taskObj.put("dueDate", finalDueDate);
                taskObj.put("dueTime", finalDueTime);
                if (dueTimestamp > 0) taskObj.put("dueTimestamp", dueTimestamp);
                else taskObj.put("dueTimestamp", JSONObject.NULL);
                taskObj.put("categories", finalCats);
                taskObj.put("category", finalCats.length() > 0 ? finalCats.optString(0, "") : "");
                taskObj.put("progress", 0);
                taskObj.put("progressHistory", new JSONArray());
                taskObj.put("reminders", finalRems);
                taskObj.put("pinned", pinned);
                if (!finalSecId.isEmpty()) taskObj.put("notepadSectionId", finalSecId);
                else taskObj.put("notepadSectionId", JSONObject.NULL);
                taskObj.put("completed", false);
                taskObj.put("completedAt", JSONObject.NULL);
                taskObj.put("createdAt", now + i);
                taskObj.put("updatedAt", now + i);
                newTasksArr.put(taskObj);
            } catch (Exception ignored) {}
        }

        updateWidgetCacheWithAddedTasks(appCtx, newTasksArr);

        EXECUTOR.execute(() -> {
            boolean synced = false;
            try {
                synced = pushTasksBatchToFirestore(appCtx, newTasksArr);
            } catch (Exception ignored) {}

            try {
                SharedPreferences sp = appCtx.getSharedPreferences(TaskActionReceiver.PREFS_ACTIONS, Context.MODE_PRIVATE);
                JSONArray arr;
                try {
                    arr = new JSONArray(sp.getString(TaskActionReceiver.KEY_ACTIONS, "[]"));
                } catch (Exception e) {
                    arr = new JSONArray();
                }
                for (int i = 0; i < newTasksArr.length(); i++) {
                    JSONObject t = newTasksArr.optJSONObject(i);
                    if (t == null) continue;
                    JSONObject entry = new JSONObject();
                    entry.put("taskId", t.optString("id"));
                    entry.put("action", "add_new");
                    entry.put("text", t.optString("text"));
                    entry.put("dueDate", finalDueDate);
                    entry.put("dueTime", finalDueTime);
                    entry.put("categories", finalCats);
                    entry.put("reminders", finalRems);
                    entry.put("pinned", pinned);
                    if (!finalSecId.isEmpty()) entry.put("notepadSectionId", finalSecId);
                    entry.put("syncedToCloud", synced);
                    entry.put("timestamp", now + i);
                    arr.put(entry);
                }
                sp.edit().putString(TaskActionReceiver.KEY_ACTIONS, arr.toString()).apply();
            } catch (Exception ignored) {}

            // (2026-07-13) Quote task name in add completion toast. Prev: unquoted
            if (showToasts) {
                String doneMsg = lines.size() == 1
                    ? (synced ? ("Task \"" + firstDisplay + "\" Added") : ("Task \"" + firstDisplay + "\" Saved"))
                    : (synced ? (lines.size() + " Tasks Added") : (lines.size() + " Tasks Saved"));
                showSystemToast(appCtx, doneMsg);
            }
            if (onFinished != null) {
                MAIN_HANDLER.post(onFinished);
            }
        });
    }

    // (2026-07-13) Instant + completion quoted toasts for notif actions. Prev: unquoted
    public static void applyTaskActionInBackground(Context context, String taskId, String taskName, String actionId, Runnable onFinished) {
        if (context == null || taskId == null || taskId.isEmpty() || actionId == null) {
            if (onFinished != null) onFinished.run();
            return;
        }
        final Context appCtx = context.getApplicationContext();
        final String display = shortTaskLabel(taskName);

        if ("complete_task".equals(actionId)) {
            showSystemToast(appCtx, "Completing \"" + display + "\"...");
        } else if ("snooze_1h".equals(actionId)) {
            showSystemToast(appCtx, "Postponing \"" + display + "\"...");
        } else if ("tomorrow".equals(actionId)) {
            showSystemToast(appCtx, "Moving \"" + display + "\"...");
        }

        updateWidgetCacheOnAction(appCtx, taskId, actionId);

        EXECUTOR.execute(() -> {
            boolean synced = false;
            try {
                synced = mutateTaskInFirestore(appCtx, taskId, actionId);
            } catch (Exception ignored) {}
            if ("complete_task".equals(actionId)) {
                showSystemToast(appCtx, synced ? ("Task \"" + display + "\" Completed") : ("\"" + display + "\" Marked Completed"));
            } else if ("snooze_1h".equals(actionId)) {
                showSystemToast(appCtx, "\"" + display + "\" Postponed +1hr");
            } else if ("tomorrow".equals(actionId)) {
                showSystemToast(appCtx, "\"" + display + "\" Moved To Tomorrow");
            }
            if (onFinished != null) {
                MAIN_HANDLER.post(onFinished);
            }
        });
    }

    // (2026-07-13) Live-pull tasks from Firestore to widget cache in bg. Prev: local-only
    private static volatile long lastWidgetCloudFetchMs = 0L;

    // (2026-07-13) Lower cloud fetch cooldown to 5s for faster widget sync. Prev: 30s
    public static void refreshWidgetCacheFromFirestore(Context context, boolean force) {
        if (context == null) return;
        long now = System.currentTimeMillis();
        if (!force && (now - lastWidgetCloudFetchMs) < 5_000L) return;
        lastWidgetCloudFetchMs = now;
        final Context appCtx = context.getApplicationContext();
        EXECUTOR.execute(() -> {
            try {
                SharedPreferences sp = appCtx.getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE);
                String uid = sp.getString("uid", "");
                String collection = sp.getString("collection", "tasks");
                String projectId = sp.getString("projectId", "faiora-24f4a");
                if (uid == null || uid.isEmpty()) return;
                String token = obtainValidIdToken(appCtx);
                if (token == null || token.isEmpty()) return;

                String docUrl = "https://firestore.googleapis.com/v1/projects/" + projectId
                    + "/databases/(default)/documents/" + collection + "/" + uid;
                JSONObject doc = httpGetJson(docUrl, token);
                if (doc == null) return;
                JSONObject fields = doc.optJSONObject("fields");
                if (fields == null) return;
                JSONObject qtField = fields.optJSONObject("quickTasks");
                if (qtField == null) return;

                JSONArray parsed = new JSONArray();
                if (qtField.has("arrayValue")) {
                    JSONArray values = qtField.getJSONObject("arrayValue").optJSONArray("values");
                    if (values != null) {
                        for (int i = 0; i < values.length(); i++) {
                            JSONObject item = extractSimpleTaskFromFsValue(values.optJSONObject(i));
                            if (item != null) parsed.put(item);
                        }
                    }
                } else if (qtField.has("mapValue")) {
                    JSONObject mapFields = qtField.getJSONObject("mapValue").optJSONObject("fields");
                    if (mapFields != null) {
                        Iterator<String> keys = mapFields.keys();
                        while (keys.hasNext()) {
                            String k = keys.next();
                            JSONObject item = extractSimpleTaskFromFsValue(mapFields.optJSONObject(k));
                            if (item != null) parsed.put(item);
                        }
                    }
                }
                if (parsed.length() > 0) {
                    saveWidgetTasksCache(appCtx, parsed.toString());
                    MAIN_HANDLER.post(() -> FaioraQuickAddWidgetProvider.updateAllWidgets(appCtx));
                }
            } catch (Exception ignored) {}
        });
    }

    private static JSONObject extractSimpleTaskFromFsValue(JSONObject val) {
        if (val == null || !val.has("mapValue")) return null;
        try {
            JSONObject f = val.getJSONObject("mapValue").optJSONObject("fields");
            if (f == null) return null;
            boolean completed = f.optJSONObject("completed") != null && f.getJSONObject("completed").optBoolean("booleanValue", false);
            int progress = 0;
            JSONObject progObj = f.optJSONObject("progress");
            if (progObj != null) {
                if (progObj.has("integerValue")) progress = Integer.parseInt(progObj.optString("integerValue", "0"));
                else if (progObj.has("doubleValue")) progress = (int) progObj.optDouble("doubleValue", 0);
            }
            if (completed || progress >= 100) return null;

            String id = extractFsString(f.optJSONObject("id"));
            String text = extractFsString(f.optJSONObject("text"));
            if (text.isEmpty()) return null;
            String dueDate = extractFsString(f.optJSONObject("dueDate"));
            String dueTime = extractFsString(f.optJSONObject("dueTime"));
            boolean pinned = f.optJSONObject("pinned") != null && f.getJSONObject("pinned").optBoolean("booleanValue", false);

            JSONObject out = new JSONObject();
            out.put("id", id);
            out.put("text", text);
            out.put("dueDate", dueDate);
            out.put("dueTime", dueTime);
            out.put("pinned", pinned);
            out.put("completed", false);
            return out;
        } catch (Exception e) {
            return null;
        }
    }

    private static JSONObject defaultReminders() {
        JSONObject r = new JSONObject();
        try {
            r.put("24h", false);
            r.put("1h", true);
            r.put("due", true);
        } catch (Exception ignored) {}
        return r;
    }

    private static long parseDueTimestamp(String dueDate, String dueTime) {
        if (dueDate == null || dueDate.trim().isEmpty()) return 0L;
        try {
            String t = (dueTime != null && !dueTime.trim().isEmpty()) ? dueTime.trim() : "23:59";
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm", Locale.US);
            Date d = sdf.parse(dueDate.trim() + "T" + t);
            return d != null ? d.getTime() : 0L;
        } catch (Exception e) {
            return 0L;
        }
    }

    private static String obtainValidIdToken(Context appCtx) {
        SharedPreferences sp = appCtx.getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE);
        String idToken = sp.getString("idToken", "");
        long savedAt = sp.getLong("idTokenSavedAt", 0L);
        String refreshToken = sp.getString("refreshToken", "");
        String apiKey = sp.getString("apiKey", "");

        if (idToken != null && !idToken.isEmpty() && (System.currentTimeMillis() - savedAt) < 40L * 60L * 1000L) {
            return idToken;
        }
        if (refreshToken == null || refreshToken.isEmpty() || apiKey == null || apiKey.isEmpty()) {
            return idToken;
        }
        HttpURLConnection conn = null;
        try {
            URL url = new URL("https://securetoken.googleapis.com/v1/token?key=" + URLEncoder.encode(apiKey, "UTF-8"));
            conn = (HttpURLConnection) url.openConnection();
            conn.setRequestMethod("POST");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded");
            String body = "grant_type=refresh_token&refresh_token=" + URLEncoder.encode(refreshToken, "UTF-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(body.getBytes(StandardCharsets.UTF_8));
            }
            if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                String resp = readAll(conn.getInputStream());
                JSONObject json = new JSONObject(resp);
                String fresh = json.optString("id_token", "");
                String nextRefresh = json.optString("refresh_token", refreshToken);
                if (!fresh.isEmpty()) {
                    sp.edit()
                        .putString("idToken", fresh)
                        .putString("refreshToken", nextRefresh)
                        .putLong("idTokenSavedAt", System.currentTimeMillis())
                        .apply();
                    return fresh;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return idToken;
    }

    private static boolean pushTasksBatchToFirestore(Context appCtx, JSONArray newTasks) {
        if (newTasks == null || newTasks.length() == 0) return false;
        SharedPreferences sp = appCtx.getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE);
        String uid = sp.getString("uid", "");
        String collection = sp.getString("collection", "tasks");
        String projectId = sp.getString("projectId", "faiora-24f4a");
        if (uid == null || uid.isEmpty()) return false;

        String token = obtainValidIdToken(appCtx);
        if (token == null || token.isEmpty()) return false;

        String docUrl = "https://firestore.googleapis.com/v1/projects/" + projectId
            + "/databases/(default)/documents/" + collection + "/" + uid;

        JSONObject existingDoc = httpGetJson(docUrl, token);
        JSONObject fields = existingDoc != null ? existingDoc.optJSONObject("fields") : null;
        JSONObject qtField = fields != null ? fields.optJSONObject("quickTasks") : null;

        JSONObject updatedQtField = new JSONObject();

        // (2026-07-13) Keep toFirestoreValue inside try block for batch tasks. Prev: single task
        try {
            if (qtField != null && qtField.has("mapValue")) {
                JSONObject mapFields = qtField.getJSONObject("mapValue").optJSONObject("fields");
                if (mapFields == null) mapFields = new JSONObject();
                for (int i = 0; i < newTasks.length(); i++) {
                    JSONObject t = newTasks.getJSONObject(i);
                    mapFields.put(t.getString("id"), toFirestoreValue(t));
                }
                JSONObject mv = new JSONObject();
                mv.put("fields", mapFields);
                updatedQtField.put("mapValue", mv);
            } else {
                JSONArray nextValues = new JSONArray();
                for (int i = 0; i < newTasks.length(); i++) {
                    nextValues.put(toFirestoreValue(newTasks.getJSONObject(i)));
                }
                if (qtField != null && qtField.has("arrayValue")) {
                    JSONArray oldValues = qtField.getJSONObject("arrayValue").optJSONArray("values");
                    if (oldValues != null) {
                        for (int i = 0; i < oldValues.length(); i++) {
                            nextValues.put(oldValues.get(i));
                        }
                    }
                }
                JSONObject av = new JSONObject();
                av.put("values", nextValues);
                updatedQtField.put("arrayValue", av);
            }

            JSONObject patchBody = new JSONObject();
            JSONObject patchFields = new JSONObject();
            patchFields.put("quickTasks", updatedQtField);
            patchBody.put("fields", patchFields);

            return httpPatchJson(docUrl + "?updateMask.fieldPaths=quickTasks", token, patchBody.toString());
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean mutateTaskInFirestore(Context appCtx, String taskId, String actionId) {
        SharedPreferences sp = appCtx.getSharedPreferences(PREFS_BG_SYNC, Context.MODE_PRIVATE);
        String uid = sp.getString("uid", "");
        String collection = sp.getString("collection", "tasks");
        String projectId = sp.getString("projectId", "faiora-24f4a");
        if (uid == null || uid.isEmpty()) return false;

        String token = obtainValidIdToken(appCtx);
        if (token == null || token.isEmpty()) return false;

        String docUrl = "https://firestore.googleapis.com/v1/projects/" + projectId
            + "/databases/(default)/documents/" + collection + "/" + uid;

        JSONObject existingDoc = httpGetJson(docUrl, token);
        if (existingDoc == null) return false;
        JSONObject fields = existingDoc.optJSONObject("fields");
        if (fields == null) return false;
        JSONObject qtField = fields.optJSONObject("quickTasks");
        if (qtField == null) return false;

        try {
            boolean found = false;
            if (qtField.has("arrayValue")) {
                JSONArray values = qtField.getJSONObject("arrayValue").optJSONArray("values");
                if (values != null) {
                    for (int i = 0; i < values.length(); i++) {
                        JSONObject itemVal = values.optJSONObject(i);
                        if (itemVal == null || !itemVal.has("mapValue")) continue;
                        JSONObject f = itemVal.getJSONObject("mapValue").optJSONObject("fields");
                        if (f == null) continue;
                        String idStr = extractFsString(f.optJSONObject("id"));
                        if (taskId.equals(idStr)) {
                            applyActionToFsTaskFields(f, actionId);
                            found = true;
                            break;
                        }
                    }
                }
            } else if (qtField.has("mapValue")) {
                JSONObject mapFields = qtField.getJSONObject("mapValue").optJSONObject("fields");
                if (mapFields != null && mapFields.has(taskId)) {
                    JSONObject itemVal = mapFields.optJSONObject(taskId);
                    if (itemVal != null && itemVal.has("mapValue")) {
                        JSONObject f = itemVal.getJSONObject("mapValue").optJSONObject("fields");
                        if (f != null) {
                            applyActionToFsTaskFields(f, actionId);
                            found = true;
                        }
                    }
                }
            }
            if (!found) return false;

            JSONObject patchBody = new JSONObject();
            JSONObject patchFields = new JSONObject();
            patchFields.put("quickTasks", qtField);
            patchBody.put("fields", patchFields);
            return httpPatchJson(docUrl + "?updateMask.fieldPaths=quickTasks", token, patchBody.toString());
        } catch (Exception e) {
            return false;
        }
    }

    private static void applyActionToFsTaskFields(JSONObject f, String actionId) throws Exception {
        long now = System.currentTimeMillis();
        f.put("updatedAt", toFirestoreValue(now));
        if ("complete_task".equals(actionId)) {
            f.put("completed", toFirestoreValue(true));
            f.put("progress", toFirestoreValue(100));
            f.put("completedAt", toFirestoreValue(now));
            // Preserve existing progressHistory and prepend 100% completion entry
            JSONArray nextHist = new JSONArray();
            JSONObject doneEntry = new JSONObject();
            doneEntry.put("id", "log_" + now + "_bg");
            doneEntry.put("percentage", 100);
            doneEntry.put("note", "Completed");
            doneEntry.put("timestamp", now);
            nextHist.put(toFirestoreValue(doneEntry));
            JSONObject existingHist = f.optJSONObject("progressHistory");
            if (existingHist != null && existingHist.has("arrayValue")) {
                JSONArray oldArr = existingHist.getJSONObject("arrayValue").optJSONArray("values");
                if (oldArr != null) {
                    for (int i = 0; i < oldArr.length(); i++) {
                        nextHist.put(oldArr.get(i));
                    }
                }
            }
            JSONObject av = new JSONObject();
            av.put("values", nextHist);
            JSONObject histField = new JSONObject();
            histField.put("arrayValue", av);
            f.put("progressHistory", histField);
        } else if ("snooze_1h".equals(actionId)) {
            String curDate = extractFsString(f.optJSONObject("dueDate"));
            String curTime = extractFsString(f.optJSONObject("dueTime"));
            long baseMs = now;
            long parsed = parseDueTimestamp(curDate, curTime);
            if (parsed > baseMs) baseMs = parsed;
            long nextMs = baseMs + 60L * 60L * 1000L;
            Date d = new Date(nextMs);
            f.put("dueDate", toFirestoreValue(new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d)));
            f.put("dueTime", toFirestoreValue(new SimpleDateFormat("HH:mm", Locale.US).format(d)));
            f.put("dueTimestamp", toFirestoreValue(nextMs));
        } else if ("tomorrow".equals(actionId)) {
            Calendar cal = Calendar.getInstance();
            cal.add(Calendar.DAY_OF_YEAR, 1);
            String tmrw = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.getTime());
            long nextMs = parseDueTimestamp(tmrw, "10:00");
            f.put("dueDate", toFirestoreValue(tmrw));
            f.put("dueTime", toFirestoreValue("10:00"));
            f.put("dueTimestamp", toFirestoreValue(nextMs));
        }
    }

    private static String extractFsString(JSONObject val) {
        if (val == null) return "";
        return val.optString("stringValue", "");
    }

    private static JSONObject toFirestoreValue(Object obj) throws Exception {
        JSONObject out = new JSONObject();
        if (obj == null || obj == JSONObject.NULL) {
            out.put("nullValue", JSONObject.NULL);
        } else if (obj instanceof Boolean) {
            out.put("booleanValue", obj);
        } else if (obj instanceof Integer || obj instanceof Long) {
            out.put("integerValue", String.valueOf(obj));
        } else if (obj instanceof Double || obj instanceof Float) {
            out.put("doubleValue", ((Number) obj).doubleValue());
        } else if (obj instanceof String) {
            out.put("stringValue", obj);
        } else if (obj instanceof JSONArray) {
            JSONArray arr = (JSONArray) obj;
            JSONArray vals = new JSONArray();
            for (int i = 0; i < arr.length(); i++) {
                vals.put(toFirestoreValue(arr.get(i)));
            }
            JSONObject av = new JSONObject();
            av.put("values", vals);
            out.put("arrayValue", av);
        } else if (obj instanceof JSONObject) {
            JSONObject jo = (JSONObject) obj;
            JSONObject fsFields = new JSONObject();
            Iterator<String> keys = jo.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                fsFields.put(k, toFirestoreValue(jo.get(k)));
            }
            JSONObject mv = new JSONObject();
            mv.put("fields", fsFields);
            out.put("mapValue", mv);
        } else {
            out.put("stringValue", String.valueOf(obj));
        }
        return out;
    }

    private static JSONObject httpGetJson(String urlStr, String bearerToken) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("GET");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            if (conn.getResponseCode() >= 200 && conn.getResponseCode() < 300) {
                return new JSONObject(readAll(conn.getInputStream()));
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }

    private static boolean httpPatchJson(String urlStr, String bearerToken, String jsonBody) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setRequestMethod("POST");
            conn.setRequestProperty("X-HTTP-Method-Override", "PATCH");
            conn.setConnectTimeout(6000);
            conn.setReadTimeout(6000);
            conn.setDoOutput(true);
            conn.setRequestProperty("Authorization", "Bearer " + bearerToken);
            conn.setRequestProperty("Content-Type", "application/json; charset=UTF-8");
            try (OutputStream os = conn.getOutputStream()) {
                os.write(jsonBody.getBytes(StandardCharsets.UTF_8));
            }
            int code = conn.getResponseCode();
            return code >= 200 && code < 300;
        } catch (Exception e) {
            return false;
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String readAll(InputStream is) throws Exception {
        StringBuilder sb = new StringBuilder();
        try (BufferedReader br = new BufferedReader(new InputStreamReader(is, StandardCharsets.UTF_8))) {
            String line;
            while ((line = br.readLine()) != null) sb.append(line);
        }
        return sb.toString();
    }
}
