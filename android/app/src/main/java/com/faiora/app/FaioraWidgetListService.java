// (2026-07-13) RemoteViewsService for scrollable Upcoming, Schedule & PastDue widgets. Prev: static
package com.faiora.app;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Binder;
import android.view.View;
import android.widget.RemoteViews;
import android.widget.RemoteViewsService;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class FaioraWidgetListService extends RemoteViewsService {

    public static final String EXTRA_MODE = "faiora_widget_list_mode";
    public static final String MODE_UPCOMING = "upcoming";
    public static final String MODE_SCHEDULE = "schedule";
    public static final String MODE_PASTDUE = "pastdue";

    @Override
    public RemoteViewsFactory onGetViewFactory(Intent intent) {
        String mode = intent != null ? intent.getStringExtra(EXTRA_MODE) : MODE_UPCOMING;
        if (mode == null || mode.isEmpty()) mode = MODE_UPCOMING;
        return new FaioraListFactory(getApplicationContext(), mode);
    }

    private static final class RowItem {
        final boolean isHeader;
        final String title;
        final String timeText;
        final int accentColor;
        final int pillIndex;

        RowItem(boolean isHeader, String title, String timeText, int accentColor, int pillIndex) {
            this.isHeader = isHeader;
            this.title = title;
            this.timeText = timeText;
            this.accentColor = accentColor;
            this.pillIndex = pillIndex;
        }
    }

    private static final class FaioraListFactory implements RemoteViewsFactory {
        private final Context context;
        private final String mode;
        private final List<RowItem> rows = new ArrayList<>();
        private boolean lightBg = false;

        FaioraListFactory(Context context, String mode) {
            this.context = context;
            this.mode = mode;
        }

        @Override
        public void onCreate() {}

        @Override
        public void onDataSetChanged() {
            final long identity = Binder.clearCallingIdentity();
            try {
                rows.clear();
                int base = WidgetPrefs.resolveBaseColor(context, WidgetPrefs.getTheme(context), WidgetPrefs.getCustomColor(context));
                lightBg = WidgetPrefs.isColorLight(base);

                String yestStr = FaioraUpcomingWidgetProvider.getDateOffset(-1);
                String todayStr = FaioraUpcomingWidgetProvider.getDateOffset(0);
                String tmrwStr = FaioraUpcomingWidgetProvider.getDateOffset(1);
                String nowTime = new SimpleDateFormat("HH:mm", Locale.US).format(new Date());

                List<JSONObject> allTasks = FaioraUpcomingWidgetProvider.loadIncompleteTasks(context);

                if (MODE_PASTDUE.equals(mode)) {
                    List<JSONObject> overdue = new ArrayList<>();
                    for (JSONObject t : allTasks) {
                        String dd = t.optString("dueDate", "");
                        String dt = t.optString("dueTime", "");
                        if (dd.isEmpty()) continue;
                        if (dd.compareTo(todayStr) < 0 || (todayStr.equals(dd) && !dt.isEmpty() && dt.compareTo(nowTime) < 0)) {
                            overdue.add(t);
                        }
                    }
                    FaioraUpcomingWidgetProvider.sortByDateAndTime(overdue);
                    for (JSONObject t : overdue) {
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
                        rows.add(new RowItem(false, title, when, Color.parseColor("#EF4444"), 0));
                    }
                } else if (MODE_SCHEDULE.equals(mode)) {
                    List<JSONObject> upcoming = new ArrayList<>();
                    for (JSONObject t : allTasks) {
                        String dd = t.optString("dueDate", "");
                        if (!dd.isEmpty() && dd.compareTo(yestStr) >= 0) {
                            upcoming.add(t);
                        }
                    }
                    FaioraUpcomingWidgetProvider.sortByDateAndTime(upcoming);
                    for (int i = 0; i < upcoming.size(); i++) {
                        JSONObject t = upcoming.get(i);
                        String title = FaioraBackgroundTaskSync.formatTaskTitle(t.optString("text", "Task"));
                        String dd = t.optString("dueDate", "");
                        String dt = t.optString("dueTime", "");
                        String when = FaioraUpcomingWidgetProvider.formatShortTimeOrDate(dd, dt, todayStr, tmrwStr);
                        rows.add(new RowItem(false, title + " · " + when, "", 0, i % 4));
                    }
                } else {
                    List<JSONObject> upcoming = new ArrayList<>();
                    for (JSONObject t : allTasks) {
                        String dd = t.optString("dueDate", "");
                        if (!dd.isEmpty() && dd.compareTo(yestStr) >= 0) {
                            upcoming.add(t);
                        }
                    }
                    FaioraUpcomingWidgetProvider.sortByDateAndTime(upcoming);
                    Map<String, List<JSONObject>> groups = new LinkedHashMap<>();
                    for (JSONObject t : upcoming) {
                        String dd = t.optString("dueDate", "");
                        String header = FaioraUpcomingWidgetProvider.buildSectionHeaderLabel(dd, yestStr, todayStr, tmrwStr);
                        if (!groups.containsKey(header)) groups.put(header, new ArrayList<>());
                        groups.get(header).add(t);
                    }
                    for (Map.Entry<String, List<JSONObject>> entry : groups.entrySet()) {
                        rows.add(new RowItem(true, entry.getKey(), "", Color.parseColor("#F97316"), 0));
                        for (JSONObject t : entry.getValue()) {
                            String dd = t.optString("dueDate", "");
                            String title = FaioraBackgroundTaskSync.formatTaskTitle(t.optString("text", "Task"));
                            String timeStr = FaioraUpcomingWidgetProvider.formatTime12Hour(t.optString("dueTime", ""));
                            int barColor;
                            if (yestStr.equals(dd)) barColor = Color.parseColor("#F87171");
                            else if (todayStr.equals(dd)) barColor = Color.parseColor("#F97316");
                            else if (tmrwStr.equals(dd)) barColor = Color.parseColor("#FBBF24");
                            else barColor = Color.parseColor("#38BDF8");
                            rows.add(new RowItem(false, title, timeStr, barColor, 0));
                        }
                    }
                }
            } finally {
                Binder.restoreCallingIdentity(identity);
            }
        }

        @Override
        public void onDestroy() {
            rows.clear();
        }

        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public RemoteViews getViewAt(int position) {
            if (position < 0 || position >= rows.size()) return null;
            RowItem item = rows.get(position);
            Intent fillIn = new Intent();

            if (MODE_SCHEDULE.equals(mode)) {
                RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_item_schedule_pill);
                int[] pillBgs = new int[] {
                    R.drawable.bg_schedule_pill_0,
                    R.drawable.bg_schedule_pill_1,
                    R.drawable.bg_schedule_pill_2,
                    R.drawable.bg_schedule_pill_3
                };
                int[] pillTextColors = lightBg
                    ? new int[] { Color.parseColor("#C2410C"), Color.parseColor("#B45309"), Color.parseColor("#0369A1"), Color.parseColor("#6D28D9") }
                    : new int[] { Color.parseColor("#FB923C"), Color.parseColor("#FCD34D"), Color.parseColor("#7DD3FC"), Color.parseColor("#C4B5FD") };
                int idx = Math.max(0, Math.min(3, item.pillIndex));
                rv.setTextViewText(R.id.item_pill_text, item.title);
                rv.setTextColor(R.id.item_pill_text, pillTextColors[idx]);
                rv.setInt(R.id.item_pill_text, "setBackgroundResource", pillBgs[idx]);
                rv.setOnClickFillInIntent(R.id.widget_item_root, fillIn);
                return rv;
            }

            if (item.isHeader) {
                RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_item_section_header);
                rv.setTextViewText(R.id.item_section_title, item.title);
                rv.setOnClickFillInIntent(R.id.widget_item_root, fillIn);
                return rv;
            }

            RemoteViews rv = new RemoteViews(context.getPackageName(), R.layout.widget_item_task_row);
            rv.setInt(R.id.item_accent_bar, "setColorFilter", item.accentColor);
            rv.setTextViewText(R.id.item_task_title, item.title);
            if (MODE_PASTDUE.equals(mode)) {
                rv.setTextColor(R.id.item_task_title, lightBg ? Color.parseColor("#B91C1C") : Color.parseColor("#FCA5A5"));
                rv.setTextColor(R.id.item_task_time, Color.parseColor("#F87171"));
            } else {
                rv.setTextColor(R.id.item_task_title, lightBg ? Color.parseColor("#111827") : Color.parseColor("#FFF7ED"));
                rv.setTextColor(R.id.item_task_time, Color.argb(220, 249, 115, 22));
            }
            if (item.timeText == null || item.timeText.isEmpty()) {
                rv.setViewVisibility(R.id.item_task_time, View.GONE);
            } else {
                rv.setViewVisibility(R.id.item_task_time, View.VISIBLE);
                rv.setTextViewText(R.id.item_task_time, item.timeText);
            }
            rv.setOnClickFillInIntent(R.id.widget_item_root, fillIn);
            return rv;
        }

        @Override
        public RemoteViews getLoadingView() {
            return null;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public boolean hasStableIds() {
            return false;
        }
    }
}
