package io.instantwallet.widget;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;

/** The graph: a line, a soft fill under it, a dashed line at where it started, a dot at now. */
final class Spark {
    private Spark() {}

    static Bitmap draw(double[] points, int color, int w, int h, float dp) {
        Bitmap bmp = Bitmap.createBitmap(Math.max(w, 1), Math.max(h, 1), Bitmap.Config.ARGB_8888);
        if (points.length < 2) return bmp;
        Canvas c = new Canvas(bmp);
        double lo = points[0], hi = points[0];
        for (double v : points) { lo = Math.min(lo, v); hi = Math.max(hi, v); }
        float width = 2 * dp, pad = width + 2 * dp;
        float iw = Math.max(w - pad * 2, 1), ih = Math.max(h - pad * 2, 1);
        float[] xs = new float[points.length], ys = new float[points.length];
        for (int i = 0; i < points.length; i++) {
            xs[i] = pad + iw * i / (points.length - 1);
            ys[i] = pad + ih * (hi > lo ? (float) (1 - (points[i] - lo) / (hi - lo)) : 0.5f);
        }
        Path line = new Path();
        line.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) line.lineTo(xs[i], ys[i]);

        Path fill = new Path(line);
        fill.lineTo(xs[xs.length - 1], h);
        fill.lineTo(xs[0], h);
        fill.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, 0, 0, h, alpha(color, 0.26f), alpha(color, 0), Shader.TileMode.CLAMP));
        c.drawPath(fill, p);

        p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(alpha(color, 0.35f));
        p.setStrokeWidth(dp);
        p.setPathEffect(new DashPathEffect(new float[]{2 * dp, 3 * dp}, 0));
        c.drawLine(0, ys[0], w, ys[0], p);

        p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(line, p);

        p.setStyle(Paint.Style.FILL);
        c.drawCircle(xs[xs.length - 1], ys[ys.length - 1], width * 1.5f, p);
        return bmp;
    }

    private static int alpha(int color, float a) {
        return Color.argb(Math.round(255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }
}
