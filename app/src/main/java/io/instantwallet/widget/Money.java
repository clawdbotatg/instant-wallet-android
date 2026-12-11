package io.instantwallet.widget;

import java.math.BigDecimal;
import java.math.MathContext;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/** Dollars and percents, written the way the iPhone widgets write them. */
final class Money {
    private Money() {}

    static String usd(double v) {
        double a = Math.abs(v);
        String sign = v < 0 ? "-" : "";
        DecimalFormatSymbols us = DecimalFormatSymbols.getInstance(Locale.US);
        if (a >= 100_000) return sign + "$" + new DecimalFormat("#,##0", us).format(a);
        if (a >= 1 || a == 0) return sign + "$" + new DecimalFormat("#,##0.00", us).format(a);
        String s = new BigDecimal(a).round(new MathContext(4)).stripTrailingZeros().toPlainString();
        if (s.length() < 4) s = new DecimalFormat("0.00", us).format(a);     // $0.5 is $0.50
        return sign + "$" + s;
    }

    static String percent(double v) {
        double p = Math.abs(v * 100);
        return String.format(Locale.US, p >= 100 ? "%.0f%%" : p >= 10 ? "%.1f%%" : "%.2f%%", p);
    }

    /** ▲ 1.20% or ▼ 0.40%. */
    static String move(double v) {
        return (v < 0 ? "▼ " : "▲ ") + percent(v);
    }
}
