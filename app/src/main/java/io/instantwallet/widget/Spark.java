package io.instantwallet.widget;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;

/** The graph: a smooth line, a soft fill under it, a dashed line at where it started, a dot at now. */
final class Spark {
    private Spark() {}

    static void draw(Canvas c, RectF r, double[] points, int color, float dp) {
        if (points.length < 2 || r.width() < 8 * dp || r.height() < 8 * dp) return;
        points = thin(points, Math.max(Math.round(r.width() / (6 * dp)), 8));
        double lo = points[0], hi = points[0];
        for (double v : points) { lo = Math.min(lo, v); hi = Math.max(hi, v); }
        float width = 2.25f * dp, dot = 4 * dp;
        float left = r.left + width / 2, right = r.right - dot, top = r.top + dot, bottom = r.bottom - dot;
        float[] xs = new float[points.length], ys = new float[points.length];
        for (int i = 0; i < points.length; i++) {
            xs[i] = left + (right - left) * i / (points.length - 1);
            ys[i] = hi > lo ? top + (bottom - top) * (float) (1 - (points[i] - lo) / (hi - lo)) : (top + bottom) / 2;
        }
        // a smooth line: each point bends the curve, which passes through the middle of each step
        Path line = new Path();
        line.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length - 1; i++) line.quadTo(xs[i], ys[i], (xs[i] + xs[i + 1]) / 2, (ys[i] + ys[i + 1]) / 2);
        int last = xs.length - 1;
        line.lineTo(xs[last], ys[last]);

        Path fill = new Path(line);
        fill.lineTo(xs[last], r.bottom);
        fill.lineTo(xs[0], r.bottom);
        fill.close();
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.FILL);
        p.setShader(new LinearGradient(0, r.top, 0, r.bottom, alpha(color, 0.22f), alpha(color, 0), Shader.TileMode.CLAMP));
        c.drawPath(fill, p);

        p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(alpha(color, 0.35f));
        p.setStrokeWidth(dp);
        p.setPathEffect(new DashPathEffect(new float[]{2 * dp, 3 * dp}, 0));
        c.drawLine(r.left, ys[0], r.right, ys[0], p);

        p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(width);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(line, p);

        p.setStyle(Paint.Style.FILL);
        c.drawCircle(xs[last], ys[last], dot, p);
    }

    /** A coin's own small graph: the line alone. */
    static void line(Canvas c, RectF r, double[] points, int color, float dp) {
        if (points.length < 2) return;
        points = thin(points, Math.max(Math.round(r.width() / (4 * dp)), 6));
        double lo = points[0], hi = points[0];
        for (double v : points) { lo = Math.min(lo, v); hi = Math.max(hi, v); }
        Path line = new Path();
        float px = 0, py = 0;
        for (int i = 0; i < points.length; i++) {
            float x = r.left + r.width() * i / (points.length - 1);
            float y = hi > lo ? r.top + r.height() * (float) (1 - (points[i] - lo) / (hi - lo)) : r.centerY();
            if (i == 0) line.moveTo(x, y);
            else if (i == points.length - 1) line.lineTo(x, y);
            else if (i > 1) line.quadTo(px, py, (px + x) / 2, (py + y) / 2);
            if (i == 1) line.lineTo((px + x) / 2, (py + y) / 2);
            px = x;
            py = y;
        }
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setStyle(Paint.Style.STROKE);
        p.setColor(color);
        p.setStrokeWidth(1.6f * dp);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        c.drawPath(line, p);
    }

    /** At most n points: each the average of its stretch of the line. The first and the last are kept as they are. */
    private static double[] thin(double[] p, int n) {
        if (p.length <= n) return p;
        double[] out = new double[n];
        for (int i = 0; i < n; i++) {
            int from = (int) ((long) i * p.length / n), to = Math.max((int) ((long) (i + 1) * p.length / n), from + 1);
            double sum = 0;
            for (int j = from; j < to; j++) sum += p[j];
            out[i] = sum / (to - from);
        }
        out[0] = p[0];
        out[n - 1] = p[p.length - 1];
        return out;
    }

    static int alpha(int color, float a) {
        return Color.argb(Math.round(255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }
}
