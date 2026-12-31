// (2026-07-13) Google-style Customize screen for Faiora Home Widget. Prev: none
package com.faiora.app;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class WidgetConfigActivity extends AppCompatActivity {
    private int appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

    private Typeface montReg;
    private Typeface montBold;

    private ImageView previewBg;
    private ImageView previewHintImg;
    private ImageView previewSc1;
    private ImageView previewSc2;
    private SeekBar opacitySlider;
    private TextView opacityValueText;
    private LinearLayout customSwatchRow;

    private final LinearLayout[] themeTiles = new LinearLayout[5];
    private final String[] themeKeys = new String[] {
        WidgetPrefs.THEME_SYSTEM,
        WidgetPrefs.THEME_LIGHT,
        WidgetPrefs.THEME_DARK,
        WidgetPrefs.THEME_DEVICE,
        WidgetPrefs.THEME_CUSTOM
    };
    private final String[] themeLabels = new String[] {
        "System", "Light", "Dark", "Device", "Custom"
    };
    private final String[] shortcutOptions = new String[] {
        WidgetPrefs.SHORTCUT_MIC,
        WidgetPrefs.SHORTCUT_SCHEDULE,
        WidgetPrefs.SHORTCUT_REMINDER,
        WidgetPrefs.SHORTCUT_PIN,
        WidgetPrefs.SHORTCUT_SETTINGS,
        WidgetPrefs.SHORTCUT_NONE
    };

    private LinearLayout sc1Row;
    private LinearLayout sc2Row;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        montReg = WidgetPrefs.getMontserrat(this, false);
        montBold = WidgetPrefs.getMontserrat(this, true);

        Intent intent = getIntent();
        if (intent != null && intent.getExtras() != null) {
            appWidgetId = intent.getExtras().getInt(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                AppWidgetManager.INVALID_APPWIDGET_ID
            );
        }
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            Intent result = new Intent();
            result.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId);
            setResult(RESULT_OK, result);
        }

        buildCustomizeUi();
        refreshAll();
    }

    private void buildCustomizeUi() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.parseColor("#111214"));
        page.setPadding(0, dp(36), 0, dp(16));

        // Header bar: Back arrow | Customize | Reset (matching Pic 7)
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(8), dp(16), dp(12));

        ImageView backBtn = new ImageView(this);
        backBtn.setImageResource(R.drawable.ic_widget_back);
        backBtn.setColorFilter(Color.parseColor("#F4F4F5"));
        backBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
        backBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        backBtn.setOnClickListener(v -> finish());
        header.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("Customize");
        title.setTypeface(montBold);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f);
        title.setTextColor(Color.parseColor("#FFFFFF"));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dp(8);
        title.setLayoutParams(tLp);
        header.addView(title);

        TextView resetBtn = new TextView(this);
        resetBtn.setText("Reset");
        resetBtn.setTypeface(montBold);
        resetBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        resetBtn.setTextColor(Color.parseColor("#F97316"));
        resetBtn.setPadding(dp(10), dp(6), dp(6), dp(6));
        resetBtn.setOnClickListener(v -> {
            WidgetPrefs.resetDefaults(this);
            refreshAll();
            FaioraQuickAddWidgetProvider.updateAllWidgets(this);
            FaioraBackgroundTaskSync.showSystemToast(this, "Widget reset to default");
        });
        header.addView(resetBtn);
        page.addView(header);

        ScrollView scroll = new ScrollView(this);
        scroll.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(4), dp(16), dp(24));

        // Preview Stage Card (Pic 7)
        LinearLayout previewStage = new LinearLayout(this);
        previewStage.setOrientation(LinearLayout.VERTICAL);
        previewStage.setGravity(Gravity.CENTER_HORIZONTAL);
        previewStage.setPadding(dp(16), dp(14), dp(16), dp(24));
        GradientDrawable stageBg = new GradientDrawable();
        stageBg.setColor(Color.parseColor("#18191D"));
        stageBg.setCornerRadius(dp(24));
        previewStage.setBackground(stageBg);

        TextView previewBadge = new TextView(this);
        previewBadge.setText("Preview");
        previewBadge.setTypeface(montBold);
        previewBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        previewBadge.setTextColor(Color.parseColor("#111214"));
        previewBadge.setPadding(dp(12), dp(4), dp(12), dp(4));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(Color.parseColor("#9CA3AF"));
        badgeBg.setCornerRadius(dp(12));
        previewBadge.setBackground(badgeBg);
        previewStage.addView(previewBadge);

        // Live Pill Preview
        FrameLayout pillFrame = new FrameLayout(this);
        LinearLayout.LayoutParams pfLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(54));
        pfLp.topMargin = dp(20);
        pillFrame.setLayoutParams(pfLp);

        previewBg = new ImageView(this);
        previewBg.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        previewBg.setScaleType(ImageView.ScaleType.FIT_XY);
        pillFrame.addView(previewBg);

        LinearLayout previewRow = new LinearLayout(this);
        previewRow.setOrientation(LinearLayout.HORIZONTAL);
        previewRow.setGravity(Gravity.CENTER_VERTICAL);
        previewRow.setPadding(dp(14), 0, dp(12), 0);
        previewRow.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        ImageView pLogo = new ImageView(this);
        pLogo.setImageResource(R.drawable.ic_faiora_widget_logo);
        pLogo.setLayoutParams(new LinearLayout.LayoutParams(dp(28), dp(28)));
        previewRow.addView(pLogo);

        previewHintImg = new ImageView(this);
        LinearLayout.LayoutParams phLp = new LinearLayout.LayoutParams(0, dp(24), 1f);
        phLp.leftMargin = dp(10);
        previewHintImg.setLayoutParams(phLp);
        previewHintImg.setScaleType(ImageView.ScaleType.FIT_START);
        previewRow.addView(previewHintImg);

        previewSc1 = new ImageView(this);
        previewSc1.setPadding(dp(6), dp(6), dp(6), dp(6));
        previewSc1.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
        previewRow.addView(previewSc1);

        previewSc2 = new ImageView(this);
        previewSc2.setPadding(dp(6), dp(6), dp(6), dp(6));
        LinearLayout.LayoutParams p2Lp = new LinearLayout.LayoutParams(dp(32), dp(32));
        p2Lp.leftMargin = dp(2);
        previewSc2.setLayoutParams(p2Lp);
        previewRow.addView(previewSc2);

        pillFrame.addView(previewRow);
        previewStage.addView(pillFrame);
        content.addView(previewStage);

        // Theme Card (5 options: System, Light, Dark, Device, Custom — Pic 7)
        LinearLayout themeCard = makeSectionCard("Theme");
        LinearLayout themesRow = new LinearLayout(this);
        themesRow.setOrientation(LinearLayout.HORIZONTAL);
        themesRow.setGravity(Gravity.CENTER);
        for (int i = 0; i < 5; i++) {
            final int idx = i;
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER_HORIZONTAL);
            tile.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
            tile.setOnClickListener(v -> {
                WidgetPrefs.setTheme(this, themeKeys[idx]);
                refreshAll();
                FaioraQuickAddWidgetProvider.updateAllWidgets(this);
            });

            FrameLayout iconBox = new FrameLayout(this);
            iconBox.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
            iconBox.setTag("box");

            ImageView icon = new ImageView(this);
            icon.setImageResource(R.drawable.ic_faiora_widget_logo);
            FrameLayout.LayoutParams iLp = new FrameLayout.LayoutParams(dp(24), dp(24));
            iLp.gravity = Gravity.CENTER;
            icon.setLayoutParams(iLp);
            iconBox.addView(icon);
            tile.addView(iconBox);

            TextView lbl = new TextView(this);
            lbl.setText(themeLabels[i]);
            lbl.setTypeface(montReg);
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
            lbl.setTextColor(Color.parseColor("#D4D4D8"));
            lbl.setPadding(0, dp(6), 0, 0);
            tile.addView(lbl);

            themeTiles[i] = tile;
            themesRow.addView(tile);
        }
        themeCard.addView(themesRow);

        // Custom color swatches row (shown when Custom theme is selected)
        customSwatchRow = new LinearLayout(this);
        customSwatchRow.setOrientation(LinearLayout.HORIZONTAL);
        customSwatchRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        csLp.topMargin = dp(14);
        customSwatchRow.setLayoutParams(csLp);
        for (int swatchColor : WidgetPrefs.CUSTOM_SWATCHES) {
            View dot = new View(this);
            LinearLayout.LayoutParams dotLp = new LinearLayout.LayoutParams(dp(30), dp(30));
            dotLp.leftMargin = dp(5);
            dotLp.rightMargin = dp(5);
            dot.setLayoutParams(dotLp);
            dot.setTag(swatchColor);
            dot.setOnClickListener(v -> {
                WidgetPrefs.setCustomColor(this, swatchColor);
                refreshAll();
                FaioraQuickAddWidgetProvider.updateAllWidgets(this);
            });
            customSwatchRow.addView(dot);
        }
        themeCard.addView(customSwatchRow);
        content.addView(themeCard);

        // Transparency Slider Card (Pic 7)
        LinearLayout transCard = makeSectionCard("Transparency");
        LinearLayout sliderWrap = new LinearLayout(this);
        sliderWrap.setOrientation(LinearLayout.HORIZONTAL);
        sliderWrap.setGravity(Gravity.CENTER_VERTICAL);

        opacitySlider = new SeekBar(this);
        opacitySlider.setMax(85); // maps 15%..100%
        opacitySlider.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        opacitySlider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                int pct = progress + 15;
                opacityValueText.setText(pct + "%");
                if (fromUser) {
                    WidgetPrefs.setOpacityPercent(WidgetConfigActivity.this, pct);
                    refreshPreview();
                    FaioraQuickAddWidgetProvider.updateAllWidgets(WidgetConfigActivity.this);
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });
        sliderWrap.addView(opacitySlider);

        opacityValueText = new TextView(this);
        opacityValueText.setTypeface(montBold);
        opacityValueText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        opacityValueText.setTextColor(Color.parseColor("#F97316"));
        opacityValueText.setPadding(dp(10), 0, 0, 0);
        sliderWrap.addView(opacityValueText);
        transCard.addView(sliderWrap);
        content.addView(transCard);

        // Add Shortcut Card (Pic 7)
        LinearLayout scCard = makeSectionCard("Shortcuts");
        TextView scSub1 = new TextView(this);
        scSub1.setText("PRIMARY BUTTON");
        scSub1.setTypeface(montBold);
        scSub1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        scSub1.setTextColor(Color.parseColor("#9CA3AF"));
        scSub1.setPadding(0, 0, 0, dp(6));
        scCard.addView(scSub1);

        HorizontalScrollView hsv1 = new HorizontalScrollView(this);
        hsv1.setHorizontalScrollBarEnabled(false);
        sc1Row = new LinearLayout(this);
        sc1Row.setOrientation(LinearLayout.HORIZONTAL);
        for (String opt : shortcutOptions) {
            TextView c = makeShortcutChip(WidgetPrefs.getShortcutLabel(opt), v -> {
                WidgetPrefs.setShortcut1(this, opt);
                refreshAll();
                FaioraQuickAddWidgetProvider.updateAllWidgets(this);
            });
            c.setTag(opt);
            sc1Row.addView(c);
        }
        hsv1.addView(sc1Row);
        scCard.addView(hsv1);

        TextView scSub2 = new TextView(this);
        scSub2.setText("SECONDARY BUTTON");
        scSub2.setTypeface(montBold);
        scSub2.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        scSub2.setTextColor(Color.parseColor("#9CA3AF"));
        scSub2.setPadding(0, dp(12), 0, dp(6));
        scCard.addView(scSub2);

        HorizontalScrollView hsv2 = new HorizontalScrollView(this);
        hsv2.setHorizontalScrollBarEnabled(false);
        sc2Row = new LinearLayout(this);
        sc2Row.setOrientation(LinearLayout.HORIZONTAL);
        for (String opt : shortcutOptions) {
            TextView c = makeShortcutChip(WidgetPrefs.getShortcutLabel(opt), v -> {
                WidgetPrefs.setShortcut2(this, opt);
                refreshAll();
                FaioraQuickAddWidgetProvider.updateAllWidgets(this);
            });
            c.setTag(opt);
            sc2Row.addView(c);
        }
        hsv2.addView(sc2Row);
        scCard.addView(hsv2);
        content.addView(scCard);

        // Done / Apply Button
        TextView doneBtn = new TextView(this);
        doneBtn.setText("SAVE & APPLY");
        doneBtn.setTypeface(montBold);
        doneBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        doneBtn.setTextColor(Color.WHITE);
        doneBtn.setGravity(Gravity.CENTER);
        doneBtn.setPadding(0, dp(14), 0, dp(14));
        GradientDrawable doneBg = new GradientDrawable();
        doneBg.setColor(Color.parseColor("#F97316"));
        doneBg.setCornerRadius(dp(16));
        doneBtn.setBackground(doneBg);
        LinearLayout.LayoutParams dnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        dnLp.topMargin = dp(18);
        doneBtn.setLayoutParams(dnLp);
        doneBtn.setOnClickListener(v -> {
            FaioraQuickAddWidgetProvider.updateAllWidgets(this);
            FaioraBackgroundTaskSync.showSystemToast(this, "Faiora widget updated.");
            finish();
        });
        content.addView(doneBtn);

        scroll.addView(content);
        page.addView(scroll);
        setContentView(page);
    }

    private LinearLayout makeSectionCard(String heading) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#1C1D21"));
        bg.setCornerRadius(dp(20));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        card.setLayoutParams(lp);

        TextView title = new TextView(this);
        title.setText(heading);
        title.setTypeface(montBold);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        title.setTextColor(Color.parseColor("#F4F4F5"));
        title.setGravity(Gravity.CENTER_HORIZONTAL);
        title.setPadding(0, 0, 0, dp(12));
        card.addView(title);
        return card;
    }

    private TextView makeShortcutChip(String label, View.OnClickListener onClick) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTypeface(montBold);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setPadding(dp(12), dp(7), dp(12), dp(7));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = dp(8);
        tv.setLayoutParams(lp);
        tv.setOnClickListener(onClick);
        return tv;
    }

    private void refreshAll() {
        String activeTheme = WidgetPrefs.getTheme(this);
        int customColor = WidgetPrefs.getCustomColor(this);
        int opacity = WidgetPrefs.getOpacityPercent(this);
        opacitySlider.setProgress(Math.max(0, opacity - 15));
        opacityValueText.setText(opacity + "%");

        int[] tileFillColors = new int[] {
            Color.parseColor("#2A2B30"),
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#252528"),
            Color.parseColor("#3B2214"),
            customColor
        };
        for (int i = 0; i < 5; i++) {
            boolean selected = themeKeys[i].equals(activeTheme);
            View box = themeTiles[i].findViewWithTag("box");
            GradientDrawable gd = new GradientDrawable();
            gd.setColor(tileFillColors[i]);
            gd.setCornerRadius(dp(14));
            gd.setStroke(selected ? dp(2.5f) : dp(1), selected ? Color.parseColor("#F97316") : Color.parseColor("#33FFFFFF"));
            box.setBackground(gd);
        }

        customSwatchRow.setVisibility(WidgetPrefs.THEME_CUSTOM.equals(activeTheme) ? View.VISIBLE : View.GONE);
        for (int i = 0; i < customSwatchRow.getChildCount(); i++) {
            View dot = customSwatchRow.getChildAt(i);
            int c = (Integer) dot.getTag();
            GradientDrawable gd = new GradientDrawable();
            gd.setShape(GradientDrawable.OVAL);
            gd.setColor(c);
            gd.setStroke(c == customColor ? dp(2.5f) : dp(1), c == customColor ? Color.parseColor("#F97316") : Color.parseColor("#44FFFFFF"));
            dot.setBackground(gd);
        }

        refreshShortcutRow(sc1Row, WidgetPrefs.getShortcut1(this));
        refreshShortcutRow(sc2Row, WidgetPrefs.getShortcut2(this));
        refreshPreview();
    }

    private void refreshShortcutRow(LinearLayout row, String activeKey) {
        for (int i = 0; i < row.getChildCount(); i++) {
            View child = row.getChildAt(i);
            if (!(child instanceof TextView)) continue;
            TextView tv = (TextView) child;
            boolean active = String.valueOf(tv.getTag()).equals(activeKey);
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(14));
            gd.setColor(active ? Color.parseColor("#38F97316") : Color.parseColor("#14FFFFFF"));
            gd.setStroke(dp(1), active ? Color.parseColor("#F97316") : Color.parseColor("#22FFFFFF"));
            tv.setBackground(gd);
            tv.setTextColor(active ? Color.parseColor("#FB923C") : Color.parseColor("#D4D4D8"));
        }
    }

    private void refreshPreview() {
        previewBg.setImageBitmap(WidgetPrefs.renderPillBackground(this, 320, 54, false));
        int hintColor = WidgetPrefs.resolveHintColor(this);
        int iconTint = WidgetPrefs.resolveForegroundColor(this);
        previewHintImg.setImageBitmap(WidgetPrefs.renderMontserratText(this, "Add a task...", 14.5f, hintColor, false));

        int d1 = WidgetPrefs.getShortcutDrawable(WidgetPrefs.getShortcut1(this));
        if (d1 != 0) {
            previewSc1.setVisibility(View.VISIBLE);
            previewSc1.setImageResource(d1);
            previewSc1.setColorFilter(iconTint);
        } else {
            previewSc1.setVisibility(View.GONE);
        }

        int d2 = WidgetPrefs.getShortcutDrawable(WidgetPrefs.getShortcut2(this));
        if (d2 != 0) {
            previewSc2.setVisibility(View.VISIBLE);
            previewSc2.setImageResource(d2);
            previewSc2.setColorFilter(iconTint);
        } else {
            previewSc2.setVisibility(View.GONE);
        }
    }

    private int dp(float v) {
        return WidgetPrefs.dpToPx(this, v);
    }
}
