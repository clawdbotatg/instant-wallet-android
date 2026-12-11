package io.instantwallet.widget;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.os.Build;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;

import io.instantwallet.R;

/**
 * How the Balance widget looks, drawn as one picture. A widget's own text can't use the wallet's font
 * (Outfit), a picture can. Three shapes, by the room there is:
 *   small — the total, how it moved today, the graph
 *   wide  — that on the left, the biggest coins on the right
 *   tall  — the total, the graph across, then the coins
 * A wallet with one coin has no list (it would be the total again): the graph gets the room.
 */
final class Draw {
    private final Context c;
    private final Canvas canvas;
    private final float dp, w, h;
    private final int ink, muted, up, down, line;
    private final Typeface bold, semi;

    private Draw(Context c, Canvas canvas, float dp, float w, float h) {
        this.c = c;
        this.canvas = canvas;
        this.dp = dp;
        this.w = w;
        this.h = h;
        ink = c.getColor(R.color.widget_ink);
        muted = c.getColor(R.color.widget_muted);
        up = c.getColor(R.color.widget_up);
        down = c.getColor(R.color.widget_down);
        line = c.getColor(R.color.widget_line);
        boolean fonts = Build.VERSION.SDK_INT >= 26;
        bold = fonts ? c.getResources().getFont(R.font.outfit_bold) : Typeface.DEFAULT_BOLD;
        semi = fonts ? c.getResources().getFont(R.font.outfit_semibold) : Typeface.DEFAULT_BOLD;
    }

    /** The widget's whole face, wDp x hDp, over its own rounded background (res/layout/widget.xml). */
    static Bitmap card(Context c, Data.Card card, int wDp, int hDp) {
        float dp = c.getResources().getDisplayMetrics().density;
        int w = Math.max(Math.round(wDp * dp), 1), h = Math.max(Math.round(hDp * dp), 1);
        Bitmap bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        Draw d = new Draw(c, new Canvas(bmp), dp, w, h);
        if (card.state != Data.Card.OK) d.note(card.state == Data.Card.NO_WALLET);
        else if (hDp >= 300 && wDp >= 250) d.tall(card);
        else if (wDp >= 250 && card.rows.size() >= 2) d.wide(card);
        else d.small(card, new RectF(0, 0, w, h));
        return bmp;
    }

    private TextPaint text(Typeface f, float size, int color) {
        TextPaint p = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        p.setTypeface(f);
        p.setTextSize(size * dp);
        p.setColor(color);
        return p;
    }

    /** Words that fit in `room`: smaller letters, down to 60%. */
    private TextPaint fit(String s, Typeface f, float size, int color, float room) {
        TextPaint p = text(f, size, color);
        float wide = p.measureText(s);
        if (wide > room && wide > 0) p.setTextSize(Math.max(size * dp * room / wide, size * dp * 0.6f));
        return p;
    }

    private int move(Double change) {
        return change != null && change < 0 ? down : up;
    }

    private Bitmap mark() {
        return BitmapFactory.decodeResource(c.getResources(), R.drawable.mark);
    }

    /** Mark, "Wallet", and "1D" at the right edge of `r`. Returns the y under it. */
    private float head(RectF r) {
        float side = 18 * dp, y = r.top;
        canvas.drawBitmap(mark(), null, new RectF(r.left, y, r.left + side, y + side), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        TextPaint p = text(semi, 13, muted);
        float base = y + side / 2 - (p.ascent() + p.descent()) / 2;
        canvas.drawText(c.getString(R.string.widget_wallet), r.left + side + 6 * dp, base, p);
        p.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(c.getString(R.string.widget_day), r.right, base, p);
        return y + side;
    }

    /** ▲ 1.20% in green or ▼ 0.40% in red, its left edge at x (or its right edge, when `right`). */
    private void change(Double change, float x, float base, float size, boolean right) {
        if (change == null) return;
        int color = move(change);
        TextPaint p = text(semi, size, color);
        String s = Money.percent(change);
        float tri = size * 0.62f * dp, gap = 3 * dp, wide = tri + gap + p.measureText(s);
        float left = right ? x - wide : x;
        Path t = new Path();
        float mid = base - size * 0.36f * dp, half = tri * 0.44f;
        if (change < 0) {
            t.moveTo(left, mid - half); t.lineTo(left + tri, mid - half); t.lineTo(left + tri / 2, mid + half);
        } else {
            t.moveTo(left, mid + half); t.lineTo(left + tri, mid + half); t.lineTo(left + tri / 2, mid - half);
        }
        t.close();
        Paint f = new Paint(Paint.ANTI_ALIAS_FLAG);
        f.setColor(color);
        canvas.drawPath(t, f);
        canvas.drawText(s, left + tri + gap, base, p);
    }

    /** The total, how it moved, the graph: in `r`, with the padding taken off here. */
    private void small(Data.Card card, RectF r) {
        float pad = 16 * dp;
        RectF in = new RectF(r.left + pad, r.top + pad, r.right - pad, r.bottom - pad);
        float y = head(in);
        TextPaint v = fit(card.value, bold, 30, ink, in.width());
        y += 8 * dp - v.ascent() * 0.82f;
        canvas.drawText(card.value, in.left, y, v);
        y += 21 * dp;
        change(card.change, in.left, y, 14, false);
        Spark.draw(canvas, new RectF(in.left, y + 8 * dp, in.right, r.bottom - 12 * dp), card.points, move(card.change), dp);
    }

    /** The small one on the left half, the coins on the right half. */
    private void wide(Data.Card card) {
        float pad = 16 * dp, mid = w / 2;
        small(card, new RectF(0, 0, mid + pad / 2, h));
        rows(card, new RectF(mid + pad, pad * 0.5f, w - pad, h - pad * 0.5f), h >= 150 * dp ? 3 : 2);
    }

    /** Where the tall shape's three buttons are, from the bottom: res/layout/widget.xml has the same numbers. */
    static final int BUTTONS_AT = 380, BUTTON_H = 60, BUTTON_GAP = 10, PAD = 16;

    /**
     * The total with its move beside it, the graph across with its high and low, every coin that fits, and
     * (with the room) Send, Receive and Swap. The coins and the buttons take what they need; the graph gets the rest.
     */
    private void tall(Data.Card card) {
        float pad = PAD * dp;
        RectF in = new RectF(pad, pad, w - pad, h - pad);
        float y = head(in);
        TextPaint v = fit(card.value, bold, 38, ink, in.width() * 0.68f);
        y += 10 * dp - v.ascent() * 0.82f;
        canvas.drawText(card.value, in.left, y, v);
        change(card.change, in.right, y, 16, true);
        float top = y + 14 * dp, bottom = in.bottom;
        if (h >= BUTTONS_AT * dp) {
            buttons(new RectF(in.left, bottom - BUTTON_H * dp, in.right, bottom));
            bottom -= (BUTTON_H + 12) * dp;
        }
        float each = 52 * dp;
        int n = Math.min(card.rows.size(), (int) ((bottom - top - 110 * dp) / each));
        float list = Math.max(n, 0) * each;
        RectF graph = new RectF(in.left, top, in.right, bottom - list - (n > 0 ? 8 * dp : 0));
        if (card.high != null && card.low != null) {
            TextPaint e = text(semi, 10.5f, muted);
            e.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText(card.high, in.right, graph.top - e.ascent(), e);
            canvas.drawText(card.low, in.right, graph.bottom - e.descent(), e);
            graph.right -= Math.max(e.measureText(card.high), e.measureText(card.low)) + 6 * dp;
        }
        Spark.draw(canvas, graph, card.points, move(card.change), dp);
        if (n > 0) rows(card, new RectF(in.left, bottom - list, in.right, bottom), n);
    }

    /** Send (green), Receive, Swap. The taps are three clear views over them (res/layout/widget.xml). */
    private void buttons(RectF r) {
        float gap = BUTTON_GAP * dp, each = (r.width() - gap * 2) / 3;
        String[] names = {c.getString(R.string.widget_send), c.getString(R.string.widget_receive), c.getString(R.string.widget_swap)};
        for (int i = 0; i < 3; i++) {
            RectF b = new RectF(r.left + (each + gap) * i, r.top, r.left + (each + gap) * i + each, r.bottom);
            Paint bg = new Paint(Paint.ANTI_ALIAS_FLAG);
            bg.setColor(i == 0 ? up : Spark.alpha(muted, 0.16f));
            canvas.drawRoundRect(b, 16 * dp, 16 * dp, bg);
            int color = i == 0 ? 0xFFFFFFFF : ink;
            TextPaint t = text(bold, 15, color);
            float wide = 18 * dp + 7 * dp + t.measureText(names[i]), x = b.centerX() - wide / 2, cy = b.centerY();
            Paint ic = new Paint(Paint.ANTI_ALIAS_FLAG);
            ic.setStyle(Paint.Style.STROKE);
            ic.setColor(color);
            ic.setStrokeWidth(2.2f * dp);
            ic.setStrokeCap(Paint.Cap.ROUND);
            ic.setStrokeJoin(Paint.Join.ROUND);
            float s = 7 * dp, cx = x + 9 * dp;
            Path p = new Path();
            if (i == 0) {            // an arrow up and to the right
                p.moveTo(cx - s, cy + s); p.lineTo(cx + s, cy - s);
                p.moveTo(cx - s * 0.2f, cy - s); p.lineTo(cx + s, cy - s); p.lineTo(cx + s, cy + s * 0.2f);
            } else if (i == 1) {     // an arrow down
                p.moveTo(cx, cy - s); p.lineTo(cx, cy + s);
                p.moveTo(cx - s * 0.8f, cy + s * 0.2f); p.lineTo(cx, cy + s); p.lineTo(cx + s * 0.8f, cy + s * 0.2f);
            } else {                 // one arrow each way
                p.moveTo(cx - s, cy - s * 0.5f); p.lineTo(cx + s, cy - s * 0.5f);
                p.moveTo(cx + s * 0.4f, cy - s * 1.1f); p.lineTo(cx + s, cy - s * 0.5f); p.lineTo(cx + s * 0.4f, cy + s * 0.1f);
                p.moveTo(cx + s, cy + s * 0.5f); p.lineTo(cx - s, cy + s * 0.5f);
                p.moveTo(cx - s * 0.4f, cy - s * 0.1f); p.lineTo(cx - s, cy + s * 0.5f); p.lineTo(cx - s * 0.4f, cy + s * 1.1f);
            }
            canvas.drawPath(p, ic);
            canvas.drawText(names[i], x + 25 * dp, cy - (t.ascent() + t.descent()) / 2, t);
        }
    }

    /** Up to `most` coins: a picture, the name, what you hold in dollars over how it moved today. */
    private void rows(Data.Card card, RectF r, int most) {
        int n = Math.max(Math.min(card.rows.size(), most), 1);
        float each = Math.min(r.height() / n, 56 * dp), side = Math.min(30 * dp, each * 0.62f);
        float top = r.top + (r.height() - each * n) / 2;
        Paint hair = new Paint();
        hair.setColor(line);
        hair.setStrokeWidth(dp);
        for (int i = 0; i < n; i++) {
            Data.Row row = card.rows.get(i);
            float y0 = top + each * i, cy = y0 + each / 2;
            if (i > 0) canvas.drawLine(r.left, y0, r.right, y0, hair);
            RectF pic = new RectF(r.left, cy - side / 2, r.left + side, cy + side / 2);
            Bitmap logo = Data.logo(c, row.logo);
            if (logo != null) {
                canvas.drawBitmap(logo, null, pic, new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
            } else {
                Paint dot = new Paint(Paint.ANTI_ALIAS_FLAG);
                dot.setColor(Spark.alpha(muted, 0.25f));
                canvas.drawOval(pic, dot);
                TextPaint l = text(bold, 14, ink);
                l.setTextAlign(Paint.Align.CENTER);
                String first = row.symbol.isEmpty() ? "" : row.symbol.substring(0, 1).toUpperCase();
                canvas.drawText(first, pic.centerX(), cy - (l.ascent() + l.descent()) / 2, l);
            }
            TextPaint v = text(bold, 15, ink);
            v.setTextAlign(Paint.Align.RIGHT);
            boolean moved = row.change != null;
            float vBase = moved ? cy - 2 * dp : cy - (v.ascent() + v.descent()) / 2;
            canvas.drawText(row.value, r.right, vBase, v);
            if (moved) change(row.change, r.right, cy + 13 * dp, 11, true);
            if (r.width() >= 300 * dp && row.points.length > 1) {
                float gx = r.left + r.width() * 0.46f;
                Spark.line(canvas, new RectF(gx, cy - 11 * dp, gx + 70 * dp, cy + 11 * dp), row.points, move(row.change), dp);
            }
            float room = (r.width() >= 300 * dp ? r.left + r.width() * 0.44f : r.right - v.measureText(row.value) - 8 * dp) - (pic.right + 9 * dp);
            TextPaint s = text(semi, 15, ink);
            String name = android.text.TextUtils.ellipsize(row.symbol, s, Math.max(room, 0), android.text.TextUtils.TruncateAt.END).toString();
            canvas.drawText(name, pic.right + 9 * dp, cy - (s.ascent() + s.descent()) / 2, s);
        }
    }

    /** No wallet picked yet, or no connection. */
    private void note(boolean none) {
        float pad = 16 * dp, side = 36 * dp;
        String title = c.getString(none ? R.string.widget_none : R.string.widget_offline);
        String words = c.getString(none ? R.string.widget_none_words : R.string.widget_offline_words);
        TextPaint t = text(bold, 16, ink), s = text(semi, 12.5f, muted);
        int room = Math.max(Math.round(w - pad * 2), 1);
        StaticLayout body = Build.VERSION.SDK_INT >= 23
                ? StaticLayout.Builder.obtain(words, 0, words.length(), s, room).setLineSpacing(2 * dp, 1).setMaxLines(3).build()
                : new StaticLayout(words, s, room, Layout.Alignment.ALIGN_NORMAL, 1, 2 * dp, false);
        float all = side + 10 * dp + (t.descent() - t.ascent()) + 4 * dp + body.getHeight();
        float y = Math.max((h - all) / 2, pad * 0.75f);
        canvas.drawBitmap(mark(), null, new RectF(pad, y, pad + side, y + side), new Paint(Paint.FILTER_BITMAP_FLAG | Paint.ANTI_ALIAS_FLAG));
        y += side + 10 * dp - t.ascent();
        canvas.drawText(title, pad, y, t);
        canvas.save();
        canvas.translate(pad, y + t.descent() + 4 * dp);
        body.draw(canvas);
        canvas.restore();
    }
}
