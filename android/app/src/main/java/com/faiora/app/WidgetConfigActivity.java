// (2026-07-13) Centered Faiora Customize UI with icons & multi-size preview. Prev: gray uncentered
package com.faiora.app;

import android.appwidget.AppWidgetManager;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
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
import androidx.core.content.ContextCompat;

public class WidgetConfigActivity extends AppCompatActivity {
    private int appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID;

    private Typeface montReg;
    private Typeface montBold;

    private int previewMode = 0; // 0: 4x1 Bar, 1: 4x2 Pro, 2: 2x1 Pill, 3: 1x1 Mini
    private FrameLayout previewHolder;
    private final TextView[] previewTabBtns = new TextView[4];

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
        page.setBackgroundColor(Color.parseColor("#0B0E17"));
        page.setPadding(0, dp(36), 0, dp(16));

        // Header bar: Back | Customize | Reset
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(12), dp(8), dp(16), dp(12));

        ImageView backBtn = new ImageView(this);
        backBtn.setImageResource(R.drawable.ic_widget_back);
        backBtn.setColorFilter(Color.parseColor("#FFF7ED"));
        backBtn.setPadding(dp(8), dp(8), dp(8), dp(8));
        backBtn.setLayoutParams(new LinearLayout.LayoutParams(dp(40), dp(40)));
        backBtn.setOnClickListener(v -> finish());
        header.addView(backBtn);

        TextView title = new TextView(this);
        title.setText("Customize Widget");
        title.setTypeface(montBold);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f);
        title.setTextColor(Color.parseColor("#FFF7ED"));
        LinearLayout.LayoutParams tLp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        tLp.leftMargin = dp(8);
        title.setLayoutParams(tLp);
        header.addView(title);

        TextView resetBtn = new TextView(this);
        resetBtn.setText("Reset");
        resetBtn.setTypeface(montBold);
        resetBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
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

        // 1. Live Preview Stage Card (rich warm-obsidian backdrop + centered badge + multi-size switcher)
        LinearLayout previewStage = new LinearLayout(this);
        previewStage.setOrientation(LinearLayout.VERTICAL);
        previewStage.setGravity(Gravity.CENTER_HORIZONTAL);
        previewStage.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable stageBg = new GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            new int[] { Color.parseColor("#1A1210"), Color.parseColor("#0F172A"), Color.parseColor("#141219") }
        );
        stageBg.setCornerRadius(dp(24));
        stageBg.setStroke(dp(1), Color.parseColor("#26F97316"));
        previewStage.setBackground(stageBg);

        // Compact centered Preview pill (fixes wide gray bar from Pic 1)
        TextView previewBadge = new TextView(this);
        previewBadge.setText("PREVIEW");
        previewBadge.setTypeface(montBold);
        previewBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        previewBadge.setTextColor(Color.parseColor("#FB923C"));
        previewBadge.setGravity(Gravity.CENTER);
        previewBadge.setPadding(dp(14), dp(4), dp(14), dp(4));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(Color.parseColor("#26F97316"));
        badgeBg.setCornerRadius(dp(12));
        badgeBg.setStroke(dp(1), Color.parseColor("#55F97316"));
        previewBadge.setBackground(badgeBg);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        );
        pbLp.gravity = Gravity.CENTER_HORIZONTAL;
        previewBadge.setLayoutParams(pbLp);
        previewStage.addView(previewBadge);

        previewHolder = new FrameLayout(this);
        LinearLayout.LayoutParams phLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(120));
        phLp.topMargin = dp(12);
        previewHolder.setLayoutParams(phLp);
        previewStage.addView(previewHolder);

        // Multi-size preview selector pills (4x1, 4x2 Pro, 2x1 Pill, 1x1 Mini)
        LinearLayout tabsRow = new LinearLayout(this);
        tabsRow.setOrientation(LinearLayout.HORIZONTAL);
        tabsRow.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tabsLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        tabsLp.topMargin = dp(8);
        tabsRow.setLayoutParams(tabsLp);
        String[] tabNames = new String[] { "4×1 Bar", "4×2 Pro", "2×1 Pill", "1×1 Mini" };
        for (int i = 0; i < 4; i++) {
            final int m = i;
            TextView tab = new TextView(this);
            tab.setText(tabNames[i]);
            tab.setTypeface(montBold);
            tab.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
            tab.setGravity(Gravity.CENTER);
            tab.setPadding(dp(10), dp(5), dp(10), dp(5));
            LinearLayout.LayoutParams tBtnLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
            tBtnLp.leftMargin = dp(3);
            tBtnLp.rightMargin = dp(3);
            tab.setLayoutParams(tBtnLp);
            tab.setOnClickListener(v -> {
                previewMode = m;
                refreshPreview();
            });
            previewTabBtns[i] = tab;
            tabsRow.addView(tab);
        }
        previewStage.addView(tabsRow);
        content.addView(previewStage);

        // 2. Theme Card (perfectly centered icons + labels + subtle palette icon)
        LinearLayout themeCard = makeSectionCard("Theme", R.drawable.ic_widget_palette);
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
            LinearLayout.LayoutParams boxLp = new LinearLayout.LayoutParams(dp(48), dp(48));
            boxLp.gravity = Gravity.CENTER_HORIZONTAL;
            iconBox.setLayoutParams(boxLp);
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
            lbl.setTextColor(Color.parseColor("#CBD5E1"));
            lbl.setGravity(Gravity.CENTER_HORIZONTAL);
            lbl.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            lbl.setPadding(0, dp(7), 0, 0);
            tile.addView(lbl);

            themeTiles[i] = tile;
            themesRow.addView(tile);
        }
        themeCard.addView(themesRow);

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

        // 3. Transparency Slider Card with subtle opacity icon
        LinearLayout transCard = makeSectionCard("Transparency", R.drawable.ic_widget_opacity);
        LinearLayout sliderWrap = new LinearLayout(this);
        sliderWrap.setOrientation(LinearLayout.HORIZONTAL);
        sliderWrap.setGravity(Gravity.CENTER_VERTICAL);

        opacitySlider = new SeekBar(this);
        opacitySlider.setMax(85);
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
        opacityValueText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        opacityValueText.setTextColor(Color.parseColor("#F97316"));
        opacityValueText.setPadding(dp(10), 0, 0, 0);
        sliderWrap.addView(opacityValueText);
        transCard.addView(sliderWrap);
        content.addView(transCard);

        // 4. Shortcuts Card with crisp icons inside every shortcut pill
        LinearLayout scCard = makeSectionCard("Shortcuts", R.drawable.ic_widget_tune);
        TextView scSub1 = new TextView(this);
        scSub1.setText("PRIMARY BUTTON");
        scSub1.setTypeface(montBold);
        scSub1.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        scSub1.setTextColor(Color.parseColor("#94A3B8"));
        scSub1.setPadding(0, 0, 0, dp(7));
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
        scSub2.setTextColor(Color.parseColor("#94A3B8"));
        scSub2.setPadding(0, dp(14), 0, dp(7));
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

        // Save & Apply CTA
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

    private LinearLayout makeSectionCard(String heading, int iconRes) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(14), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#0F172A"));
        bg.setCornerRadius(dp(22));
        bg.setStroke(dp(1), Color.parseColor("#1E293B"));
        card.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(12);
        card.setLayoutParams(lp);

        LinearLayout headRow = new LinearLayout(this);
        headRow.setOrientation(LinearLayout.HORIZONTAL);
        headRow.setGravity(Gravity.CENTER);
        headRow.setPadding(0, 0, 0, dp(12));

        if (iconRes != 0) {
            ImageView iv = new ImageView(this);
            iv.setImageResource(iconRes);
            iv.setColorFilter(Color.parseColor("#F97316"));
            LinearLayout.LayoutParams ivLp = new LinearLayout.LayoutParams(dp(16), dp(16));
            ivLp.rightMargin = dp(6);
            iv.setLayoutParams(ivLp);
            headRow.addView(iv);
        }

        TextView title = new TextView(this);
        title.setText(heading);
        title.setTypeface(montBold);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        title.setTextColor(Color.parseColor("#FFF7ED"));
        headRow.addView(title);
        card.addView(headRow);
        return card;
    }

    private TextView makeShortcutChip(String label, View.OnClickListener onClick) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTypeface(montBold);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        tv.setGravity(Gravity.CENTER_VERTICAL);
        tv.setCompoundDrawablePadding(dp(6));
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
            Color.parseColor("#1E293B"),
            Color.parseColor("#FFFFFF"),
            Color.parseColor("#1C1D22"),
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
            String key = String.valueOf(tv.getTag());
            boolean active = key.equals(activeKey);
            int fg = active ? Color.parseColor("#FB923C") : Color.parseColor("#CBD5E1");
            GradientDrawable gd = new GradientDrawable();
            gd.setCornerRadius(dp(14));
            gd.setColor(active ? Color.parseColor("#30F97316") : Color.parseColor("#10FFFFFF"));
            gd.setStroke(dp(1), active ? Color.parseColor("#F97316") : Color.parseColor("#24FFFFFF"));
            tv.setBackground(gd);
            tv.setTextColor(fg);

            int iconRes = WidgetPrefs.SHORTCUT_NONE.equals(key) ? R.drawable.ic_widget_close : WidgetPrefs.getShortcutDrawable(key);
            setChipIcon(tv, iconRes, fg);
        }
    }

    private void setChipIcon(TextView tv, int iconRes, int tint) {
        if (iconRes == 0) {
            tv.setCompoundDrawablesRelativeWithIntrinsicBounds(null, null, null, null);
            return;
        }
        Drawable d = ContextCompat.getDrawable(this, iconRes);
        if (d != null) {
            d = d.mutate();
            d.setColorFilter(tint, PorterDuff.Mode.SRC_IN);
            int sz = dp(13.5f);
            d.setBounds(0, 0, sz, sz);
            tv.setCompoundDrawablesRelative(d, null, null, null);
        }
    }

    private void refreshPreview() {
        for (int i = 0; i < 4; i++) {
            boolean active = i == previewMode;
            GradientDrawable tb = new GradientDrawable();
            tb.setCornerRadius(dp(12));
            tb.setColor(active ? Color.parseColor("#33F97316") : Color.parseColor("#0DFFFFFF"));
            tb.setStroke(dp(1), active ? Color.parseColor("#99F97316") : Color.parseColor("#1AFFFFFF"));
            previewTabBtns[i].setBackground(tb);
            previewTabBtns[i].setTextColor(active ? Color.parseColor("#FB923C") : Color.parseColor("#94A3B8"));
        }

        previewHolder.removeAllViews();
        int baseColor = WidgetPrefs.resolveBaseColor(this, WidgetPrefs.getTheme(this), WidgetPrefs.getCustomColor(this));
        boolean lightBg = WidgetPrefs.isColorLight(baseColor);
        int hintColor = WidgetPrefs.resolveHintColor(this);
        int iconTint = WidgetPrefs.resolveForegroundColor(this);

        if (previewMode == 3) {
            // 1x1 Mini Button preview
            FrameLayout mini = new FrameLayout(this);
            FrameLayout.LayoutParams mLp = new FrameLayout.LayoutParams(dp(64), dp(64));
            mLp.gravity = Gravity.CENTER;
            mini.setLayoutParams(mLp);

            ImageView bg = new ImageView(this);
            bg.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            bg.setScaleType(ImageView.ScaleType.FIT_XY);
            bg.setImageBitmap(WidgetPrefs.renderSquircleBackground(this, 64));
            mini.addView(bg);

            ImageView logo = new ImageView(this);
            logo.setImageResource(R.drawable.ic_faiora_widget_logo);
            FrameLayout.LayoutParams lLp = new FrameLayout.LayoutParams(dp(30), dp(30));
            lLp.gravity = Gravity.CENTER;
            logo.setLayoutParams(lLp);
            mini.addView(logo);

            ImageView plus = new ImageView(this);
            plus.setImageResource(R.drawable.ic_widget_add);
            plus.setBackgroundResource(R.drawable.bg_preview_plus_badge);
            plus.setPadding(dp(2), dp(2), dp(2), dp(2));
            FrameLayout.LayoutParams pLp = new FrameLayout.LayoutParams(dp(18), dp(18));
            pLp.gravity = Gravity.BOTTOM | Gravity.END;
            pLp.setMargins(0, 0, dp(4), dp(4));
            plus.setLayoutParams(pLp);
            mini.addView(plus);

            previewHolder.addView(mini);
            return;
        }

        boolean isPro = previewMode == 1;
        boolean isCompact = previewMode == 2;
        int wDp = isCompact ? 175 : 320;
        int hDp = isPro ? 108 : 54;

        FrameLayout frame = new FrameLayout(this);
        FrameLayout.LayoutParams fLp = new FrameLayout.LayoutParams(isCompact ? dp(185) : ViewGroup.LayoutParams.MATCH_PARENT, dp(hDp));
        fLp.gravity = Gravity.CENTER;
        frame.setLayoutParams(fLp);

        ImageView bg = new ImageView(this);
        bg.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        bg.setScaleType(ImageView.ScaleType.FIT_XY);
        bg.setImageBitmap(WidgetPrefs.renderPillBackground(this, wDp, hDp, isPro));
        frame.addView(bg);

        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_VERTICAL);
        col.setPadding(dp(14), dp(6), dp(12), dp(6));
        col.setLayoutParams(new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setLayoutParams(new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40)));

        ImageView logo = new ImageView(this);
        logo.setImageResource(R.drawable.ic_faiora_widget_logo);
        logo.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
        row.addView(logo);

        ImageView hintImg = new ImageView(this);
        LinearLayout.LayoutParams hLp = new LinearLayout.LayoutParams(0, dp(28), 1f);
        hLp.leftMargin = dp(10);
        hintImg.setLayoutParams(hLp);
        hintImg.setScaleType(ImageView.ScaleType.FIT_START);
        hintImg.setImageBitmap(WidgetPrefs.renderMontserratText(this, isCompact ? "Add task..." : "Add a task...", isCompact ? 13.5f : 14.5f, hintColor, false));
        row.addView(hintImg);

        if (!isCompact) {
            int d1 = WidgetPrefs.getShortcutDrawable(WidgetPrefs.getShortcut1(this));
            if (d1 != 0) {
                ImageView s1 = new ImageView(this);
                s1.setImageResource(d1);
                s1.setColorFilter(iconTint);
                s1.setPadding(dp(6), dp(6), dp(6), dp(6));
                s1.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
                row.addView(s1);
            }
            int d2 = WidgetPrefs.getShortcutDrawable(WidgetPrefs.getShortcut2(this));
            if (d2 != 0) {
                ImageView s2 = new ImageView(this);
                s2.setImageResource(d2);
                s2.setColorFilter(iconTint);
                s2.setPadding(dp(6), dp(6), dp(6), dp(6));
                s2.setLayoutParams(new LinearLayout.LayoutParams(dp(32), dp(32)));
                row.addView(s2);
            }
        }
        col.addView(row);

        if (isPro) {
            LinearLayout chips = new LinearLayout(this);
            chips.setOrientation(LinearLayout.HORIZONTAL);
            chips.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(30));
            cLp.topMargin = dp(8);
            chips.setLayoutParams(cLp);

            int[] icons = new int[] { R.drawable.ic_widget_bolt, R.drawable.ic_widget_clock, R.drawable.ic_widget_sun, R.drawable.ic_widget_pin };
            String[] labels = new String[] { "PRIO", "LATER", "TOMM", "PIN" };
            for (int i = 0; i < 4; i++) {
                ImageView ch = new ImageView(this);
                LinearLayout.LayoutParams chLp = new LinearLayout.LayoutParams(0, dp(28), 1f);
                chLp.rightMargin = dp(5);
                ch.setLayoutParams(chLp);
                ch.setScaleType(ImageView.ScaleType.FIT_CENTER);
                ch.setImageBitmap(WidgetPrefs.renderChipBitmap(this, labels[i], icons[i], i == 0, lightBg));
                chips.addView(ch);
            }
            ImageView tune = new ImageView(this);
            tune.setImageResource(R.drawable.ic_widget_tune);
            tune.setColorFilter(iconTint);
            tune.setPadding(dp(4), dp(4), dp(4), dp(4));
            tune.setLayoutParams(new LinearLayout.LayoutParams(dp(26), dp(26)));
            chips.addView(tune);

            col.addView(chips);
        }

        frame.addView(col);
        previewHolder.addView(frame);
    }

    private int dp(float v) {
        return WidgetPrefs.dpToPx(this, v);
    }
}
