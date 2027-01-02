// (2026-07-13) Upcoming Tasks card with Pic 5 section headers, 3:50 PM format & live sync. Prev: 3:50p
package com.faiora.app;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.os.Build;
import android.os.Bundle;
import android.text.TextPaint;
import android.text.TextUtils;
import android.util.TypedValue;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class FaioraUpcomingWidgetProvider extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
        FaioraBackgroundTaskSync.refreshWidgetCacheFromFirestore(context, false);
        for (int id : appWidgetIds) {
            updateOne(context, appWidgetManager, id, appWidgetManager.getAppWidgetOptions(id));
        }
    }

    @Override
    public void onAppWidgetOptionsChanged(Context context, AppWidgetManager appWidgetManager, int appWidgetId, Bundle newOptions) {
        updateOne(context, appWidgetManager, appWidgetId, newOptions);
    }

    public static void updateUpcomingWidgets(Context context) {
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;
        int[] ids = awm.getAppWidgetIds(new ComponentName(context, FaioraUpcomingWidgetProvider.class));
        if (ids != null) {
            for (int id : ids) updateOne(context, awm, id, awm.getAppWidgetOptions(id));
        }
    }

    private static void updateOne(Context context, AppWidgetManager awm, int widgetId, Bundle options) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_upcoming);
        int minW = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280) : 280;
        int minH = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130) : 130;
        boolean isOneRow = minH < 92;

        int base = WidgetPrefs.resolveBaseColor(context, WidgetPrefs.getTheme(context), WidgetPrefs.getCustomColor(context));
        boolean lightBg = WidgetPrefs.isColorLight(base);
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

        views.setImageViewBitmap(
            R.id.widget_upcoming_list_img,
            renderTaskListBitmap(context, Math.max(minW - 28, 110), Math.max(minH - 44, 24), isOneRow, lightBg)
        );

        PendingIntent addPi = FaioraQuickAddWidgetProvider.buildOverlayIntent(context, widgetId * 100 + 71, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_upcoming_add, addPi);

        Intent appIntent = new Intent(context, MainActivity.class);
        appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent appPi = PendingIntent.getActivity(context, widgetId * 100 + 72, appIntent, flags);
        views.setOnClickPendingIntent(R.id.widget_upcoming_root, appPi);
        views.setOnClickPendingIntent(R.id.widget_upcoming_list_img, appPi);

        awm.updateAppWidget(widgetId, views);
    }

    private static Bitmap renderTaskListBitmap(Context ctx, int widthDp, int heightDp, boolean isOneRow, boolean lightBg) {
        int w = Math.max(dp(ctx, 110), dp(ctx, widthDp));
        int h = Math.max(dp(ctx, 24), dp(ctx, heightDp));
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        String todayStr = getDateOffset(0);
        String yestStr = getDateOffset(-1);
        String tmrwStr = getDateOffset(1);

        List<JSONObject> allTasks = loadIncompleteTasks(ctx);
        // Filter to Yesterday, Today, Tomorrow, and Upcoming (exclude older than yesterday)
        List<JSONObject> upcomingTasks = new ArrayList<>();
        for (JSONObject t : allTasks) {
            String dd = t.optString("dueDate", "");
            if (dd.isEmpty()) continue;
            if (dd.compareTo(yestStr) >= 0) {
                upcomingTasks.add(t);
            }
        }
        sortByDateAndTime(upcomingTasks);

        if (upcomingTasks.isEmpty()) {
            Paint ep = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            ep.setTypeface(WidgetPrefs.getMontserrat(ctx, false));
            ep.setTextSize(sp(ctx, 11f));
            ep.setColor(lightBg ? Color.parseColor("#6B7280") : Color.parseColor("#94A3B8"));
            canvas.drawText("No upcoming tasks — tap + to add", 0, dp(ctx, 15), ep);
            return bmp;
        }

        // Compact 1-row mode (2x1, 3x1, 4x1): show next task + time on a single crisp line
        if (isOneRow) {
            JSONObject first = upcomingTasks.get(0);
            String title = FaioraBackgroundTaskSync.formatTaskTitle(first.optString("text", "Task"));
            String timeStr = formatTime12Hour(first.optString("dueTime", ""));
            String dd = first.optString("dueDate", "");
            String prefix = todayStr.equals(dd) ? "TODAY" : (tmrwStr.equals(dd) ? "TOMM" : (yestStr.equals(dd) ? "YEST" : formatShortMonthDay(dd)));
            String badge = timeStr.isEmpty() ? prefix : (prefix + " · " + timeStr);

            TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            tp.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
            tp.setTextSize(sp(ctx, 11f));
            tp.setColor(lightBg ? Color.parseColor("#111827") : Color.parseColor("#FFF7ED"));

            TextPaint bp = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            bp.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
            bp.setTextSize(sp(ctx, 9.5f));
            bp.setColor(Color.parseColor("#F97316"));

            float badgeW = bp.measureText(badge);
            float avail = Math.max(dp(ctx, 40), w - badgeW - dp(ctx, 12));
            CharSequence el = TextUtils.ellipsize(title, tp, avail, TextUtils.TruncateAt.END);
            Paint.FontMetrics fm = tp.getFontMetrics();
            float cy = (h - (fm.ascent + fm.descent)) / 2f;
            canvas.drawText(el, 0, el.length(), 0, cy, tp);
            canvas.drawText(badge, w - badgeW, cy, bp);
            return bmp;
        }

        // Group tasks into Pic 5 sections: YESTERDAY, TODAY, TOMORROW, future dates
        Map<String, List<JSONObject>> groups = new LinkedHashMap<>();
        for (JSONObject t : upcomingTasks) {
            String dd = t.optString("dueDate", "");
            String header = buildSectionHeaderLabel(dd, yestStr, todayStr, tmrwStr);
            if (!groups.containsKey(header)) groups.put(header, new ArrayList<>());
            groups.get(header).add(t);
        }

        Paint secPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        secPaint.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
        secPaint.setTextSize(sp(ctx, 9.5f));
        secPaint.setColor(Color.parseColor("#F97316"));

        Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        linePaint.setColor(lightBg ? Color.argb(30, 0, 0, 0) : Color.argb(24, 255, 255, 255));
        linePaint.setStrokeWidth(dp(ctx, 1));

        TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        titlePaint.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
        titlePaint.setTextSize(sp(ctx, 11f));
        titlePaint.setColor(lightBg ? Color.parseColor("#111827") : Color.parseColor("#FFF7ED"));

        TextPaint timePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        timePaint.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
        timePaint.setTextSize(sp(ctx, 9.5f));
        timePaint.setColor(Color.argb(200, 249, 115, 22));

        Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        float y = dp(ctx, 2);
        int headerH = dp(ctx, 16);
        int rowH = dp(ctx, 21);

        for (Map.Entry<String, List<JSONObject>> entry : groups.entrySet()) {
            if (y + headerH + rowH > h + dp(ctx, 2)) break;

            String secLabel = entry.getKey();
            List<JSONObject> items = entry.getValue();

            // Draw Pic 5 style uppercase section header + subtle divider line
            Paint.FontMetrics sfm = secPaint.getFontMetrics();
            float sy = y + (headerH - (sfm.ascent + sfm.descent)) / 2f;
            canvas.drawText(secLabel, 0, sy, secPaint);
            float labelW = secPaint.measureText(secLabel);
            if (labelW + dp(ctx, 14) < w) {
                float lineY = y + headerH / 2f;
                canvas.drawLine(labelW + dp(ctx, 8), lineY, w, lineY, linePaint);
            }
            y += headerH + dp(ctx, 2);

            boolean isYest = secLabel.startsWith("YESTERDAY");
            boolean isToday = secLabel.startsWith("TODAY");
            boolean isTomm = secLabel.startsWith("TOMORROW");
            barPaint.setColor(isYest ? Color.parseColor("#F87171") : (isToday ? Color.parseColor("#F97316") : (isTomm ? Color.parseColor("#FBBF24") : Color.parseColor("#38BDF8"))));

            for (JSONObject t : items) {
                if (y + rowH > h + dp(ctx, 2)) break;
                String title = FaioraBackgroundTaskSync.formatTaskTitle(t.optString("text", "Task"));
                String timeLabel = formatTime12Hour(t.optString("dueTime", ""));

                float barTop = y + dp(ctx, 3);
                float barBot = y + dp(ctx, 16);
                canvas.drawRoundRect(new RectF(0, barTop, dp(ctx, 3), barBot), dp(ctx, 1.5f), dp(ctx, 1.5f), barPaint);

                Paint.FontMetrics tfm = titlePaint.getFontMetrics();
                float ty = (barTop + barBot - (tfm.ascent + tfm.descent)) / 2f;
                float timeW = timeLabel.isEmpty() ? 0f : (timePaint.measureText(timeLabel) + dp(ctx, 8));
                float availW = Math.max(dp(ctx, 50), w - dp(ctx, 10) - timeW);
                CharSequence el = TextUtils.ellipsize(title, titlePaint, availW, TextUtils.TruncateAt.END);
                canvas.drawText(el, 0, el.length(), dp(ctx, 9), ty, titlePaint);

                if (!timeLabel.isEmpty()) {
                    canvas.drawText(timeLabel, w - timePaint.measureText(timeLabel), ty, timePaint);
                }
                y += rowH;
            }
            y += dp(ctx, 4);
        }
        return bmp;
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

    // (2026-07-13) Format section header identical to Pic 5: TODAY (JAN 2 - SAT). Prev: Sat, Jan 2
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

    // (2026-07-13) Format time as "3:50 PM" with space before AM/PM. Prev: "3:50p"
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

    private static int dp(Context ctx, float v) {
        return WidgetPrefs.dpToPx(ctx, v);
    }

    private static float sp(Context ctx, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, ctx.getResources().getDisplayMetrics());
    }
}
