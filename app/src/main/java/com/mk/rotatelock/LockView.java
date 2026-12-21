package com.mk.rotatelock;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.text.TextUtils;
import android.text.format.DateUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextClock;
import android.widget.TextView;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Draws the lock screen from a Theme. Used by the real lock screen and by the Customize preview. */
final class LockView extends FrameLayout {

    interface Actions {
        void open(Items.Notif n);
        void playPause();
        void next();
        void previous();
        void seek(long ms);
        void openMedia(Items.Media m);
        void launch(String pkg);
    }

    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

    private final Theme t;
    private final boolean preview;
    private final boolean still;   // thumbnails: no animation
    private final Actions actions;
    private final Handler handler = new Handler(Looper.getMainLooper());

    private ImageView bgImage;
    private View bgDim;
    private Bitmap savedBackground;
    private LinearLayout root;
    private FrameLayout nowPlayingRoot;
    private LinearLayout notifContainer;
    private int notifMode;
    private ScrollView notifScroll;
    private LinearLayout infoBox;
    private TextView calendarLine, weatherLine, batteryDetailsLine, chargingLine;
    private LinearLayout chargingBar;
    private View chargingFill, chargingRest;
    private TextView battery;

    // music card
    private LinearLayout mediaCard;
    private ImageView mediaArt, mediaAppIcon;
    private TextView mediaTitle, mediaArtist, mediaElapsed, mediaTotal;
    private ImageButton playButton;
    private SeekBar mediaSeek;
    // now playing
    private ImageView npArt, npAppIcon;
    private TextView npTitle, npArtist, npAlbum, npElapsed, npTotal;
    private ImageButton npPlay;
    private SeekBar npSeek;
    private boolean seeking;

    private List<Items.Notif> notifs = new ArrayList<>();
    private Items.Media media;
    private Boolean nowPlayingOverride; // null = automatic
    private String calendarText, weatherText;
    private Intent lastBattery;

    private final Runnable progressTick = new Runnable() {
        @Override
        public void run() {
            updateProgress();
            handler.postDelayed(this, 1000);
        }
    };

    LockView(Context c, Theme theme, boolean preview, Actions actions) {
        this(c, theme, preview, false, actions);
    }

    LockView(Context c, Theme theme, boolean preview, boolean still, Actions actions) {
        super(c);
        this.t = theme;
        this.preview = preview;
        this.still = still;
        this.actions = actions;
        build();
    }

    ScrollView notificationScroll() { return isNowPlayingShown() ? null : notifScroll; }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        handler.removeCallbacks(progressTick);
        if (!still) handler.post(progressTick);
    }

    @Override
    protected void onDetachedFromWindow() {
        handler.removeCallbacks(progressTick);
        super.onDetachedFromWindow();
    }

    @Override
    public void onVisibilityAggregated(boolean isVisible) {
        super.onVisibilityAggregated(isVisible);
        handler.removeCallbacks(progressTick);
        if (isVisible && !still) handler.post(progressTick);
    }

    // ---------------------------------------------------------------- helpers

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView text(float sp, int color) {
        TextView tv = new TextView(getContext());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp * t.textScale / 100f);
        tv.setTextColor(color);
        tv.setTypeface(font(t.textFont));
        return tv;
    }

    private TextView bold(TextView tv) {
        tv.setTypeface(t.textFont == Theme.FONT_NUNITO ? Ui.nunito(getContext(), 800) : Typeface.create(font(t.textFont), Typeface.BOLD));
        return tv;
    }

    private Drawable cardBg(float radius) { return cardBg(radius, t.cardColor()); }

    private Drawable cardBg(float radius, int base) {
        int a = Color.alpha(base) * 100 / 255;
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, rounded(Theme.withAlpha(base, Math.min(100, a + 20)), radius, t.accent));
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(Theme.withAlpha(base, Math.min(100, a + 14)), radius, 0));
        s.addState(new int[]{}, rounded(base, radius, 0));
        return s;
    }

    private GradientDrawable rounded(int color, float radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        if (stroke != 0) g.setStroke(dp(2), stroke);
        return g;
    }

    private Typeface font(int f) { return font(getContext(), f); }

    static Typeface font(Context c, int f) {
        switch (f) {
            case Theme.FONT_NUNITO: return Ui.nunito(c, 500);
            case 1: return Typeface.create("sans-serif", Typeface.NORMAL);
            case 2: return Typeface.create("sans-serif", Typeface.BOLD);
            case 3: return Typeface.create("sans-serif-condensed", Typeface.BOLD);
            case 4: return Typeface.create(Typeface.SERIF, Typeface.NORMAL);
            case 5: return Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);
            case 6: return Typeface.create("sans-serif-medium", Typeface.NORMAL);
            case 7: return Typeface.create("casual", Typeface.NORMAL);
            default: return Typeface.create("sans-serif-light", Typeface.NORMAL);
        }
    }

    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }

    private LinearLayout.LayoutParams fill() { return new LinearLayout.LayoutParams(MATCH, 0, 1f); }

    private LinearLayout hRow() {
        LinearLayout r = new LinearLayout(getContext());
        r.setOrientation(LinearLayout.HORIZONTAL);
        return r;
    }

    private LinearLayout vCol(int gravity) {
        LinearLayout c = new LinearLayout(getContext());
        c.setOrientation(LinearLayout.VERTICAL);
        c.setGravity(gravity);
        return c;
    }

    private static String time(long ms) {
        if (ms < 0) return "--:--";
        long s = ms / 1000;
        return s >= 3600 ? String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60) : String.format("%d:%02d", s / 60, s % 60);
    }

    // ---------------------------------------------------------------- build

    private void build() {
        removeAllViews();

        // Background
        if (t.bgType == Theme.BG_SOLID) {
            setBackgroundColor(t.bg1);
        } else {
            GradientDrawable g;
            if (t.bgAngle == 3) {
                g = new GradientDrawable();
                g.setColors(new int[]{t.bg2, t.bg1});
                g.setGradientType(GradientDrawable.RADIAL_GRADIENT);
                g.setGradientRadius(getResources().getDisplayMetrics().widthPixels * 0.8f);
            } else {
                GradientDrawable.Orientation o = t.bgAngle == 1 ? GradientDrawable.Orientation.TL_BR
                        : t.bgAngle == 2 ? GradientDrawable.Orientation.LEFT_RIGHT : GradientDrawable.Orientation.TOP_BOTTOM;
                g = new GradientDrawable(o, new int[]{t.bg1, t.bg2});
            }
            setBackground(g);
        }
        if (t.bgAnim == Theme.ANIM_FLOW && t.bgType != Theme.BG_IMAGE) {
            addView(new AnimatedBackground(getContext(), Theme.ANIM_FLOW, t.bg1, t.bg2, t.accent, still), new LayoutParams(MATCH, MATCH));
        }
        bgImage = new ImageView(getContext());
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(bgImage, new LayoutParams(MATCH, MATCH));
        bgDim = new View(getContext());
        bgDim.setBackgroundColor(Theme.withAlpha(Color.BLACK, t.bgDim));
        addView(bgDim, new LayoutParams(MATCH, MATCH));
        if (t.bgAnim != Theme.ANIM_NONE && t.bgAnim != Theme.ANIM_FLOW) {
            addView(new AnimatedBackground(getContext(), t.bgAnim, t.bg1, t.bg2, t.accent, still), new LayoutParams(MATCH, MATCH));
        }
        if (t.bgType == Theme.BG_IMAGE) {
            File f = Theme.backgroundFile(getContext());
            if (f.exists()) savedBackground = BitmapFactory.decodeFile(f.getAbsolutePath());
        }

        // Main content
        root = new LinearLayout(getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(14), dp(18), dp(10));
        addView(root, new LayoutParams(MATCH, MATCH));

        int gravity = t.align == 1 ? Gravity.START : Gravity.CENTER_HORIZONTAL;
        notifMode = t.layout == Theme.LAYOUT_MINIMAL ? Theme.NOTIF_ICONS : t.notifStyle;

        // Everything except quick launch and the hint goes in here. It takes whatever height is
        // left, so the bottom bar can never be pushed off the screen; if this is too full, the
        // notification list shrinks first (it scrolls), then the content is clipped.
        LinearLayout content = new LinearLayout(getContext());
        content.setOrientation(LinearLayout.VERTICAL);
        root.addView(content, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        boolean notifs = t.showNotifs;
        boolean iconsOnly = notifMode == Theme.NOTIF_ICONS;

        switch (t.layout) {
            case Theme.LAYOUT_SPLIT: {
                LinearLayout row = hRow();
                LinearLayout left = vCol(Gravity.CENTER_VERTICAL | gravity);
                left.addView(clockBlock(0.72f, gravity));
                if (t.showMedia) left.addView(mediaBlock(true));
                LinearLayout.LayoutParams ll = new LinearLayout.LayoutParams(0, MATCH, 1f);
                ll.rightMargin = dp(12);
                row.addView(left, ll);
                if (notifs) row.addView(notifBlock(), new LinearLayout.LayoutParams(0, MATCH, 1.15f));
                content.addView(row, fill());
                break;
            }
            case Theme.LAYOUT_CENTERED: {
                content.addView(new View(getContext()), new LinearLayout.LayoutParams(MATCH, 0, 1f));
                content.addView(clockBlock(1.1f, gravity));
                if (t.showMedia) content.addView(mediaBlock(false));
                if (notifs) content.addView(notifBlock(), iconsOnly ? lp(MATCH, WRAP) : new LinearLayout.LayoutParams(MATCH, 0, 2.2f));
                content.addView(new View(getContext()), new LinearLayout.LayoutParams(MATCH, 0, 1f));
                break;
            }
            case Theme.LAYOUT_BOTTOM: {
                int g = t.align == 1 ? Gravity.START : Gravity.CENTER_HORIZONTAL;
                if (notifs) content.addView(notifBlock(), fill());
                else content.addView(new View(getContext()), fill());
                if (t.showMedia) content.addView(mediaBlock(false));
                content.addView(clockBlock(0.95f, g));
                break;
            }
            case Theme.LAYOUT_SIDEBAR: {
                LinearLayout row = hRow();
                LinearLayout side = vCol(Gravity.CENTER_VERTICAL | Gravity.START);
                side.setPadding(0, 0, dp(10), 0);
                side.addView(clockBlock(0.62f, Gravity.START));
                row.addView(side, new LinearLayout.LayoutParams(0, MATCH, 0.8f));
                LinearLayout main = vCol(Gravity.TOP);
                if (t.showMedia) main.addView(mediaBlock(true));
                if (notifs) main.addView(notifBlock(), fill());
                row.addView(main, new LinearLayout.LayoutParams(0, MATCH, 1.2f));
                content.addView(row, fill());
                break;
            }
            case Theme.LAYOUT_MINIMAL: {
                content.addView(new View(getContext()), new LinearLayout.LayoutParams(MATCH, 0, 1f));
                content.addView(clockBlock(1.3f, gravity));
                if (t.showMedia) content.addView(mediaBlock(false));
                if (notifs) content.addView(notifBlock(), lp(MATCH, WRAP));
                content.addView(new View(getContext()), new LinearLayout.LayoutParams(MATCH, 0, 1f));
                break;
            }
            case Theme.LAYOUT_DASHBOARD: {
                LinearLayout top = hRow();
                top.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout clockCol = vCol(Gravity.CENTER_VERTICAL | Gravity.START);
                clockCol.addView(clockBlock(0.7f, Gravity.START));
                top.addView(clockCol, new LinearLayout.LayoutParams(0, WRAP, 1f));
                if (t.showMedia) {
                    View m = mediaBlock(true);
                    LinearLayout.LayoutParams ml = new LinearLayout.LayoutParams(0, WRAP, 1.1f);
                    ml.leftMargin = dp(10);
                    top.addView(m, ml);
                }
                content.addView(top, lp(MATCH, WRAP));
                if (notifs) content.addView(notifBlock(), fill());
                break;
            }
            case Theme.LAYOUT_TOPBAR: {
                content.addView(clockBlock(0.55f, Gravity.START));
                if (t.showMedia) content.addView(mediaBlock(false));
                if (notifs) content.addView(notifBlock(), fill());
                break;
            }
            default: { // stacked
                content.addView(clockBlock(1f, gravity));
                if (t.showMedia) content.addView(mediaBlock(false));
                if (notifs) content.addView(notifBlock(), iconsOnly ? lp(MATCH, WRAP) : fill());
            }
        }

        // Pinned bottom bar: quick launch + hint always stay on screen.
        if (!t.shortcuts.isEmpty()) root.addView(shortcutRow(gravity));
        if (t.showHint) {
            TextView hint = text(12, t.metaText());
            hint.setGravity(Gravity.CENTER);
            hint.setSingleLine(true);
            hint.setEllipsize(TextUtils.TruncateAt.END);
            hint.setText(t.showMedia ? "Swipe up or press A / START to unlock  ·  Y: music" : "Swipe up or press A / START to unlock");
            hint.setPadding(0, dp(6), 0, 0);
            root.addView(hint, lp(MATCH, WRAP));
        }

        // Full-screen Now Playing (hidden until music plays / Y)
        if (t.showMedia) {
            nowPlayingRoot = buildNowPlaying();
            nowPlayingRoot.setVisibility(GONE);
            addView(nowPlayingRoot, new LayoutParams(MATCH, MATCH));
        }

        if (preview) {
            setNotifications(Items.sampleNotifications(getContext()));
            setMedia(Items.sampleMedia(getContext()));
            if (battery != null) battery.setText("82%");
            setCalendar("Dentist · 3:00 PM");
            setWeather("⛅ 41°F Partly cloudy  H 44° L 30°  ·  Madison");
            if (batteryDetailsLine != null) { batteryDetailsLine.setText("Battery 88°F · Good · 4.12 V"); batteryDetailsLine.setVisibility(VISIBLE); }
        } else {
            refreshNotifications();
            refreshMedia();
        }
    }

    // ---------------------------------------------------------------- clock + info

    private View clockBlock(float scale, int gravity) {
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(gravity);
        int size = Math.round(t.clockSize * scale);
        Typeface tf = font(t.clockFont);
        String h12 = t.seconds ? "h:mm:ss" : "h:mm", h24 = t.seconds ? "HH:mm:ss" : "HH:mm";

        switch (t.clockStyle) {
            case Theme.CLOCK_ANALOG:
            case Theme.CLOCK_IMAGE: {
                int px = dp(size * 2.1f);
                View a = t.clockStyle == Theme.CLOCK_IMAGE
                        ? new ImageClockView(getContext(), t.clockColor(), t.accent, t.cardColor(), t.seconds)
                        : new AnalogClockView(getContext(), t.clockColor(), t.accent, t.cardColor(), t.seconds);
                LinearLayout.LayoutParams l = lp(px, px);
                l.gravity = gravity;
                l.bottomMargin = dp(6);
                box.addView(a, l);
                break;
            }
            case Theme.CLOCK_STACKED:
                box.addView(clockText(t.hourFormat == 2 ? "HH" : "hh", t.hourFormat == 1 ? "hh" : "HH", size, tf, gravity, t.clockColor()));
                box.addView(clockText("mm", "mm", size, tf, gravity, t.accent));
                break;
            case Theme.CLOCK_SMALL:
                box.addView(clockText(h12, h24, Math.round(size * 0.55f), tf, gravity, t.clockColor()));
                break;
            default:
                box.addView(clockText(h12, h24, size, tf, gravity, t.clockColor()));
        }

        LinearLayout sub = new LinearLayout(getContext());
        sub.setGravity(gravity | Gravity.CENTER_VERTICAL);
        if (t.showDate) {
            TextClock date = new TextClock(getContext());
            date.setFormat12Hour("EEEE, MMMM d");
            date.setFormat24Hour("EEEE, MMMM d");
            date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15 * t.textScale / 100f);
            date.setTextColor(t.subText());
            date.setTypeface(font(t.textFont));
            sub.addView(date);
        }
        if (t.showBattery) {
            battery = text(15, t.subText());
            battery.setPadding(t.showDate ? dp(12) : 0, 0, 0, 0);
            sub.addView(battery);
        }
        box.addView(sub, lp(MATCH, WRAP));

        infoBox = new LinearLayout(getContext());
        infoBox.setOrientation(LinearLayout.VERTICAL);
        infoBox.setGravity(gravity);
        if (t.showMessage && !TextUtils.isEmpty(t.message)) {
            TextView msg = text(13, t.accent);
            msg.setText(t.message);
            msg.setGravity(gravity);
            msg.setPadding(0, dp(3), 0, 0);
            infoBox.addView(msg, lp(MATCH, WRAP));
        }
        calendarLine = infoLine(gravity);
        weatherLine = infoLine(gravity);
        batteryDetailsLine = infoLine(gravity);
        chargingLine = bold(text(16, t.accent));
        chargingLine.setGravity(gravity);
        chargingLine.setVisibility(GONE);
        infoBox.addView(chargingLine, lp(MATCH, WRAP));
        chargingBar = new LinearLayout(getContext());
        chargingBar.setBackground(rounded(Theme.withAlpha(t.text, 20), dp(3), 0));
        chargingFill = new View(getContext());
        chargingFill.setBackground(rounded(t.accent, dp(3), 0));
        chargingRest = new View(getContext());
        chargingBar.addView(chargingFill, new LinearLayout.LayoutParams(0, MATCH, 50));
        chargingBar.addView(chargingRest, new LinearLayout.LayoutParams(0, MATCH, 50));
        chargingBar.setVisibility(GONE);
        LinearLayout.LayoutParams cb = lp(dp(160), dp(5));
        cb.gravity = gravity;
        cb.topMargin = dp(3);
        infoBox.addView(chargingBar, cb);
        LinearLayout.LayoutParams il = lp(MATCH, WRAP);
        il.bottomMargin = dp(10);
        box.addView(infoBox, il);
        return box;
    }

    private TextView infoLine(int gravity) {
        TextView tv = text(13, t.subText());
        tv.setGravity(gravity);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        tv.setPadding(0, dp(2), 0, 0);
        tv.setVisibility(GONE);
        infoBox.addView(tv, lp(MATCH, WRAP));
        return tv;
    }

    private TextClock clockText(String f12, String f24, int sp, Typeface tf, int gravity, int color) {
        TextClock c = new TextClock(getContext());
        String a = t.hourFormat == 2 ? f24 : f12;
        String b = t.hourFormat == 1 ? f12 : f24;
        c.setFormat12Hour(t.hourFormat == 0 ? f12 : a);
        c.setFormat24Hour(t.hourFormat == 0 ? f24 : b);
        c.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        c.setTextColor(color);
        c.setTypeface(tf);
        c.setGravity(gravity);
        c.setIncludeFontPadding(false);
        c.setLineSpacing(0, 0.9f);
        c.setLayoutParams(lp(MATCH, WRAP));
        return c;
    }

    void setCalendar(String s) {
        calendarText = s;
        if (calendarLine == null) return;
        boolean show = t.showCalendar && !TextUtils.isEmpty(s);
        calendarLine.setText(show ? "📅 " + s : "");
        calendarLine.setVisibility(show ? VISIBLE : GONE);
    }

    void setWeather(String s) {
        weatherText = s;
        if (weatherLine == null) return;
        boolean show = t.showWeather && !TextUtils.isEmpty(s);
        weatherLine.setText(show ? s : "");
        weatherLine.setVisibility(show ? VISIBLE : GONE);
    }

    // ---------------------------------------------------------------- quick launch

    private View shortcutRow(int gravity) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(gravity == Gravity.START ? Gravity.START : Gravity.CENTER_HORIZONTAL);
        PackageManager pm = getContext().getPackageManager();
        for (String pkg : t.shortcuts) {
            Drawable icon = Items.icon(pm, pkg);
            if (icon == null) continue;
            FrameLayout chip = new FrameLayout(getContext());
            chip.setBackground(cardBg(dp(t.radius + 6)));
            chip.setPadding(dp(9), dp(9), dp(9), dp(9));
            chip.setFocusable(!preview);
            chip.setClickable(!preview);
            chip.setContentDescription(Items.label(pm, pkg));
            if (!preview) chip.setOnClickListener(v -> { if (actions != null) actions.launch(pkg); });
            ImageView iv = new ImageView(getContext());
            iv.setImageDrawable(icon);
            chip.addView(iv, new FrameLayout.LayoutParams(dp(34), dp(34)));
            LinearLayout.LayoutParams l = lp(WRAP, WRAP);
            l.rightMargin = dp(8);
            row.addView(chip, l);
        }
        LinearLayout.LayoutParams l = lp(MATCH, WRAP);
        l.topMargin = dp(6);
        row.setLayoutParams(l);
        return row;
    }

    // ---------------------------------------------------------------- music card

    private View mediaBlock(boolean compact) {
        mediaCard = new LinearLayout(getContext());
        mediaCard.setOrientation(LinearLayout.VERTICAL);
        mediaCard.setPadding(dp(8), dp(8), dp(8), dp(8));
        mediaCard.setBackground(cardBg(dp(t.radius + 2)));
        mediaCard.setFocusable(!preview);
        mediaCard.setClickable(!preview);
        if (!preview) mediaCard.setOnClickListener(v -> { if (actions != null && media != null) actions.openMedia(media); });

        int style = t.mediaStyle;
        boolean centered = t.mediaTextCenter;
        int coverBase = style == Theme.MEDIA_COVER ? (compact ? 64 : 84) : style == Theme.MEDIA_MINIMAL ? 40 : 48;
        int cover = Math.round(coverBase * t.coverSize / 100f);
        int btn = compact ? 34 : (style == Theme.MEDIA_COVER ? 38 : 40);

        // cover art with the app's icon in the corner
        FrameLayout artBox = new FrameLayout(getContext());
        mediaArt = new ImageView(getContext());
        mediaArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mediaArt.setClipToOutline(true);
        mediaArt.setBackground(rounded(Theme.withAlpha(t.text, 15), dp(Math.max(4, Math.min(t.radius, 18) - 2)), 0));
        artBox.addView(mediaArt, new FrameLayout.LayoutParams(dp(cover), dp(cover)));
        mediaAppIcon = new ImageView(getContext());
        int iconSize = style == Theme.MEDIA_COVER ? 20 : 16;
        artBox.addView(mediaAppIcon, new FrameLayout.LayoutParams(dp(iconSize), dp(iconSize), Gravity.BOTTOM | Gravity.END));

        // title + artist
        LinearLayout txt = new LinearLayout(getContext());
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.setGravity(centered ? Gravity.CENTER_HORIZONTAL : Gravity.START);
        float titleSp = style == Theme.MEDIA_COVER ? (compact ? 15 : 17) : 14;
        mediaTitle = bold(text(titleSp, t.text));
        mediaTitle.setGravity(centered ? Gravity.CENTER_HORIZONTAL : Gravity.START);
        mediaTitle.setEllipsize(TextUtils.TruncateAt.END);
        if (style == Theme.MEDIA_COVER) mediaTitle.setMaxLines(2); else mediaTitle.setSingleLine(true);
        mediaArtist = text(style == Theme.MEDIA_COVER ? 13 : 12, t.subText());
        mediaArtist.setGravity(centered ? Gravity.CENTER_HORIZONTAL : Gravity.START);
        mediaArtist.setSingleLine(true);
        mediaArtist.setEllipsize(TextUtils.TruncateAt.END);
        txt.addView(mediaTitle, lp(MATCH, WRAP));
        txt.addView(mediaArtist, lp(MATCH, WRAP));

        // controls
        LinearLayout buttons = new LinearLayout(getContext());
        buttons.setGravity(centered || style != Theme.MEDIA_COVER ? Gravity.CENTER : Gravity.START | Gravity.CENTER_VERTICAL);
        playButton = mediaButton(android.R.drawable.ic_media_play, btn, v -> { if (actions != null) actions.playPause(); });
        if (style != Theme.MEDIA_MINIMAL) {
            buttons.addView(mediaButton(android.R.drawable.ic_media_previous, btn, v -> { if (actions != null) actions.previous(); }));
            buttons.addView(playButton);
            buttons.addView(mediaButton(android.R.drawable.ic_media_next, btn, v -> { if (actions != null) actions.next(); }));
            if (!(compact && style == Theme.MEDIA_COVER)) // no room for the expand button there
                buttons.addView(mediaButton(android.R.drawable.ic_menu_crop, btn, v -> toggleNowPlaying()));
        } else {
            buttons.addView(playButton);
        }

        if (t.mediaProgress && style != Theme.MEDIA_MINIMAL) {
            mediaElapsed = text(11, t.metaText());
            mediaTotal = text(11, t.metaText());
            mediaSeek = seekBar();
        }

        if (style == Theme.MEDIA_COVER) {
            // [ big cover | title / artist (centered) / controls / progress ]
            LinearLayout row = new LinearLayout(getContext());
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(artBox, lp(dp(cover), dp(cover)));
            LinearLayout right = new LinearLayout(getContext());
            right.setOrientation(LinearLayout.VERTICAL);
            right.setGravity(Gravity.CENTER_VERTICAL);
            right.setPadding(dp(10), 0, 0, 0);
            right.addView(txt, lp(MATCH, WRAP));
            LinearLayout.LayoutParams bl = lp(MATCH, WRAP);
            bl.topMargin = dp(4);
            right.addView(buttons, bl);
            if (mediaSeek != null) right.addView(progressRow(), lp(MATCH, WRAP));
            row.addView(right, new LinearLayout.LayoutParams(0, WRAP, 1f));
            mediaCard.addView(row, lp(MATCH, WRAP));
        } else if (style == Theme.MEDIA_MINIMAL) {
            LinearLayout row = new LinearLayout(getContext());
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.addView(artBox, lp(dp(cover), dp(cover)));
            txt.setPadding(dp(10), 0, dp(6), 0);
            row.addView(txt, new LinearLayout.LayoutParams(0, WRAP, 1f));
            row.addView(buttons);
            mediaCard.addView(row, lp(MATCH, WRAP));
        } else { // classic
            LinearLayout top = new LinearLayout(getContext());
            top.setGravity(Gravity.CENTER_VERTICAL);
            top.addView(artBox, lp(dp(cover + 2), dp(cover + 2)));
            txt.setPadding(dp(10), 0, dp(6), 0);
            top.addView(txt, new LinearLayout.LayoutParams(0, WRAP, 1f));
            if (compact) {
                mediaCard.addView(top, lp(MATCH, WRAP));
                LinearLayout.LayoutParams bl = lp(MATCH, WRAP);
                bl.topMargin = dp(6);
                mediaCard.addView(buttons, bl);
            } else {
                LinearLayout row = new LinearLayout(getContext());
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.addView(top, new LinearLayout.LayoutParams(0, WRAP, 1f));
                row.addView(buttons);
                mediaCard.addView(row, lp(MATCH, WRAP));
            }
            if (mediaSeek != null) {
                LinearLayout.LayoutParams pl = lp(MATCH, WRAP);
                pl.topMargin = dp(2);
                mediaCard.addView(progressRow(), pl);
            }
        }
        LinearLayout.LayoutParams l = lp(MATCH, WRAP);
        l.bottomMargin = dp(8);
        mediaCard.setLayoutParams(l);
        mediaCard.setVisibility(GONE);
        return mediaCard;
    }

    private View progressRow() {
        LinearLayout prog = new LinearLayout(getContext());
        prog.setGravity(Gravity.CENTER_VERTICAL);
        prog.addView(mediaElapsed);
        prog.addView(mediaSeek, new LinearLayout.LayoutParams(0, dp(24), 1f));
        prog.addView(mediaTotal);
        return prog;
    }

    private SeekBar seekBar() {
        SeekBar s = new SeekBar(getContext());
        s.setMax(1000);
        s.setFocusable(!preview);
        s.setEnabled(!preview);
        if (Build.VERSION.SDK_INT >= 21) {
            s.getProgressDrawable().setColorFilter(t.accent, PorterDuff.Mode.SRC_IN);
            s.getThumb().setColorFilter(t.accent, PorterDuff.Mode.SRC_IN);
        }
        s.setKeyProgressIncrement(20);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) {
                if (fromUser && !seeking && media != null && media.duration > 0 && actions != null) {
                    actions.seek(media.duration * p / 1000);   // D-pad left/right
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { seeking = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) {
                seeking = false;
                if (media != null && media.duration > 0 && actions != null) actions.seek(media.duration * sb.getProgress() / 1000);
            }
        });
        return s;
    }

    private ImageButton mediaButton(int icon, int sizeDp, View.OnClickListener click) {
        ImageButton b = new ImageButton(getContext());
        b.setImageResource(icon);
        b.setColorFilter(Color.WHITE);
        b.setBackground(cardBg(dp(sizeDp / 2f)));
        b.setFocusable(!preview);
        b.setOnClickListener(click);
        b.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams l = lp(dp(sizeDp), dp(sizeDp));
        l.leftMargin = dp(4);
        b.setLayoutParams(l);
        return b;
    }

    // ---------------------------------------------------------------- now playing (full screen)

    private FrameLayout buildNowPlaying() {
        FrameLayout np = new FrameLayout(getContext());
        np.setBackgroundColor(Theme.withAlpha(Color.BLACK, Ui.light(t.bg1) ? 62 : 40)); // keep white text readable on light themes
        np.setClickable(true); // eat touches meant for the screen below

        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setPadding(dp(20), dp(12), dp(20), dp(12));
        np.addView(col, new LayoutParams(MATCH, MATCH));

        LinearLayout topBar = new LinearLayout(getContext());
        topBar.setGravity(Gravity.CENTER_VERTICAL);
        TextClock clock = new TextClock(getContext());
        clock.setFormat12Hour("h:mm");
        clock.setFormat24Hour("HH:mm");
        clock.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18 * t.textScale / 100f);
        clock.setTextColor(Color.WHITE);
        clock.setTypeface(t.clockFont == Theme.FONT_NUNITO ? Ui.nunito(getContext(), 800) : Typeface.create(font(t.clockFont), Typeface.BOLD));
        topBar.addView(clock, new LinearLayout.LayoutParams(0, WRAP, 1f));
        // Minimize: back to the normal lock screen (same as Y / B)
        LinearLayout minimize = new LinearLayout(getContext());
        minimize.setGravity(Gravity.CENTER_VERTICAL);
        minimize.setPadding(dp(10), dp(6), dp(14), dp(6));
        StateListDrawable mb = new StateListDrawable();
        mb.addState(new int[]{android.R.attr.state_focused}, rounded(Theme.withAlpha(Color.WHITE, 35), dp(18), Color.WHITE));
        mb.addState(new int[]{}, rounded(Theme.withAlpha(Color.WHITE, 16), dp(18), 0));
        minimize.setBackground(mb);
        minimize.setFocusable(!preview);
        minimize.setClickable(!preview);
        minimize.setContentDescription("Minimize player");
        ImageView chevron = new ImageView(getContext());
        chevron.setImageResource(R.drawable.ic_collapse);
        chevron.setColorFilter(Color.WHITE);
        minimize.addView(chevron, new LinearLayout.LayoutParams(dp(20), dp(20)));
        TextView ml = bold(text(13, Color.WHITE));
        ml.setText("Minimize");
        ml.setPadding(dp(4), 0, 0, 0);
        minimize.addView(ml);
        minimize.setOnClickListener(v -> minimizeNowPlaying());
        topBar.addView(minimize);
        col.addView(topBar, lp(MATCH, WRAP));

        FrameLayout artBox = new FrameLayout(getContext());
        npArt = new ImageView(getContext());
        npArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        npArt.setClipToOutline(true);
        npArt.setBackground(rounded(Theme.withAlpha(Color.WHITE, 12), dp(18), 0));
        artBox.addView(npArt, new FrameLayout.LayoutParams(MATCH, MATCH));
        npAppIcon = new ImageView(getContext());
        FrameLayout.LayoutParams ai = new FrameLayout.LayoutParams(dp(26), dp(26), Gravity.BOTTOM | Gravity.END);
        ai.setMargins(0, 0, dp(8), dp(8));
        artBox.addView(npAppIcon, ai);
        // keep the art square: weight gives the height, the frame matches its width to it
        SquareFrame square = new SquareFrame(getContext());
        square.addView(artBox, new FrameLayout.LayoutParams(MATCH, MATCH));
        LinearLayout.LayoutParams sq = new LinearLayout.LayoutParams(WRAP, 0, 1f);
        sq.topMargin = dp(8);
        sq.bottomMargin = dp(10);
        col.addView(square, sq);

        npTitle = bold(text(20, Color.WHITE));
        npTitle.setGravity(Gravity.CENTER);
        npTitle.setSingleLine(true);
        npTitle.setEllipsize(TextUtils.TruncateAt.MARQUEE);
        npTitle.setSelected(true);
        npTitle.setMarqueeRepeatLimit(-1);
        col.addView(npTitle, lp(MATCH, WRAP));
        npArtist = text(15, 0xDDFFFFFF);
        npArtist.setGravity(Gravity.CENTER);
        npArtist.setSingleLine(true);
        npArtist.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(npArtist, lp(MATCH, WRAP));
        npAlbum = text(12, 0x99FFFFFF);
        npAlbum.setGravity(Gravity.CENTER);
        npAlbum.setSingleLine(true);
        npAlbum.setEllipsize(TextUtils.TruncateAt.END);
        col.addView(npAlbum, lp(MATCH, WRAP));

        LinearLayout prog = new LinearLayout(getContext());
        prog.setGravity(Gravity.CENTER_VERTICAL);
        npElapsed = text(12, 0xCCFFFFFF);
        npTotal = text(12, 0xCCFFFFFF);
        npSeek = seekBar();
        prog.addView(npElapsed);
        prog.addView(npSeek, new LinearLayout.LayoutParams(0, dp(28), 1f));
        prog.addView(npTotal);
        LinearLayout.LayoutParams pl = lp(MATCH, WRAP);
        pl.topMargin = dp(4);
        col.addView(prog, pl);

        LinearLayout buttons = new LinearLayout(getContext());
        buttons.setGravity(Gravity.CENTER);
        buttons.addView(mediaButton(R.drawable.ic_collapse, 44, v -> minimizeNowPlaying()));
        buttons.addView(mediaButton(android.R.drawable.ic_media_previous, 52, v -> { if (actions != null) actions.previous(); }));
        npPlay = mediaButton(android.R.drawable.ic_media_play, 64, v -> { if (actions != null) actions.playPause(); });
        buttons.addView(npPlay);
        buttons.addView(mediaButton(android.R.drawable.ic_media_next, 52, v -> { if (actions != null) actions.next(); }));
        buttons.addView(mediaButton(android.R.drawable.ic_menu_view, 44, v -> { if (actions != null && media != null) actions.openMedia(media); }));
        LinearLayout.LayoutParams bl = lp(MATCH, WRAP);
        bl.topMargin = dp(4);
        col.addView(buttons, bl);

        TextView hint = text(11, 0x88FFFFFF);
        hint.setText("Y or B: minimize  ·  A / START: unlock  ·  L1 / R1: skip");
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, dp(6), 0, 0);
        col.addView(hint, lp(MATCH, WRAP));
        return np;
    }

    /** A frame that stays square, sized by its height. */
    private static final class SquareFrame extends FrameLayout {
        SquareFrame(Context c) { super(c); }
        @Override protected void onMeasure(int w, int h) {
            int size = MeasureSpec.getSize(h);
            int maxW = MeasureSpec.getSize(w);
            if (MeasureSpec.getMode(w) != MeasureSpec.UNSPECIFIED && maxW > 0) size = Math.min(size, maxW);
            int spec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY);
            super.onMeasure(spec, spec);
        }
    }

    boolean isNowPlayingShown() {
        return nowPlayingRoot != null && nowPlayingRoot.getVisibility() == VISIBLE;
    }

    /** Y button / expand button. */
    void toggleNowPlaying() {
        if (nowPlayingRoot == null || media == null) return;
        nowPlayingOverride = !isNowPlayingShown();
        applyNowPlaying();
        if (isNowPlayingShown() && npPlay != null && !preview) npPlay.requestFocus();
    }

    /** Collapse the full-screen player back to the lock screen (stays collapsed for this song). */
    void minimizeNowPlaying() {
        if (!isNowPlayingShown()) return;
        nowPlayingOverride = false;
        applyNowPlaying();
        if (mediaCard != null && mediaCard.getVisibility() == VISIBLE && !preview) mediaCard.requestFocus();
    }

    /** Preview helper so Customize can show the Now Playing screen. */
    void forceNowPlaying(boolean on) {
        nowPlayingOverride = on;
        applyNowPlaying();
    }

    private void applyNowPlaying() {
        if (nowPlayingRoot == null) return;
        boolean auto = t.nowPlaying == 1 && media != null && media.playing;
        boolean show = media != null && (nowPlayingOverride != null ? nowPlayingOverride : auto);
        nowPlayingRoot.setVisibility(show ? VISIBLE : GONE);
        root.setVisibility(show ? INVISIBLE : VISIBLE);
        updateBackground();
    }

    // ---------------------------------------------------------------- media state

    void setMedia(Items.Media m) {
        boolean wasNull = media == null;
        media = m;
        if (m == null || wasNull) nowPlayingOverride = null;
        refreshMedia();
    }

    private void refreshMedia() {
        applyNowPlaying();
        if (mediaCard == null) return;
        if (media == null) {
            if (mediaCard.hasFocus()) mediaCard.clearFocus();
            mediaCard.setVisibility(GONE);
            return;
        }
        mediaCard.setVisibility(VISIBLE);
        mediaCard.setBackground(t.mediaTint && media.artColor != 0
                ? cardBg(dp(t.radius + 2), Theme.withAlpha(media.artColor, 88)) : cardBg(dp(t.radius + 2)));
        mediaTitle.setText(media.title);
        mediaArtist.setText(TextUtils.isEmpty(media.artist) ? media.app : media.artist);
        boolean tinted = t.mediaTint && media.artColor != 0;
        mediaTitle.setTextColor(tinted ? Color.WHITE : t.text);
        mediaArtist.setTextColor(tinted ? 0xCCFFFFFF : t.subText());
        if (media.art != null) mediaArt.setImageBitmap(media.art);
        else mediaArt.setImageDrawable(media.appIcon);
        mediaAppIcon.setImageDrawable(media.art != null ? media.appIcon : null);
        int playIcon = media.playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play;
        playButton.setImageResource(playIcon);

        if (npTitle != null) {
            npTitle.setText(media.title);
            npArtist.setText(TextUtils.isEmpty(media.artist) ? media.app : media.artist);
            npAlbum.setText(media.album == null ? "" : media.album);
            if (media.art != null) npArt.setImageBitmap(media.art);
            else npArt.setImageDrawable(media.appIcon);
            npAppIcon.setImageDrawable(media.appIcon);
            npPlay.setImageResource(playIcon);
        }
        updateProgress();
    }

    private void updateProgress() {
        if (media == null) return;
        long pos = media.positionNow(), dur = media.duration;
        int p = dur > 0 && pos >= 0 ? (int) (pos * 1000 / dur) : 0;
        boolean known = dur > 0;
        if (mediaSeek != null) {
            ((View) mediaSeek.getParent()).setVisibility(known ? VISIBLE : GONE);
            if (!seeking && !mediaSeek.isFocused()) mediaSeek.setProgress(p);
            mediaElapsed.setText(time(pos));
            mediaTotal.setText(time(dur));
        }
        if (npSeek != null) {
            npSeek.setVisibility(known ? VISIBLE : INVISIBLE);
            if (!seeking && !npSeek.isFocused()) npSeek.setProgress(p);
            npElapsed.setText(known ? time(pos) : "");
            npTotal.setText(known ? time(dur) : "");
        }
    }

    private void updateBackground() {
        if (bgImage == null) return;
        Bitmap show = null;
        boolean np = isNowPlayingShown();
        if (media != null && media.art != null && (np || (t.artBackground && media.playing))) {
            show = media.art;
        } else if (t.bgType == Theme.BG_IMAGE) {
            show = savedBackground;
        }
        boolean blur = t.bgBlur && t.blurAmount > 0;
        bgImage.setImageBitmap(show);
        bgImage.setVisibility(show == null ? GONE : VISIBLE);
        bgDim.setVisibility(show == null ? GONE : VISIBLE);
        bgDim.setBackgroundColor(Theme.withAlpha(Color.BLACK, np ? Math.max(45, t.bgDim) : t.bgDim));
        if (Build.VERSION.SDK_INT >= 31) {
            // 100% = 40 dp radius; the full-screen player blurs a bit more so its text stays readable
            float r = dp(Math.max(1, 40f * t.blurAmount / 100f * (np ? 1.4f : 1f)));
            bgImage.setRenderEffect(blur && show != null ? RenderEffect.createBlurEffect(r, r, Shader.TileMode.CLAMP) : null);
        }
    }

    // ---------------------------------------------------------------- notifications

    private View notifBlock() {
        notifContainer = new LinearLayout(getContext());
        notifContainer.setOrientation(LinearLayout.VERTICAL);
        if (notifMode == Theme.NOTIF_ICONS) {
            notifContainer.setOrientation(LinearLayout.HORIZONTAL);
            notifContainer.setGravity(t.align == 1 ? Gravity.START : Gravity.CENTER_HORIZONTAL);
            HorizontalScrollView hs = new HorizontalScrollView(getContext());
            hs.setHorizontalScrollBarEnabled(false);
            hs.setFillViewport(true);
            hs.addView(notifContainer, new FrameLayout.LayoutParams(MATCH, WRAP));
            notifScroll = null;
            return hs;
        }
        notifScroll = new ScrollView(getContext());
        notifScroll.setVerticalScrollBarEnabled(false);
        notifScroll.setFillViewport(true);
        notifScroll.addView(notifContainer);
        return notifScroll;
    }

    void setNotifications(List<Items.Notif> list) {
        notifs = list;
        refreshNotifications();
    }

    private void refreshNotifications() {
        if (notifContainer == null) return;
        notifContainer.removeAllViews();
        List<Items.Notif> shown = notifs.size() > t.maxNotifs ? notifs.subList(0, t.maxNotifs) : notifs;
        if (shown.isEmpty()) {
            if (notifMode != Theme.NOTIF_ICONS) {
                TextView empty = text(13, t.metaText());
                empty.setGravity(Gravity.CENTER);
                empty.setText("No notifications");
                notifContainer.addView(empty, lp(MATCH, dp(56)));
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (notifMode == Theme.NOTIF_ICONS) {
            Map<String, List<Items.Notif>> byApp = new LinkedHashMap<>();
            for (Items.Notif n : notifs) {
                List<Items.Notif> l = byApp.get(n.pkg);
                if (l == null) { l = new ArrayList<>(); byApp.put(n.pkg, l); }
                l.add(n);
            }
            for (List<Items.Notif> group : byApp.values()) notifContainer.addView(iconChip(group));
            return;
        }
        for (Items.Notif n : shown) {
            notifContainer.addView(notifMode == Theme.NOTIF_COMPACT ? compactRow(n, now) : card(n, now));
        }
    }

    private View card(Items.Notif n, long now) {
        LinearLayout card = new LinearLayout(getContext());
        card.setOrientation(LinearLayout.HORIZONTAL);
        card.setPadding(dp(10), dp(8), dp(10), dp(8));
        card.setBackground(cardBg(dp(t.radius)));
        clickable(card, n);

        ImageView icon = new ImageView(getContext());
        icon.setImageDrawable(n.icon);
        LinearLayout.LayoutParams il = lp(dp(28), dp(28));
        il.rightMargin = dp(10);
        il.topMargin = dp(2);
        card.addView(icon, il);

        LinearLayout col = new LinearLayout(getContext());
        col.setOrientation(LinearLayout.VERTICAL);
        TextView meta = text(11, t.metaText());
        meta.setSingleLine(true);
        meta.setText(n.app + "  ·  " + ago(n.time, now));
        col.addView(meta);
        CharSequence title = t.privacy ? "New notification" : n.title;
        if (!TextUtils.isEmpty(title)) {
            TextView tt = bold(text(14, t.text));
            tt.setSingleLine(true);
            tt.setEllipsize(TextUtils.TruncateAt.END);
            tt.setText(title);
            col.addView(tt);
        }
        if (!t.privacy && !TextUtils.isEmpty(n.text)) {
            TextView b = text(13, t.subText());
            b.setMaxLines(2);
            b.setEllipsize(TextUtils.TruncateAt.END);
            b.setText(n.text);
            col.addView(b);
        }
        card.addView(col, new LinearLayout.LayoutParams(0, WRAP, 1f));
        LinearLayout.LayoutParams l = lp(MATCH, WRAP);
        l.bottomMargin = dp(6);
        card.setLayoutParams(l);
        return card;
    }

    private View compactRow(Items.Notif n, long now) {
        LinearLayout row = new LinearLayout(getContext());
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(8), dp(5), dp(8), dp(5));
        row.setBackground(cardBg(dp(Math.min(t.radius, 10))));
        clickable(row, n);
        ImageView icon = new ImageView(getContext());
        icon.setImageDrawable(n.icon);
        LinearLayout.LayoutParams il = lp(dp(18), dp(18));
        il.rightMargin = dp(8);
        row.addView(icon, il);
        TextView tv = text(13, t.text);
        tv.setSingleLine(true);
        tv.setEllipsize(TextUtils.TruncateAt.END);
        String body = t.privacy ? "New notification"
                : (TextUtils.isEmpty(n.title) ? "" : n.title + (TextUtils.isEmpty(n.text) ? "" : " — ")) + (n.text == null ? "" : n.text);
        tv.setText(body);
        row.addView(tv, new LinearLayout.LayoutParams(0, WRAP, 1f));
        TextView time = text(11, t.metaText());
        time.setText(ago(n.time, now));
        time.setPadding(dp(8), 0, 0, 0);
        row.addView(time);
        LinearLayout.LayoutParams l = lp(MATCH, WRAP);
        l.bottomMargin = dp(4);
        row.setLayoutParams(l);
        return row;
    }

    private View iconChip(List<Items.Notif> group) {
        Items.Notif n = group.get(0);
        FrameLayout chip = new FrameLayout(getContext());
        chip.setBackground(cardBg(dp(t.radius + 6)));
        chip.setPadding(dp(10), dp(10), dp(10), dp(10));
        clickable(chip, n);
        ImageView icon = new ImageView(getContext());
        icon.setImageDrawable(n.icon);
        chip.addView(icon, new FrameLayout.LayoutParams(dp(30), dp(30)));
        if (group.size() > 1) {
            TextView badge = bold(text(10, Color.WHITE));
            badge.setText(String.valueOf(group.size()));
            badge.setGravity(Gravity.CENTER);
            badge.setBackground(rounded(t.accent, dp(9), 0));
            FrameLayout.LayoutParams bl = new FrameLayout.LayoutParams(dp(18), dp(18), Gravity.TOP | Gravity.END);
            bl.topMargin = -dp(6);
            bl.rightMargin = -dp(6);
            chip.addView(badge, bl);
        }
        LinearLayout.LayoutParams l = lp(WRAP, WRAP);
        l.rightMargin = dp(8);
        l.topMargin = dp(6);
        chip.setLayoutParams(l);
        return chip;
    }

    private void clickable(View v, Items.Notif n) {
        v.setFocusable(!preview);
        v.setClickable(!preview);
        if (!preview) v.setOnClickListener(x -> { if (actions != null) actions.open(n); });
    }

    private static CharSequence ago(long time, long now) {
        return DateUtils.getRelativeTimeSpanString(time, now, DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE);
    }

    // ---------------------------------------------------------------- battery / charging

    void setBattery(Intent i) {
        if (i == null) return;
        lastBattery = i;
        int level = Widgets.level(i);
        boolean charging = Widgets.charging(i);
        if (battery != null) battery.setText(level < 0 ? "" : level + "%" + (charging ? " ⚡" : ""));
        if (batteryDetailsLine != null) {
            String d = t.showBatteryDetails ? Widgets.batteryDetails(i, t.fahrenheit) : null;
            batteryDetailsLine.setText(d == null ? "" : d);
            batteryDetailsLine.setVisibility(d == null ? GONE : VISIBLE);
        }
        if (chargingLine != null) {
            boolean show = t.chargingInfo && charging && level >= 0;
            chargingLine.setVisibility(show ? VISIBLE : GONE);
            chargingBar.setVisibility(show ? VISIBLE : GONE);
            if (show) {
                String full = level >= 100 ? "Fully charged" : Widgets.timeToFull(getContext());
                chargingLine.setText("⚡ Charging " + level + "%" + (full == null ? "" : "  ·  " + full));
                int lv = Math.max(2, Math.min(100, level));
                ((LinearLayout.LayoutParams) chargingFill.getLayoutParams()).weight = lv;
                ((LinearLayout.LayoutParams) chargingRest.getLayoutParams()).weight = 100 - lv;
                chargingBar.requestLayout();
            }
        }
    }
}
