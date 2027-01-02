// (2026-07-13) Task Schedule card with TODAY (DATE), 3:50 PM format & 2x1..4x2 resize. Prev: 3:50p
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

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FaioraScheduleWidgetProvider extends AppWidgetProvider {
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

    public static void updateScheduleWidgets(Context context) {
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;
        int[] ids = awm.getAppWidgetIds(new ComponentName(context, FaioraScheduleWidgetProvider.class));
        if (ids != null) {
            for (int id : ids) updateOne(context, awm, id, awm.getAppWidgetOptions(id));
        }
    }

    private static void updateOne(Context context, AppWidgetManager awm, int widgetId, Bundle options) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_schedule);
        int minW = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160) : 160;
        int minH = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 140) : 140;
        boolean isOneRow = minH < 92;

        int base = WidgetPrefs.resolveBaseColor(context, WidgetPrefs.getTheme(context), WidgetPrefs.getCustomColor(context));
        boolean lightBg = WidgetPrefs.isColorLight(base);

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

        views.setImageViewBitmap(
            R.id.widget_schedule_pills_img,
            renderPillsBitmap(context, Math.max(minW - 24, 110), Math.max(minH - 42, 24), isOneRow, lightBg)
        );

        PendingIntent addPi = FaioraQuickAddWidgetProvider.buildOverlayIntent(context, widgetId * 100 + 81, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_schedule_add, addPi);

        Intent appIntent = new Intent(context, MainActivity.class);
        appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent appPi = PendingIntent.getActivity(context, widgetId * 100 + 82, appIntent, flags);
        views.setOnClickPendingIntent(R.id.widget_schedule_root, appPi);
        views.setOnClickPendingIntent(R.id.widget_schedule_pills_img, appPi);

        awm.updateAppWidget(widgetId, views);
    }

    private static Bitmap renderPillsBitmap(Context ctx, int widthDp, int heightDp, boolean isOneRow, boolean lightBg) {
        int w = Math.max(dp(ctx, 110), dp(ctx, widthDp));
        int h = Math.max(dp(ctx, 24), dp(ctx, heightDp));
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        String yestStr = FaioraUpcomingWidgetProvider.getDateOffset(-1);
        String todayStr = FaioraUpcomingWidgetProvider.getDateOffset(0);
        String tmrwStr = FaioraUpcomingWidgetProvider.getDateOffset(1);

        List<JSONObject> allTasks = FaioraUpcomingWidgetProvider.loadIncompleteTasks(ctx);
        List<JSONObject> tasks = new ArrayList<>();
        for (JSONObject t : allTasks) {
            String dd = t.optString("dueDate", "");
            if (!dd.isEmpty() && dd.compareTo(yestStr) >= 0) {
                tasks.add(t);
            }
        }
        FaioraUpcomingWidgetProvider.sortByDateAndTime(tasks);

        if (tasks.isEmpty()) {
            Paint ep = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            ep.setTypeface(WidgetPrefs.getMontserrat(ctx, false));
            ep.setTextSize(sp(ctx, 10.5f));
            ep.setColor(lightBg ? Color.parseColor("#6B7280") : Color.parseColor("#94A3B8"));
            canvas.drawText("Tap + to schedule", 0, dp(ctx, 15), ep);
            return bmp;
        }

        int[] pillBgColors = new int[] {
            Color.argb(65, 249, 115, 22),
            Color.argb(55, 251, 191, 36),
            Color.argb(50, 56, 189, 248),
            Color.argb(50, 167, 139, 250)
        };
        int[] pillTextColors = new int[] {
            Color.parseColor("#FB923C"),
            Color.parseColor("#FCD34D"),
            Color.parseColor("#7DD3FC"),
            Color.parseColor("#C4B5FD")
        };
        if (lightBg) {
            pillTextColors = new int[] {
                Color.parseColor("#C2410C"),
                Color.parseColor("#B45309"),
                Color.parseColor("#0369A1"),
                Color.parseColor("#6D28D9")
            };
        }

        int pillH = isOneRow ? Math.min(h, dp(ctx, 22)) : dp(ctx, 26);
        int gap = dp(ctx, 5);
        int maxPills = isOneRow ? 1 : Math.max(2, Math.min(6, h / (pillH + gap)));

        Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        tp.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
        tp.setTextSize(sp(ctx, 10f));

        for (int i = 0; i < Math.min(tasks.size(), maxPills); i++) {
            JSONObject t = tasks.get(i);
            String title = FaioraBackgroundTaskSync.formatTaskTitle(t.optString("text", "Task"));
            String dd = t.optString("dueDate", "");
            String dt = t.optString("dueTime", "");
            String when = FaioraUpcomingWidgetProvider.formatShortTimeOrDate(dd, dt, todayStr, tmrwStr);
            String line = title + " · " + when;

            float top = i * (pillH + gap);
            RectF r = new RectF(0, top, w, top + pillH);
            bgPaint.setColor(pillBgColors[i % pillBgColors.length]);
            canvas.drawRoundRect(r, dp(ctx, 10), dp(ctx, 10), bgPaint);

            tp.setColor(pillTextColors[i % pillTextColors.length]);
            Paint.FontMetrics fm = tp.getFontMetrics();
            float ty = top + (pillH - (fm.ascent + fm.descent)) / 2f;
            float availW = Math.max(dp(ctx, 40), w - dp(ctx, 16));
            CharSequence el = TextUtils.ellipsize(line, tp, availW, TextUtils.TruncateAt.END);
            canvas.drawText(el, 0, el.length(), dp(ctx, 8), ty, tp);
        }
        return bmp;
    }

    private static int dp(Context ctx, float v) {
        return WidgetPrefs.dpToPx(ctx, v);
    }

    private static float sp(Context ctx, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, ctx.getResources().getDisplayMetrics());
    }
}
