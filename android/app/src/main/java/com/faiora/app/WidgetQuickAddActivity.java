// (2026-07-13) Instant floating Faiora Quick-Add homescreen overlay. Prev: none
package com.faiora.app;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class WidgetQuickAddActivity extends AppCompatActivity {
    private static final int REQ_VOICE = 4091;

    private EditText taskInput;
    private TextView scheduleBadge;
    private LinearLayout remindersRow;
    private LinearLayout sectionsRow;
    private LinearLayout categoriesRow;

    private String selectedDueDate = "";
    private String selectedDueTime = "";
    private String activePreset = "later";
    private boolean rem24h = false;
    private boolean rem1h = true;
    private boolean remDue = true;
    private boolean isPinned = false;
    private String selectedSectionId = "";
    private final List<String> selectedCategories = new ArrayList<>();

    private TextView chipPrio, chipLater, chipTomm, chipMon, chipCustom, chipClear;
    private TextView chipRem24, chipRem1, chipRemDue;
    private TextView chipPin, chipRemToggle, chipMetaToggle;
    private LinearLayout extraMetaWrap;

    private Typeface montReg;
    private Typeface montBold;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        overridePendingTransition(0, 0);

        getWindow().setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE |
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        );

        montReg = WidgetPrefs.getMontserrat(this, false);
        montBold = WidgetPrefs.getMontserrat(this, true);

        // Initialize defaults from intent extras
        Intent in = getIntent();
        String preset = in != null ? in.getStringExtra(FaioraQuickAddWidgetProvider.EXTRA_PRESET) : null;
        isPinned = in != null && in.getBooleanExtra(FaioraQuickAddWidgetProvider.EXTRA_PIN_DEFAULT, false);
        boolean autoVoice = in != null && in.getBooleanExtra(FaioraQuickAddWidgetProvider.EXTRA_AUTO_VOICE, false);
        boolean focusSchedule = in != null && in.getBooleanExtra(FaioraQuickAddWidgetProvider.EXTRA_FOCUS_SCHEDULE, false);
        boolean focusReminders = in != null && in.getBooleanExtra(FaioraQuickAddWidgetProvider.EXTRA_FOCUS_REMINDERS, false);

        if (isPinned) {
            activePreset = "none";
            selectedDueDate = "";
            selectedDueTime = "";
        } else if ("prio".equals(preset)) {
            applyPresetPrio();
        } else if ("tomorrow".equals(preset)) {
            applyPresetTomorrow();
        } else {
            applyPresetLater();
        }

        buildUi(focusSchedule, focusReminders);

        taskInput.requestFocus();
        taskInput.postDelayed(() -> {
            InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(taskInput, InputMethodManager.SHOW_IMPLICIT);
            if (autoVoice) startVoiceCapture();
            if (focusSchedule) openDatePicker();
        }, 60);
    }

    private void buildUi(boolean focusSchedule, boolean focusReminders) {
        FrameLayout root = new FrameLayout(this);
        root.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        root.setOnClickListener(v -> finishQuick());

        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        cLp.gravity = Gravity.TOP;
        cLp.topMargin = dp(48);
        cLp.leftMargin = dp(12);
        cLp.rightMargin = dp(12);
        container.setLayoutParams(cLp);
        container.setOnClickListener(v -> {}); // absorb touches inside card

        // 1. Google/Chrome-style top pill bar with Faiora logo + Montserrat input
        LinearLayout pillCard = new LinearLayout(this);
        pillCard.setOrientation(LinearLayout.HORIZONTAL);
        pillCard.setGravity(Gravity.CENTER_VERTICAL);
        pillCard.setPadding(dp(14), dp(8), dp(8), dp(8));
        GradientDrawable pillBg = new GradientDrawable();
        pillBg.setColor(Color.parseColor("#1D1B1A"));
        pillBg.setCornerRadius(dp(28));
        pillBg.setStroke(dp(1), Color.parseColor("#55F97316"));
        pillCard.setBackground(pillBg);
        pillCard.setElevation(dp(12));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_faiora_widget_logo);
        LinearLayout.LayoutParams logoLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        logo.setLayoutParams(logoLp);
        logo.setOnClickListener(v -> {
            Intent appIntent = new Intent(this, MainActivity.class);
            appIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(appIntent);
            finishQuick();
        });
        pillCard.addView(logo);

        taskInput = new EditText(this);
        LinearLayout.LayoutParams inLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        inLp.leftMargin = dp(10);
        inLp.rightMargin = dp(6);
        taskInput.setLayoutParams(inLp);
        taskInput.setBackground(null);
        taskInput.setHint("Add a task...");
        taskInput.setHintTextColor(Color.parseColor("#8A8A94"));
        taskInput.setTextColor(Color.parseColor("#FFF7ED"));
        taskInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f);
        taskInput.setTypeface(montReg);
        taskInput.setSingleLine(true);
        taskInput.setImeOptions(EditorInfo.IME_ACTION_SEND);
        taskInput.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        taskInput.setOnEditorActionListener((tv, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND || actionId == EditorInfo.IME_ACTION_DONE ||
                (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER && event.getAction() == KeyEvent.ACTION_DOWN)) {
                submitTask();
                return true;
            }
            return false;
        });
        pillCard.addView(taskInput);

        ImageView micBtn = new ImageView(this);
        micBtn.setImageResource(R.drawable.ic_widget_mic);
        micBtn.setColorFilter(Color.parseColor("#D4D4D8"));
        micBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
        micBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(36), dp(36)));
        micBtn.setOnClickListener(v -> startVoiceCapture());
        pillCard.addView(micBtn);

        ImageView sendBtn = new ImageView(this);
        sendBtn.setImageResource(R.drawable.ic_widget_send);
        sendBtn.setColorFilter(Color.WHITE);
        sendBtn.setPadding(dp(9), dp(9), dp(7), dp(9));
        GradientDrawable sendBg = new GradientDrawable();
        sendBg.setShape(GradientDrawable.OVAL);
        sendBg.setColor(Color.parseColor("#F97316"));
        sendBtn.setBackground(sendBg);
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(dp(38), dp(38));
        sendLp.leftMargin = dp(4);
        sendBtn.setLayoutParams(sendLp);
        sendBtn.setOnClickListener(v -> submitTask());
        pillCard.addView(sendBtn);

        container.addView(pillCard);

        // 2. Compact obsidian control drawer directly beneath the pill (deadlines, reminders, pin, section, categories)
        LinearLayout drawer = new LinearLayout(this);
        drawer.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams dLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dLp.topMargin = dp(8);
        drawer.setLayoutParams(dLp);
        drawer.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable drawerBg = new GradientDrawable();
        drawerBg.setColor(Color.parseColor("#F2141211"));
        drawerBg.setCornerRadius(dp(20));
        drawerBg.setStroke(dp(1), Color.parseColor("#24FFFFFF"));
        drawer.setBackground(drawerBg);
        drawer.setElevation(dp(8));

        // Top info line: current schedule summary + customize gear icon
        LinearLayout statusLine = new LinearLayout(this);
        statusLine.setOrientation(LinearLayout.HORIZONTAL);
        statusLine.setGravity(Gravity.CENTER_VERTICAL);
        statusLine.setPadding(dp(2), 0, dp(2), dp(8));

        scheduleBadge = new TextView(this);
        scheduleBadge.setTypeface(montBold);
        scheduleBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        scheduleBadge.setTextColor(Color.parseColor("#F97316"));
        scheduleBadge.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        statusLine.addView(scheduleBadge);

        ImageView configBtn = new ImageView(this);
        configBtn.setImageResource(R.drawable.ic_widget_tune);
        configBtn.setColorFilter(Color.parseColor("#9CA3AF"));
        configBtn.setPadding(dp(4), dp(4), dp(4), dp(4));
        configBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
        configBtn.setOnClickListener(v -> {
            Intent cfg = new Intent(this, WidgetConfigActivity.class);
            startActivity(cfg);
            finishQuick();
        });
        statusLine.addView(configBtn);
        drawer.addView(statusLine);

        // Schedule Presets Scroll Row
        HorizontalScrollView schedScroll = new HorizontalScrollView(this);
        schedScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout schedRow = new LinearLayout(this);
        schedRow.setOrientation(LinearLayout.HORIZONTAL);
        chipPrio = makeChip("PRIO", v -> { isPinned = false; applyPresetPrio(); refreshChips(); });
        chipLater = makeChip("LATER", v -> { isPinned = false; applyPresetLater(); refreshChips(); });
        chipTomm = makeChip("TOMM", v -> { isPinned = false; applyPresetTomorrow(); refreshChips(); });
        chipMon = makeChip("MON", v -> { isPinned = false; applyPresetMonday(); refreshChips(); });
        chipCustom = makeChip("DATE & TIME", v -> openDatePicker());
        chipClear = makeChip("CLEAR", v -> {
            activePreset = "none";
            selectedDueDate = "";
            selectedDueTime = "";
            refreshChips();
        });
        schedRow.addView(chipPrio);
        schedRow.addView(chipLater);
        schedRow.addView(chipTomm);
        schedRow.addView(chipMon);
        schedRow.addView(chipCustom);
        schedRow.addView(chipClear);
        schedScroll.addView(schedRow);
        drawer.addView(schedScroll);

        // Quick Toggles Row: Reminders, Pin, Sections & Categories
        LinearLayout toggleRow = new LinearLayout(this);
        toggleRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        trLp.topMargin = dp(8);
        toggleRow.setLayoutParams(trLp);

        chipPin = makeChip("PINNED", v -> {
            isPinned = !isPinned;
            if (isPinned) {
                selectedSectionId = "";
            }
            refreshChips();
        });
        chipRemToggle = makeChip("REMINDERS", v -> {
            remindersRow.setVisibility(remindersRow.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            refreshChips();
        });
        chipMetaToggle = makeChip("SECTION / TAGS", v -> {
            extraMetaWrap.setVisibility(extraMetaWrap.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            refreshChips();
        });
        toggleRow.addView(chipPin);
        toggleRow.addView(chipRemToggle);
        toggleRow.addView(chipMetaToggle);
        drawer.addView(toggleRow);

        // Reminders row (24h, 1h, Due Now)
        remindersRow = new LinearLayout(this);
        remindersRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rrLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        rrLp.topMargin = dp(8);
        remindersRow.setLayoutParams(rrLp);
        remindersRow.setVisibility(focusReminders ? View.VISIBLE : View.GONE);

        chipRem24 = makeChip("24H BEFORE", v -> { rem24h = !rem24h; refreshChips(); });
        chipRem1 = makeChip("1H BEFORE", v -> { rem1h = !rem1h; refreshChips(); });
        chipRemDue = makeChip("DUE NOW", v -> { remDue = !remDue; refreshChips(); });
        remindersRow.addView(chipRem24);
        remindersRow.addView(chipRem1);
        remindersRow.addView(chipRemDue);
        drawer.addView(remindersRow);

        // Expandable Custom Sections + Categories selector
        extraMetaWrap = new LinearLayout(this);
        extraMetaWrap.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams emLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        emLp.topMargin = dp(8);
        extraMetaWrap.setLayoutParams(emLp);
        extraMetaWrap.setVisibility(View.GONE);

        buildSectionsRow();
        buildCategoriesRow();
        drawer.addView(extraMetaWrap);

        container.addView(drawer);
        root.addView(container);
        setContentView(root);
        refreshChips();
    }

    private void buildSectionsRow() {
        try {
            JSONArray secs = new JSONArray(FaioraBackgroundTaskSync.getCustomSectionsJson(this));
            if (secs.length() == 0) return;
            TextView lbl = new TextView(this);
            lbl.setText("SECTION (BELOW PINNED)");
            lbl.setTypeface(montBold);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
            lbl.setTextColor(Color.parseColor("#88FFF7ED"));
            lbl.setPadding(dp(2), 0, 0, dp(4));
            extraMetaWrap.addView(lbl);

            HorizontalScrollView sv = new HorizontalScrollView(this);
            sv.setHorizontalScrollBarEnabled(false);
            sectionsRow = new LinearLayout(this);
            sectionsRow.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < secs.length(); i++) {
                JSONObject s = secs.optJSONObject(i);
                if (s == null) continue;
                final String sid = s.optString("id", "");
                final String sname = s.optString("name", "SECTION").toUpperCase(Locale.US);
                if (sid.isEmpty()) continue;
                TextView c = makeChip(sname, v -> {
                    selectedSectionId = sid.equals(selectedSectionId) ? "" : sid;
                    if (!selectedSectionId.isEmpty()) isPinned = false;
                    refreshChips();
                });
                c.setTag(sid);
                sectionsRow.addView(c);
            }
            sv.addView(sectionsRow);
            extraMetaWrap.addView(sv);
        } catch (Exception ignored) {}
    }

    private void buildCategoriesRow() {
        try {
            JSONArray cats = new JSONArray(FaioraBackgroundTaskSync.getCategoriesJson(this));
            if (cats.length() == 0) return;
            TextView lbl = new TextView(this);
            lbl.setText("CATEGORIES");
            lbl.setTypeface(montBold);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
            lbl.setTextColor(Color.parseColor("#88FFF7ED"));
            lbl.setPadding(dp(2), dp(8), 0, dp(4));
            extraMetaWrap.addView(lbl);

            HorizontalScrollView sv = new HorizontalScrollView(this);
            sv.setHorizontalScrollBarEnabled(false);
            categoriesRow = new LinearLayout(this);
            categoriesRow.setOrientation(LinearLayout.HORIZONTAL);
            for (int i = 0; i < cats.length(); i++) {
                final String cat = cats.optString(i, "").trim();
                if (cat.isEmpty()) continue;
                TextView c = makeChip(cat.toUpperCase(Locale.US), v -> {
                    if (selectedCategories.contains(cat)) selectedCategories.remove(cat);
                    else selectedCategories.add(cat);
                    refreshChips();
                });
                c.setTag(cat);
                categoriesRow.addView(c);
            }
            sv.addView(categoriesRow);
            extraMetaWrap.addView(sv);
        } catch (Exception ignored) {}
    }

    private TextView makeChip(String text, View.OnClickListener onClick) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTypeface(montBold);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        tv.setPadding(dp(11), dp(6), dp(11), dp(6));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(6);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(onClick);
        return tv;
    }

    private void styleChip(TextView tv, boolean active, boolean danger) {
        if (tv == null) return;
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(14));
        if (danger) {
            bg.setColor(Color.parseColor("#26EF4444"));
            bg.setStroke(dp(1), Color.parseColor("#44EF4444"));
            tv.setTextColor(Color.parseColor("#FCA5A5"));
        } else if (active) {
            bg.setColor(Color.parseColor("#38F97316"));
            bg.setStroke(dp(1), Color.parseColor("#AAF97316"));
            tv.setTextColor(Color.parseColor("#FB923C"));
        } else {
            bg.setColor(Color.parseColor("#12FFFFFF"));
            bg.setStroke(dp(1), Color.parseColor("#1AFFFFFF"));
            tv.setTextColor(Color.parseColor("#B3FFF7ED"));
        }
        tv.setBackground(bg);
    }

    private void refreshChips() {
        styleChip(chipPrio, "prio".equals(activePreset), false);
        styleChip(chipLater, "later".equals(activePreset), false);
        styleChip(chipTomm, "tomorrow".equals(activePreset), false);
        styleChip(chipMon, "monday".equals(activePreset), false);
        styleChip(chipCustom, "custom".equals(activePreset), false);
        styleChip(chipClear, false, !selectedDueDate.isEmpty());
        chipClear.setVisibility(selectedDueDate.isEmpty() ? View.GONE : View.VISIBLE);

        styleChip(chipPin, isPinned, false);
        styleChip(chipRemToggle, remindersRow.getVisibility() == View.VISIBLE, false);
        styleChip(chipMetaToggle, extraMetaWrap.getVisibility() == View.VISIBLE || !selectedSectionId.isEmpty() || !selectedCategories.isEmpty(), false);

        styleChip(chipRem24, rem24h, false);
        styleChip(chipRem1, rem1h, false);
        styleChip(chipRemDue, remDue, false);

        if (sectionsRow != null) {
            for (int i = 0; i < sectionsRow.getChildCount(); i++) {
                View child = sectionsRow.getChildAt(i);
                if (child instanceof TextView) {
                    String sid = String.valueOf(child.getTag());
                    styleChip((TextView) child, sid.equals(selectedSectionId), false);
                }
            }
        }
        if (categoriesRow != null) {
            for (int i = 0; i < categoriesRow.getChildCount(); i++) {
                View child = categoriesRow.getChildAt(i);
                if (child instanceof TextView) {
                    String cat = String.valueOf(child.getTag());
                    styleChip((TextView) child, selectedCategories.contains(cat), false);
                }
            }
        }

        // Update human-readable summary badge
        StringBuilder sb = new StringBuilder();
        if (isPinned) {
            sb.append("PINNED");
            if (!selectedDueDate.isEmpty()) sb.append(" · ").append(formatPrettyDate(selectedDueDate, selectedDueTime));
        } else if (!selectedDueDate.isEmpty()) {
            sb.append(formatPrettyDate(selectedDueDate, selectedDueTime));
        } else {
            sb.append("NO DEADLINE");
        }
        List<String> rTags = new ArrayList<>();
        if (rem24h) rTags.add("24h");
        if (rem1h) rTags.add("1h");
        if (remDue) rTags.add("Due");
        if (!selectedDueDate.isEmpty() && !rTags.isEmpty()) {
            sb.append("  •  Alerts: ");
            for (int i = 0; i < rTags.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(rTags.get(i));
            }
        }
        scheduleBadge.setText(sb.toString());
    }

    private void applyPresetPrio() {
        Calendar c = Calendar.getInstance();
        int mins = Math.round((c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE) + 20) / 10.0f) * 10;
        mins = Math.min(23 * 60 + 50, Math.max(0, mins));
        selectedDueDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
        selectedDueTime = String.format(Locale.US, "%02d:%02d", mins / 60, mins % 60);
        activePreset = "prio";
    }

    private void applyPresetLater() {
        String[] slot = FaioraBackgroundTaskSync.computeLaterSlot();
        selectedDueDate = slot[0];
        selectedDueTime = slot[1];
        activePreset = "later";
    }

    private void applyPresetTomorrow() {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, 1);
        selectedDueDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
        selectedDueTime = "10:00";
        activePreset = "tomorrow";
    }

    private void applyPresetMonday() {
        Calendar c = Calendar.getInstance();
        int dow = c.get(Calendar.DAY_OF_WEEK);
        int daysUntilMon = (Calendar.MONDAY - dow + 7) % 7;
        if (daysUntilMon == 0) daysUntilMon = 7;
        c.add(Calendar.DAY_OF_YEAR, daysUntilMon);
        selectedDueDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
        selectedDueTime = "08:00";
        activePreset = "monday";
    }

    private void openDatePicker() {
        Calendar c = Calendar.getInstance();
        DatePickerDialog dp = new DatePickerDialog(this, (view, year, month, day) -> {
            selectedDueDate = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, day);
            activePreset = "custom";
            refreshChips();
            openTimePicker();
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
        dp.show();
    }

    private void openTimePicker() {
        Calendar c = Calendar.getInstance();
        int initH = c.get(Calendar.HOUR_OF_DAY);
        int initM = c.get(Calendar.MINUTE);
        if (selectedDueTime != null && selectedDueTime.contains(":")) {
            try {
                String[] parts = selectedDueTime.split(":");
                initH = Integer.parseInt(parts[0]);
                initM = Integer.parseInt(parts[1]);
            } catch (Exception ignored) {}
        }
        TimePickerDialog tp = new TimePickerDialog(this, (view, hourOfDay, minute) -> {
            selectedDueTime = String.format(Locale.US, "%02d:%02d", hourOfDay, minute);
            activePreset = "custom";
            refreshChips();
        }, initH, initM, false);
        tp.show();
    }

    private void startVoiceCapture() {
        try {
            Intent voice = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            voice.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            voice.putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak your Faiora task...");
            startActivityForResult(voice, REQ_VOICE);
        } catch (Exception e) {
            FaioraBackgroundTaskSync.showSystemToast(this, "Voice input not available");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_VOICE && resultCode == RESULT_OK && data != null) {
            ArrayList<String> matches = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (matches != null && !matches.isEmpty()) {
                String spoken = matches.get(0);
                String existing = taskInput.getText() != null ? taskInput.getText().toString().trim() : "";
                taskInput.setText(existing.isEmpty() ? spoken : (existing + " " + spoken));
                taskInput.setSelection(taskInput.getText().length());
            }
        }
    }

    private void submitTask() {
        String text = taskInput.getText() != null ? taskInput.getText().toString().trim() : "";
        if (text.isEmpty()) {
            FaioraBackgroundTaskSync.showSystemToast(this, "Type a task first");
            return;
        }
        JSONArray cats = new JSONArray();
        for (String c : selectedCategories) cats.put(c);

        JSONObject rems = new JSONObject();
        try {
            rems.put("24h", rem24h);
            rems.put("1h", rem1h);
            rems.put("due", remDue);
        } catch (Exception ignored) {}

        FaioraBackgroundTaskSync.addTaskInBackground(
            this,
            text,
            selectedDueDate,
            selectedDueTime,
            cats,
            rems,
            isPinned,
            selectedSectionId,
            true,
            null
        );
        finishQuick();
    }

    private String formatPrettyDate(String dateStr, String timeStr) {
        try {
            Date d = new SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateStr);
            String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
            Calendar tm = Calendar.getInstance();
            tm.add(Calendar.DAY_OF_YEAR, 1);
            String tmrw = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(tm.getTime());

            String label;
            if (today.equals(dateStr)) label = "TODAY";
            else if (tmrw.equals(dateStr)) label = "TOMORROW";
            else label = new SimpleDateFormat("MMM d", Locale.US).format(d).toUpperCase(Locale.US);

            if (timeStr != null && !timeStr.isEmpty()) {
                Date t = new SimpleDateFormat("HH:mm", Locale.US).parse(timeStr);
                if (t != null) {
                    label += " · " + new SimpleDateFormat("h:mm a", Locale.US).format(t);
                }
            }
            return label;
        } catch (Exception e) {
            return dateStr + (timeStr != null && !timeStr.isEmpty() ? " " + timeStr : "");
        }
    }

    private void finishQuick() {
        finish();
        overridePendingTransition(0, 0);
    }

    private int dp(float v) {
        return WidgetPrefs.dpToPx(this, v);
    }
}
