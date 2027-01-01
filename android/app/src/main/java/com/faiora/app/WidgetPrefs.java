// (2026-07-13) Widget prefs, centered Montserrat text & icon chip renderer. Prev: text-only chips
package com.faiora.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.PorterDuff;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

public final class WidgetPrefs {
    public static final String PREFS_NAME = "faiora_widget_prefs";
    public static final String THEME_SYSTEM = "system";
    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";
    public static final String THEME_DEVICE = "device";
    public static final String THEME_CUSTOM = "custom";

    public static final String SHORTCUT_MIC = "mic";
    public static final String SHORTCUT_SCHEDULE = "schedule";
    public static final String SHORTCUT_REMINDER = "reminder";
    public static final String SHORTCUT_PIN = "pin";
    public static final String SHORTCUT_SETTINGS = "settings";
    public static final String SHORTCUT_NONE = "none";

    public static final int[] CUSTOM_SWATCHES = new int[] {
        Color.parseColor("#2A2A2D"), // Obsidian Dark
        Color.parseColor("#3B1707"), // Faiora Ember Dark
        Color.parseColor("#F97316"), // Faiora Flame Orange
        Color.parseColor("#0F172A"), // Faiora Midnight
        Color.parseColor("#14281D"), // Forest Deep
        Color.parseColor("#2B1226"), // Plum Velvet
        Color.parseColor("#F4F4F5")  // Soft Light
    };

    private WidgetPrefs() {}

    public static SharedPreferences prefs(Context ctx) {
        return ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static String getTheme(Context ctx) {
        return prefs(ctx).getString("theme", THEME_DARK);
    }

    public static void setTheme(Context ctx, String theme) {
        prefs(ctx).edit().putString("theme", theme).apply();
    }

    public static int getCustomColor(Context ctx) {
        return prefs(ctx).getInt("custom_color", CUSTOM_SWATCHES[1]);
    }

    public static void setCustomColor(Context ctx, int color) {
        prefs(ctx).edit().putInt("custom_color", color).apply();
    }

    public static int getOpacityPercent(Context ctx) {
        return prefs(ctx).getInt("opacity_pct", 88);
    }

    public static void setOpacityPercent(Context ctx, int pct) {
        int clamped = Math.max(15, Math.min(100, pct));
        prefs(ctx).edit().putInt("opacity_pct", clamped).apply();
    }

    public static String getShortcut1(Context ctx) {
        return prefs(ctx).getString("shortcut_1", SHORTCUT_MIC);
    }

    public static void setShortcut1(Context ctx, String sc) {
        prefs(ctx).edit().putString("shortcut_1", sc).apply();
    }

    public static String getShortcut2(Context ctx) {
        return prefs(ctx).getString("shortcut_2", SHORTCUT_SCHEDULE);
    }

    public static void setShortcut2(Context ctx, String sc) {
        prefs(ctx).edit().putString("shortcut_2", sc).apply();
    }

    public static void resetDefaults(Context ctx) {
        prefs(ctx).edit()
            .putString("theme", THEME_DARK)
            .putInt("custom_color", CUSTOM_SWATCHES[1])
            .putInt("opacity_pct", 88)
            .putString("shortcut_1", SHORTCUT_MIC)
            .putString("shortcut_2", SHORTCUT_SCHEDULE)
            .apply();
    }

    public static int resolveBaseColor(Context ctx, String theme, int customColor) {
        if (THEME_LIGHT.equals(theme)) {
            return Color.parseColor("#FFFFFF");
        }
        if (THEME_DARK.equals(theme)) {
            return Color.parseColor("#242428");
        }
        if (THEME_DEVICE.equals(theme)) {
            boolean night = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
            return night ? Color.parseColor("#2B1A12") : Color.parseColor("#FFF4EB");
        }
        if (THEME_CUSTOM.equals(theme)) {
            return customColor;
        }
        boolean night = (ctx.getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        return night ? Color.parseColor("#242428") : Color.parseColor("#F8F9FA");
    }

    public static boolean isColorLight(int color) {
        double lum = (0.299 * Color.red(color) + 0.587 * Color.green(color) + 0.114 * Color.blue(color)) / 255.0;
        return lum > 0.62;
    }

    public static int resolveForegroundColor(Context ctx) {
        int base = resolveBaseColor(ctx, getTheme(ctx), getCustomColor(ctx));
        return isColorLight(base) ? Color.parseColor("#18181B") : Color.parseColor("#F5F5F7");
    }

    public static int resolveHintColor(Context ctx) {
        int base = resolveBaseColor(ctx, getTheme(ctx), getCustomColor(ctx));
        return isColorLight(base) ? Color.parseColor("#6B7280") : Color.parseColor("#B8B8C0");
    }

    public static Typeface getMontserrat(Context ctx, boolean bold) {
        try {
            Typeface tf = ResourcesCompat.getFont(ctx, bold ? R.font.montserrat_black : R.font.montserrat_regular);
            if (tf != null) return tf;
        } catch (Exception ignored) {}
        return bold ? Typeface.DEFAULT_BOLD : Typeface.SANS_SERIF;
    }

    public static int dpToPx(Context ctx, float dp) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, ctx.getResources().getDisplayMetrics()));
    }

    public static Bitmap renderPillBackground(Context ctx, int widthDp, int heightDp, boolean isExpanded) {
        int w = Math.max(96, dpToPx(ctx, widthDp));
        int h = Math.max(44, dpToPx(ctx, heightDp));
        float radius = isExpanded ? dpToPx(ctx, 24) : (h / 2f);
        return renderRoundedSurface(ctx, w, h, radius);
    }

    public static Bitmap renderSquircleBackground(Context ctx, int sizeDp) {
        int s = Math.max(48, dpToPx(ctx, sizeDp));
        return renderRoundedSurface(ctx, s, s, dpToPx(ctx, 20));
    }

    private static Bitmap renderRoundedSurface(Context ctx, int w, int h, float radius) {
        String theme = getTheme(ctx);
        int base = resolveBaseColor(ctx, theme, getCustomColor(ctx));
        int opacityPct = getOpacityPercent(ctx);
        int alpha = Math.round(255f * (opacityPct / 100f));
        int fill = Color.argb(alpha, Color.red(base), Color.green(base), Color.blue(base));

        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(fill);

        float inset = dpToPx(ctx, 1);
        RectF rect = new RectF(inset, inset, w - inset, h - inset);
        canvas.drawRoundRect(rect, radius, radius, paint);

        Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeWidth(Math.max(1f, dpToPx(ctx, 1)));
        boolean light = isColorLight(base);
        int rimColor = light
            ? Color.argb(Math.min(72, alpha / 3), 0, 0, 0)
            : Color.argb(Math.min(64, alpha / 3), 255, 255, 255);
        stroke.setColor(rimColor);
        canvas.drawRoundRect(rect, radius, radius, stroke);
        return bmp;
    }

    // (2026-07-13) Center Montserrat text vertically inside fixed-height bitmap. Prev: top-biased
    public static Bitmap renderMontserratText(Context ctx, String text, float textSizeSp, int color, boolean bold) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        paint.setTypeface(getMontserrat(ctx, bold));
        paint.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, textSizeSp, ctx.getResources().getDisplayMetrics()));
        paint.setColor(color);

        Paint.FontMetrics fm = paint.getFontMetrics();
        int width = Math.max(16, (int) Math.ceil(paint.measureText(text)) + dpToPx(ctx, 6));
        int height = Math.max(dpToPx(ctx, 28), (int) Math.ceil(fm.descent - fm.ascent) + dpToPx(ctx, 8));

        Bitmap bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);
        float baseline = (height - (fm.ascent + fm.descent)) / 2f;
        canvas.drawText(text, dpToPx(ctx, 2), baseline, paint);
        return bmp;
    }

    // (2026-07-13) Render Pro widget preset chips with subtle icon + Montserrat text. Prev: text only
    public static Bitmap renderChipBitmap(Context ctx, String label, int iconResId, boolean accent, boolean lightBg) {
        int w = dpToPx(ctx, 84);
        int h = dpToPx(ctx, 28);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bmp);

        Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
        if (accent) {
            bg.setColor(Color.argb(58, 249, 115, 22));
        } else {
            bg.setColor(lightBg ? Color.argb(26, 0, 0, 0) : Color.argb(28, 255, 255, 255));
        }
        RectF r = new RectF(1, 1, w - 1, h - 1);
        canvas.drawRoundRect(r, h / 2f, h / 2f, bg);

        Paint border = new Paint(Paint.ANTI_ALIAS_FLAG);
        border.setStyle(Paint.Style.STROKE);
        border.setStrokeWidth(Math.max(1f, dpToPx(ctx, 0.8f)));
        border.setColor(accent ? Color.argb(135, 249, 115, 22) : (lightBg ? Color.argb(44, 0, 0, 0) : Color.argb(44, 255, 255, 255)));
        canvas.drawRoundRect(r, h / 2f, h / 2f, border);

        int fgColor = accent ? Color.parseColor("#FB923C") : (lightBg ? Color.parseColor("#1F2937") : Color.parseColor("#F5F5F7"));

        Paint tp = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.SUBPIXEL_TEXT_FLAG);
        tp.setTypeface(getMontserrat(ctx, true));
        tp.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 9.2f, ctx.getResources().getDisplayMetrics()));
        tp.setColor(fgColor);
        tp.setTextAlign(Paint.Align.LEFT);

        float textW = tp.measureText(label);
        int iconSize = iconResId != 0 ? dpToPx(ctx, 11.5f) : 0;
        int gap = iconResId != 0 ? dpToPx(ctx, 3.5f) : 0;
        float totalW = iconSize + gap + textW;
        float startX = (w - totalW) / 2f;

        if (iconResId != 0) {
            try {
                Drawable d = ContextCompat.getDrawable(ctx, iconResId);
                if (d != null) {
                    d = d.mutate();
                    d.setColorFilter(fgColor, PorterDuff.Mode.SRC_IN);
                    int iy = (h - iconSize) / 2;
                    d.setBounds(Math.round(startX), iy, Math.round(startX + iconSize), iy + iconSize);
                    d.draw(canvas);
                }
            } catch (Exception ignored) {}
        }

        Paint.FontMetrics fm = tp.getFontMetrics();
        float cy = (h - (fm.descent + fm.ascent)) / 2f;
        canvas.drawText(label, startX + iconSize + gap, cy, tp);
        return bmp;
    }

    public static int getShortcutDrawable(String shortcut) {
        if (SHORTCUT_MIC.equals(shortcut)) return R.drawable.ic_widget_mic;
        if (SHORTCUT_SCHEDULE.equals(shortcut)) return R.drawable.ic_widget_schedule;
        if (SHORTCUT_REMINDER.equals(shortcut)) return R.drawable.ic_widget_bell;
        if (SHORTCUT_PIN.equals(shortcut)) return R.drawable.ic_widget_pin;
        if (SHORTCUT_SETTINGS.equals(shortcut)) return R.drawable.ic_widget_tune;
        return 0;
    }

    public static String getShortcutLabel(String shortcut) {
        if (SHORTCUT_MIC.equals(shortcut)) return "Voice Mic";
        if (SHORTCUT_SCHEDULE.equals(shortcut)) return "Deadline";
        if (SHORTCUT_REMINDER.equals(shortcut)) return "Reminders";
        if (SHORTCUT_PIN.equals(shortcut)) return "Pin Task";
        if (SHORTCUT_SETTINGS.equals(shortcut)) return "Customize";
        return "None";
    }
}
