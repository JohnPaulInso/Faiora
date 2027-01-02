// (2026-07-13) 4x2 Upcoming Tasks Card widget (Pic 4 style). Prev: none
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
import android.text.TextUtils;
import android.text.TextPaint;
import android.util.TypedValue;
import android.widget.RemoteViews;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class FaioraUpcomingWidgetProvider extends AppWidgetProvider {
    @Override
    public void onUpdate(Context context, AppWidgetManager appWidgetManager, int[] appWidgetIds) {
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

        int base = WidgetPrefs.resolveBaseColor(context, WidgetPrefs.getTheme(context), WidgetPrefs.getCustomColor(context));
        boolean lightBg = WidgetPrefs.isColorLight(base);
        int fgColor = WidgetPrefs.resolveForegroundColor(context);

        views.setImageViewBitmap(
            R.id.widget_upcoming_bg,
            WidgetPrefs.renderPillBackground(context, Math.max(minW, 240), Math.max(minH, 120), true)
        );
        views.setImageViewBitmap(
            R.id.widget_upcoming_title,
            WidgetPrefs.renderMontserratText(context, "Upcoming tasks", 13f, fgColor, true)
        );
        views.setInt(R.id.widget_upcoming_add, "setColorFilter", fgColor);

        views.setImageViewBitmap(
            R.id.widget_upcoming_list_img,
            renderTaskListBitmap(context, Math.max(minW - 28, 210), Math.max(minH - 48, 72), lightBg)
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

    private static Bitmap renderTaskListBitmap(Context ctx, int widthDp, int heightDp, boolean lightBg) {
        int w = Math.max(WidgetPrefs.dpToPx(ctx, 200), WidgetPrefs.dpToPx(ctx, widthDp));
        int h = Math.max(WidgetPrefs.dpToPx(ctx, 68), WidgetPrefs.dpToPx(ctx, heightDp));
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        List<JSONObject> tasks = loadIncompleteTasks(ctx);
        String todayStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        Calendar tm = Calendar.getInstance();
        tm.add(Calendar.DAY_OF_YEAR, 1);
        String tmrwStr = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(tm.getTime());

        String dateHeader = new SimpleDateFormat("EEE, MMM d", Locale.US).format(new Date());
        Paint datePaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        datePaint.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
        datePaint.setTextSize(sp(ctx, 10.5f));
        datePaint.setColor(Color.parseColor("#F97316"));
        Paint.FontMetrics dfm = datePaint.getFontMetrics();
        float y = -dfm.ascent + dp(ctx, 1);
        canvas.drawText(dateHeader, 0, y, datePaint);
        y += dfm.descent + dp(ctx, 6);

        if (tasks.isEmpty()) {
            Paint emptyPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
            emptyPaint.setTypeface(WidgetPrefs.getMontserrat(ctx, false));
            emptyPaint.setTextSize(sp(ctx, 11.5f));
            emptyPaint.setColor(lightBg ? Color.parseColor("#6B7280") : Color.parseColor("#94A3B8"));
            canvas.drawText("No upcoming tasks — tap + to add", 0, y + dp(ctx, 14), emptyPaint);
            return bmp;
        }

        TextPaint timePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        timePaint.setTypeface(WidgetPrefs.getMontserrat(ctx, false));
        timePaint.setTextSize(sp(ctx, 10.5f));
        timePaint.setColor(lightBg ? Color.parseColor("#6B7280") : Color.parseColor("#94A3B8"));

        TextPaint titlePaint = new TextPaint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        titlePaint.setTypeface(WidgetPrefs.getMontserrat(ctx, true));
        titlePaint.setTextSize(sp(ctx, 11.5f));
        titlePaint.setColor(lightBg ? Color.parseColor("#111827") : Color.parseColor("#FFF7ED"));

        Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        int timeColW = dp(ctx, 52);
        int rowH = dp(ctx, 22);
        int maxRows = Math.max(2, Math.min(4, (h - Math.round(y)) / rowH));

        int[] barColors = new int[] {
            Color.parseColor("#F97316"),
            Color.parseColor("#FBBF24"),
            Color.parseColor("#38BDF8"),
            Color.parseColor("#A78BFA")
        };

        for (int i = 0; i < Math.min(tasks.size(), maxRows); i++) {
            JSONObject t = tasks.get(i);
            String title = FaioraBackgroundTaskSync.formatTaskTitle(t.optString("text", "Task"));
            String dd = t.optString("dueDate", "");
            String dt = t.optString("dueTime", "");
            String timeLabel = formatShortTimeOrDate(dd, dt, todayStr, tmrwStr);

            float rowTop = y + (i * rowH);
            float barTop = rowTop + dp(ctx, 2);
            float barBottom = rowTop + dp(ctx, 16);

            barPaint.setColor(todayStr.equals(dd) ? barColors[0] : (tmrwStr.equals(dd) ? barColors[1] : barColors[i % barColors.length]));
            canvas.drawRoundRect(new RectF(timeColW, barTop, timeColW + dp(ctx, 3), barBottom), dp(ctx, 1.5f), dp(ctx, 1.5f), barPaint);

            Paint.FontMetrics tfm = titlePaint.getFontMetrics();
            float textY = (barTop + barBottom - (tfm.ascent + tfm.descent)) / 2f;
            canvas.drawText(timeLabel, 0, textY, timePaint);

            float availW = Math.max(dp(ctx, 60), w - timeColW - dp(ctx, 12));
            CharSequence ellipsized = TextUtils.ellipsize(title, titlePaint, availW, TextUtils.TruncateAt.END);
            canvas.drawText(ellipsized, 0, ellipsized.length(), timeColW + dp(ctx, 9), textY, titlePaint);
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

    public static String formatShortTimeOrDate(String dd, String dt, String todayStr, String tmrwStr) {
        if ((dd == null || dd.isEmpty()) && (dt == null || dt.isEmpty())) return "Anytime";
        if (todayStr.equals(dd) || dd == null || dd.isEmpty()) {
            if (dt != null && !dt.isEmpty()) {
                try {
                    Date parsed = new SimpleDateFormat("HH:mm", Locale.US).parse(dt);
                    if (parsed != null) return new SimpleDateFormat("h:mm a", Locale.US).format(parsed).replace(" AM", "a").replace(" PM", "p");
                } catch (Exception ignored) {}
            }
            return "Today";
        }
        if (tmrwStr.equals(dd)) return "Tomm";
        try {
            Date parsed = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dd);
            if (parsed != null) return new SimpleDateFormat("MMM d", Locale.US).format(parsed);
        } catch (Exception ignored) {}
        return dd;
    }

    private static int dp(Context ctx, float v) {
        return WidgetPrefs.dpToPx(ctx, v);
    }

    private static float sp(Context ctx, float v) {
        return TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v, ctx.getResources().getDisplayMetrics());
    }
}
