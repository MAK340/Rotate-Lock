package com.mk.rotatelock;

import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.graphics.RenderEffect;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.BatteryManager;
import android.os.Build;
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
    }

    private final Theme t;
    private final boolean preview;
    private final Actions actions;

    private ImageView bgImage;
    private View bgDim;
    private Bitmap savedBackground;
    private LinearLayout root;
    private LinearLayout notifContainer;
    private ScrollView notifScroll;
    private LinearLayout mediaCard;
    private ImageView mediaArt;
    private TextView mediaTitle, mediaArtist;
    private ImageButton playButton;
    private TextView battery;

    private List<Items.Notif> notifs = new ArrayList<>();
    private Items.Media media;

    LockView(Context c, Theme theme, boolean preview, Actions actions) {
        super(c);
        this.t = theme;
        this.preview = preview;
        this.actions = actions;
        build();
    }

    ScrollView notificationScroll() { return notifScroll; }
    View contentRoot() { return root; }

    // ---------------------------------------------------------------- helpers

    private int dp(float v) {
        return Math.round(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private TextView text(float sp, int color) {
        TextView tv = new TextView(getContext());
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        tv.setTextColor(color);
        return tv;
    }

    private Drawable cardBg(float radius) {
        StateListDrawable s = new StateListDrawable();
        s.addState(new int[]{android.R.attr.state_focused}, rounded(Theme.withAlpha(t.card, Math.min(100, t.cardAlpha + 20)), radius, t.accent));
        s.addState(new int[]{android.R.attr.state_pressed}, rounded(Theme.withAlpha(t.card, Math.min(100, t.cardAlpha + 14)), radius, 0));
        s.addState(new int[]{}, rounded(t.cardColor(), radius, 0));
        return s;
    }

    private GradientDrawable rounded(int color, float radius, int stroke) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radius);
        if (stroke != 0) g.setStroke(dp(2), stroke);
        return g;
    }

    static Typeface font(int f) {
        switch (f) {
            case 1: return Typeface.create("sans-serif", Typeface.NORMAL);
            case 2: return Typeface.create("sans-serif", Typeface.BOLD);
            case 3: return Typeface.create("sans-serif-condensed", Typeface.BOLD);
            case 4: return Typeface.create(Typeface.SERIF, Typeface.NORMAL);
            case 5: return Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL);
            default: return Typeface.create("sans-serif-light", Typeface.NORMAL);
        }
    }

    private LinearLayout.LayoutParams lp(int w, int h) { return new LinearLayout.LayoutParams(w, h); }
    private static final int MATCH = ViewGroup.LayoutParams.MATCH_PARENT, WRAP = ViewGroup.LayoutParams.WRAP_CONTENT;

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
        bgImage = new ImageView(getContext());
        bgImage.setScaleType(ImageView.ScaleType.CENTER_CROP);
        addView(bgImage, new LayoutParams(MATCH, MATCH));
        bgDim = new View(getContext());
        bgDim.setBackgroundColor(Theme.withAlpha(Color.BLACK, t.bgDim));
        addView(bgDim, new LayoutParams(MATCH, MATCH));
        if (t.bgType == Theme.BG_IMAGE) {
            File f = Theme.backgroundFile(getContext());
            if (f.exists()) savedBackground = BitmapFactory.decodeFile(f.getAbsolutePath());
        }
        updateBackground();

        // Content
        root = new LinearLayout(getContext());
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(14), dp(18), dp(10));
        addView(root, new LayoutParams(MATCH, MATCH));

        boolean left = t.align == 1;
        int gravity = left ? Gravity.START : Gravity.CENTER_HORIZONTAL;

        if (t.layout == Theme.LAYOUT_SPLIT) {
            LinearLayout row = new LinearLayout(getContext());
            row.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout leftCol = new LinearLayout(getContext());
            leftCol.setOrientation(LinearLayout.VERTICAL);
            leftCol.setGravity(Gravity.CENTER_VERTICAL | gravity);
            leftCol.addView(clockBlock(0.72f, gravity));
            if (t.showMedia) leftCol.addView(mediaBlock(true));
            LinearLayout.LayoutParams lcl = new LinearLayout.LayoutParams(0, MATCH, 1f);
            lcl.rightMargin = dp(12);
            row.addView(leftCol, lcl);
            if (t.showNotifs) row.addView(notifBlock(), new LinearLayout.LayoutParams(0, MATCH, 1.15f));
            root.addView(row, new LinearLayout.LayoutParams(MATCH, 0, 1f));
        } else if (t.layout == Theme.LAYOUT_CENTERED) {
            root.addView(new View(getContext()), new LinearLayout.LayoutParams(MATCH, 0, 1f));
            root.addView(clockBlock(1.15f, gravity));
            if (t.showMedia) root.addView(mediaBlock(false));
            if (t.showNotifs) {
                View nb = notifBlock();
                root.addView(nb, new LinearLayout.LayoutParams(MATCH, t.notifStyle == Theme.NOTIF_ICONS ? WRAP : dp(150)));
            }
            root.addView(new View(getContext()), new LinearLayout.LayoutParams(MATCH, 0, 1f));
        } else {
            root.addView(clockBlock(1f, gravity));
            if (t.showMedia) root.addView(mediaBlock(false));
            if (t.showNotifs) root.addView(notifBlock(), new LinearLayout.LayoutParams(MATCH, 0, 1f));
            else root.addView(new View(getContext()), new LinearLayout.LayoutParams(MATCH, 0, 1f));
        }

        if (t.showHint) {
            TextView hint = text(12, t.metaText());
            hint.setGravity(Gravity.CENTER);
            hint.setText("Swipe up or press A / START to unlock");
            hint.setPadding(0, dp(6), 0, 0);
            root.addView(hint, lp(MATCH, WRAP));
        }

        if (preview) {
            setNotifications(Items.sampleNotifications(getContext()));
            setMedia(Items.sampleMedia(getContext()));
            if (battery != null) battery.setText("82%");
        } else {
            refreshNotifications();
            refreshMedia();
        }
    }

    // ---------------------------------------------------------------- clock

    private View clockBlock(float scale, int gravity) {
        LinearLayout box = new LinearLayout(getContext());
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(gravity);
        int size = Math.round(t.clockSize * scale);
        Typeface tf = font(t.clockFont);
        String h12 = t.seconds ? "h:mm:ss" : "h:mm", h24 = t.seconds ? "HH:mm:ss" : "HH:mm";

        switch (t.clockStyle) {
            case Theme.CLOCK_ANALOG: {
                int px = dp(size * 2.1f);
                AnalogClockView a = new AnalogClockView(getContext(), t.clockColor(), t.accent, t.cardColor(), t.seconds);
                LinearLayout.LayoutParams l = lp(px, px);
                l.gravity = gravity;
                l.bottomMargin = dp(6);
                box.addView(a, l);
                break;
            }
            case Theme.CLOCK_STACKED: {
                box.addView(clockText(t.hourFormat == 2 ? "HH" : "hh", t.hourFormat == 1 ? "hh" : "HH", size, tf, gravity, t.clockColor()));
                TextClock m = clockText("mm", "mm", size, tf, gravity, t.accent);
                box.addView(m);
                break;
            }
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
            date.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            date.setTextColor(t.subText());
            sub.addView(date);
        }
        if (t.showBattery) {
            battery = text(15, t.subText());
            battery.setPadding(t.showDate ? dp(12) : 0, 0, 0, 0);
            sub.addView(battery);
        }
        LinearLayout.LayoutParams sl = lp(MATCH, WRAP);
        sl.bottomMargin = dp(10);
        box.addView(sub, sl);
        return box;
    }

    private TextClock clockText(String f12, String f24, int sp, Typeface tf, int gravity, int color) {
        TextClock c = new TextClock(getContext());
        String a = t.hourFormat == 2 ? f24 : f12;   // forced 24h uses 24h pattern for both
        String b = t.hourFormat == 1 ? f12 : f24;   // forced 12h uses 12h pattern for both
        c.setFormat12Hour(t.hourFormat == 0 ? f12 : a);
        c.setFormat24Hour(t.hourFormat == 0 ? f24 : b);
        c.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        c.setTextColor(color);
        c.setTypeface(tf);
        c.setGravity(gravity);
        c.setIncludeFontPadding(false);
        c.setLineSpacing(0, 0.9f);
        LinearLayout.LayoutParams l = lp(MATCH, WRAP);
        c.setLayoutParams(l);
        return c;
    }

    // ---------------------------------------------------------------- music

    private View mediaBlock(boolean compact) {
        mediaCard = new LinearLayout(getContext());
        mediaCard.setOrientation(LinearLayout.HORIZONTAL);
        mediaCard.setGravity(Gravity.CENTER_VERTICAL);
        mediaCard.setPadding(dp(8), dp(8), dp(8), dp(8));
        mediaCard.setBackground(rounded(t.cardColor(), dp(t.radius + 2), 0));
        if (compact) mediaCard.setOrientation(LinearLayout.VERTICAL);

        LinearLayout top = new LinearLayout(getContext());
        top.setGravity(Gravity.CENTER_VERTICAL);
        mediaArt = new ImageView(getContext());
        mediaArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mediaArt.setClipToOutline(true);
        mediaArt.setBackground(rounded(Theme.withAlpha(t.text, 15), dp(Math.max(4, t.radius - 4)), 0));
        top.addView(mediaArt, lp(dp(48), dp(48)));
        LinearLayout txt = new LinearLayout(getContext());
        txt.setOrientation(LinearLayout.VERTICAL);
        txt.setPadding(dp(10), 0, dp(6), 0);
        mediaTitle = text(14, t.text);
        mediaTitle.setTypeface(Typeface.DEFAULT_BOLD);
        mediaTitle.setSingleLine(true);
        mediaTitle.setEllipsize(TextUtils.TruncateAt.END);
        mediaArtist = text(12, t.subText());
        mediaArtist.setSingleLine(true);
        mediaArtist.setEllipsize(TextUtils.TruncateAt.END);
        txt.addView(mediaTitle);
        txt.addView(mediaArtist);
        top.addView(txt, new LinearLayout.LayoutParams(0, WRAP, 1f));

        LinearLayout buttons = new LinearLayout(getContext());
        buttons.setGravity(Gravity.CENTER);
        buttons.addView(mediaButton(android.R.drawable.ic_media_previous, v -> { if (actions != null) actions.previous(); }));
        playButton = mediaButton(android.R.drawable.ic_media_play, v -> { if (actions != null) actions.playPause(); });
        buttons.addView(playButton);
        buttons.addView(mediaButton(android.R.drawable.ic_media_next, v -> { if (actions != null) actions.next(); }));

        if (compact) {
            mediaCard.addView(top, lp(MATCH, WRAP));
            LinearLayout.LayoutParams bl = lp(MATCH, WRAP);
            bl.topMargin = dp(6);
            mediaCard.addView(buttons, bl);
        } else {
            mediaCard.addView(top, new LinearLayout.LayoutParams(0, WRAP, 1f));
            mediaCard.addView(buttons);
        }
        LinearLayout.LayoutParams l = lp(MATCH, WRAP);
        l.bottomMargin = dp(8);
        mediaCard.setLayoutParams(l);
        mediaCard.setVisibility(GONE);
        return mediaCard;
    }

    private ImageButton mediaButton(int icon, View.OnClickListener click) {
        ImageButton b = new ImageButton(getContext());
        b.setImageResource(icon);
        b.setColorFilter(t.text);
        b.setBackground(cardBg(dp(22)));
        b.setFocusable(!preview);
        b.setOnClickListener(click);
        LinearLayout.LayoutParams l = lp(dp(42), dp(42));
        l.leftMargin = dp(4);
        b.setLayoutParams(l);
        return b;
    }

    void setMedia(Items.Media m) {
        media = m;
        refreshMedia();
    }

    private void refreshMedia() {
        updateBackground();
        if (mediaCard == null) return;
        if (media == null) {
            if (mediaCard.hasFocus()) mediaCard.clearFocus();
            mediaCard.setVisibility(GONE);
            return;
        }
        mediaCard.setVisibility(VISIBLE);
        mediaTitle.setText(media.title);
        mediaArtist.setText(TextUtils.isEmpty(media.artist) ? media.app : media.artist);
        if (media.art != null) mediaArt.setImageBitmap(media.art);
        else mediaArt.setImageDrawable(media.appIcon);
        playButton.setImageResource(media.playing ? android.R.drawable.ic_media_pause : android.R.drawable.ic_media_play);
    }

    private void updateBackground() {
        if (bgImage == null) return;
        Bitmap show = null;
        boolean blur = false;
        if (t.artBackground && media != null && media.art != null && media.playing) {
            show = media.art;
            blur = true;
        } else if (t.bgType == Theme.BG_IMAGE) {
            show = savedBackground;
        }
        bgImage.setImageBitmap(show);
        bgImage.setVisibility(show == null ? GONE : VISIBLE);
        bgDim.setVisibility(show == null ? GONE : VISIBLE);
        if (Build.VERSION.SDK_INT >= 31) {
            bgImage.setRenderEffect(blur ? RenderEffect.createBlurEffect(dp(18), dp(18), Shader.TileMode.CLAMP) : null);
        }
    }

    // ---------------------------------------------------------------- notifications

    private View notifBlock() {
        notifContainer = new LinearLayout(getContext());
        notifContainer.setOrientation(LinearLayout.VERTICAL);
        if (t.notifStyle == Theme.NOTIF_ICONS) {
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
            if (t.notifStyle != Theme.NOTIF_ICONS) {
                TextView empty = text(13, t.metaText());
                empty.setGravity(Gravity.CENTER);
                empty.setText("No notifications");
                notifContainer.addView(empty, lp(MATCH, dp(56)));
            }
            return;
        }
        long now = System.currentTimeMillis();
        if (t.notifStyle == Theme.NOTIF_ICONS) {
            Map<String, List<Items.Notif>> byApp = new LinkedHashMap<>();
            for (Items.Notif n : notifs) {
                if (t.blocked.contains(n.pkg)) continue;
                List<Items.Notif> l = byApp.get(n.pkg);
                if (l == null) { l = new ArrayList<>(); byApp.put(n.pkg, l); }
                l.add(n);
            }
            for (List<Items.Notif> group : byApp.values()) notifContainer.addView(iconChip(group));
            return;
        }
        for (Items.Notif n : shown) {
            notifContainer.addView(t.notifStyle == Theme.NOTIF_COMPACT ? compactRow(n, now) : card(n, now));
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
            TextView tt = text(14, t.text);
            tt.setTypeface(Typeface.DEFAULT_BOLD);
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
            TextView badge = text(10, Color.WHITE);
            badge.setText(String.valueOf(group.size()));
            badge.setGravity(Gravity.CENTER);
            badge.setTypeface(Typeface.DEFAULT_BOLD);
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

    // ---------------------------------------------------------------- battery

    void setBattery(Intent i) {
        if (battery == null || i == null) return;
        int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
        int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
        int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
        if (level < 0 || scale <= 0) { battery.setText(""); return; }
        boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
        battery.setText((level * 100 / scale) + "%" + (charging ? " ⚡" : ""));
    }
}
