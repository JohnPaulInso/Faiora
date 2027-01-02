// (2026-07-13) Past Due Tasks card widget (2x1 to 4x2+, live Firestore sync). Prev: none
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

public class FaioraPastDueWidgetProvider extends AppWidgetProvider {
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

    public static void updatePastDueWidgets(Context context) {
        AppWidgetManager awm = AppWidgetManager.getInstance(context);
        if (awm == null) return;
        int[] ids = awm.getAppWidgetIds(new ComponentName(context, FaioraPastDueWidgetProvider.class));
        if (ids != null) {
            for (int id : ids) updateOne(context, awm, id, awm.getAppWidgetOptions(id));
        }
    }

    private static void updateOne(Context context, AppWidgetManager awm, int widgetId, Bundle options) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_faiora_pastdue);
        int minW = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 280) : 280;
        int minH = options != null ? options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 130) : 130;
        boolean isOneRow = minH < 92;

        int base = WidgetPrefs.resolveBaseColor(context, WidgetPrefs.getTheme(context), WidgetPrefs.getCustomColor(context));
        boolean lightBg = WidgetPrefs.isColorLight(base);
        int fgColor = WidgetPrefs.resolveForegroundColor(context);

        List<JSONObject> pastDue = loadPastDueTasks(context);

        views.setImageViewBitmap(
            R.id.widget_pastdue_bg,
            WidgetPrefs.renderPillBackground(context, Math.max(minW, 130), Math.max(minH, 54), !isOneRow)
        );
        String headerLabel = "PAST DUE (" + pastDue.size() + ")";
        views.setImageViewBitmap(
            R.id.widget_pastdue_title,
            WidgetPrefs.renderMontserratText(context, headerLabel, minW < 185 ? 10.5f : 11.5f, Color.parseColor("#F87171"), true)
        );
        views.setInt(R.id.widget_pastdue_add, "setColorFilter", fgColor);

        views.setImageViewBitmap(
            R.id.widget_pastdue_list_img,
            renderPastDueBitmap(context, pastDue, Math.max(minW - 28, 110), Math.max(minH - 42, 24), isOneRow, lightBg)
        );

        PendingIntent addPi = FaioraQuickAddWidgetProvider.buildOverlayIntent(context, widgetId * 100 + 91, null, false, false, false, false);
        views.setOnClickPendingIntent(R.id.widget_pastdue_add, addPi);

        Intent appIntent = new Intent(context, MainActivity.class);
        appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent appPi = PendingIntent.getActivity(context, widgetId * 100 + 92, appIntent, flags);
        views.setOnClickPendingIntent(R.id.widget_pastdue_root, appPi);
        views.setOnClickPendingIntent(R.id.widget_pastdue_list_img, appPi);

        awm.updateAppWidget(widgetId, views);
    }

    private static List<JSONObject> loadPastDueTasks(Context ctx) {
        List<JSONObject> all = FaioraUpcomingWidgetProvider.loadIncompleteTasks(ctx);
        String todayStr = FaioraUpcomingWidgetProvider.getDateOffset(0);
        String nowTime = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());

        List<JSONObject> overdue = new ArrayList<>();
        for (JSONObject t : all) {
            String dd = t.optString("dueDate", "");
            String dt = t.optString("dueTime", "");
            if (dd.isEmpty()) continue;
            if (dd.compareTo(todayStr) < 0) {
                overdue.add(t);
            } else if (todayStr.equals(dd) && !dt.isEmpty() && dt.compareTo(nowTime) < 0) {
                overdue.add(t);
            }
        }
        FaioraUpcomingWidgetProvider.sortByDateAndTime(overdue);
        return overdue;
    }

    private static Bitmap renderPastDueBitmap(Context ctx, List<JSONObject> tasks, int widthDp, int heightDp, boolean isOneRow, boolean lightBg) {
        int w = Math.max(dp(ctx, 110), dp(ctx, widthDp));
        int h = Math.max(dp(ctx, 24), dp(ctx, heightDp));
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        if (tasks.isEmpty()) {
            Paint ep = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            ep.setTypeface(WidgetPrefs.getMontserrat(ctx, false));
            ep.setTextSize(sp(ctx, 11f));
            ep.setColor(lightBg ? Color.parseColor("#6B7280") : Color.parseColor("#94A3B8"));
            canvas.drawText("All caught up — no past due tasks", 0, dp(ctx, 15), ep);
            return bmp;
        }

        String todayStr = FaioraUpcomingWidgetProvider.getDateOffset(0);
        String yestStr = FaioraUpcomingWidgetProvider.getDateOffset(-1);

        TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        titlePaint.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
        titlePaint.setTextSize(sp(ctx, 11f));
        titlePaint.setColor(lightBg ? Color.parseColor("#B91C1C") : Color.parseColor("#FCA5A5"));

        TextPaint timePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        timePaint.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
        timePaint.setTextSize(sp(ctx, 9.5f));
        timePaint.setColor(Color.parseColor("#F87171"));

        Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        barPaint.setColor(Color.parseColor("#EF4444"));

        int rowH = isOneRow ? Math.min(h, dp(ctx, 22)) : dp(ctx, 23);
        int maxRows = isOneRow ? 1 : Math.max(2, Math.min(8, h / rowH));

        for (int i = 0; i < Math.min(tasks.size(), maxRows); i++) {
            JSONObject t = tasks.get(i);
            String title = FaioraBackgroundTaskSync.formatTaskTitle(t.optString("text", "Task"));
            String dd = t.optString("dueDate", "");
            String dt = t.optString("dueTime", "");
            String t12 = FaioraUpcomingWidgetProvider.formatTime12Hour(dt);
            String when;
            if (todayStr.equals(dd)) {
                when = t12.isEmpty() ? "TODAY" : t12;
            } else if (yestStr.equals(dd)) {
                when = t12.isEmpty() ? "YEST" : ("YEST · " + t12);
            } else {
                String md = FaioraUpcomingWidgetProvider.formatShortMonthDay(dd);
                when = t12.isEmpty() ? md : (md + " · " + t12);
            }

            float top = i * rowH;
            float barTop = top + dp(ctx, 3);
            float barBot = top + rowH - dp(ctx, 4);
            canvas.drawRoundRect(new RectF(0, barTop, dp(ctx, 3), barBot), dp(ctx, 1.5f), dp(ctx, 1.5f), barPaint);

            Paint.FontMetrics tfm = titlePaint.getFontMetrics();
            float ty = (barTop + barBot - (tfm.ascent + tfm.descent)) / 2f;
            float whenW = timePaint.measureText(when) + dp(ctx, 8);
            float availW = Math.max(dp(ctx, 45), w - dp(ctx, 10) - whenW);
            CharSequence el = TextUtils.ellipsize(title, titlePaint, availW, TextUtils.TruncateAt.END);
            canvas.drawText(el, 0, el.length(), dp(ctx, 9), ty, titlePaint);
            canvas.drawText(when, w - timePaint.measureText(when), ty, timePaint);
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
