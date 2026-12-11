package io.instantwallet.widget;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.SystemClock;
import android.widget.RemoteViews;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import io.instantwallet.LauncherActivity;
import io.instantwallet.R;

/**
 * The Balance widget: the whole wallet in dollars, how it moved today, a graph. Wide, it lists the three
 * biggest coins too. The same widget as the iPhone app's (instant-wallet-app, Shared/WidgetViews.swift).
 * It only shows things and opens the app. It can't sign, and it holds no key.
 *
 * Read again every 30 minutes at most (res/xml/widget_balance.xml), and two minutes after the app is opened
 * (you may have just sent money).
 */
public class BalanceWidget extends AppWidgetProvider {
    static final String REFRESH = "io.instantwallet.widget.REFRESH";
    private static final ExecutorService one = Executors.newSingleThreadExecutor();

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        read(c, false);
    }

    @Override
    public void onAppWidgetOptionsChanged(Context c, AppWidgetManager m, int id, Bundle options) {
        render(c);
    }

    @Override
    public void onReceive(Context c, Intent i) {
        if (REFRESH.equals(i.getAction())) read(c, true);
        else super.onReceive(c, i);
    }

    /** Draws what is kept, then reads the wallet off the main thread and draws again. */
    private void read(Context c, boolean force) {
        final Context app = c.getApplicationContext();
        render(app);
        final PendingResult held = goAsync();
        one.execute(() -> {
            try {
                if (Data.refresh(app, force)) render(app);
            } finally {
                held.finish();
            }
        });
    }

    static int[] ids(Context c) {
        return AppWidgetManager.getInstance(c).getAppWidgetIds(new ComponentName(c, BalanceWidget.class));
    }

    /** Read now: the wallet changed. */
    static void now(Context c) {
        c.sendBroadcast(new Intent(c, BalanceWidget.class).setAction(REFRESH));
    }

    /** Read in two minutes: the app was just opened. Nothing when no widget is on the home screen. */
    public static void soon(Context c) {
        if (ids(c).length == 0) return;
        PendingIntent p = PendingIntent.getBroadcast(c, 1, new Intent(c, BalanceWidget.class).setAction(REFRESH),
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager a = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (a != null) a.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 2 * 60 * 1000L, p);
    }

    /**
     * What a tap, or the app's own icon, opens: the wallet page, told which wallet the widget shows and given
     * the number to answer with. The page offers to show its wallet on the widget when it is another one.
     * Plain when no widget is on the home screen.
     */
    public static Uri open(Context c, Uri plain, boolean tap) {
        if (ids(c).length == 0) return plain;
        String has = Store.address(c);
        Uri.Builder u = plain.buildUpon().appendQueryParameter("widget", Store.ask(c))
                .appendQueryParameter("has", has == null ? "none" : has);
        if (tap) u.appendQueryParameter("tap", "1");     // a tap on the widget asks even after "Not now"
        return u.build();
    }

    static void render(Context c) {
        AppWidgetManager m = AppWidgetManager.getInstance(c);
        int[] ids = ids(c);
        if (ids.length == 0) return;
        Data.Card card = Data.card(c);
        Intent open = new Intent(Intent.ACTION_VIEW, open(c, Uri.parse(Data.SITE + "/"), true), c, LauncherActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent tap = PendingIntent.getActivity(c, 0, open, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        float dp = c.getResources().getDisplayMetrics().density;
        for (int id : ids) {
            Bundle o = m.getAppWidgetOptions(id);
            int w = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 150);
            int h = o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 150);
            RemoteViews v = card.state == Data.Card.OK ? balance(c, card, w, h, dp) : note(c, card.state);
            v.setOnClickPendingIntent(android.R.id.background, tap);
            m.updateAppWidget(id, v);
        }
    }

    private static RemoteViews note(Context c, int state) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_note);
        boolean none = state == Data.Card.NO_WALLET;
        v.setTextViewText(R.id.title, c.getString(none ? R.string.widget_none : R.string.widget_offline));
        v.setTextViewText(R.id.words, c.getString(none ? R.string.widget_none_words : R.string.widget_offline_words));
        return v;
    }

    private static RemoteViews balance(Context c, Data.Card card, int w, int h, float dp) {
        boolean wide = w >= 250 && !card.rows.isEmpty();
        RemoteViews v = new RemoteViews(c.getPackageName(), wide ? R.layout.widget_balance_wide : R.layout.widget_balance);
        int color = c.getColor(card.change != null && card.change < 0 ? R.color.widget_down : R.color.widget_up);
        v.setTextViewText(R.id.value, card.value);
        v.setTextViewText(R.id.change, card.change == null ? "" : Money.move(card.change));
        v.setTextColor(R.id.change, color);
        // the graph fills what is left under the words: about 28dp of padding and 76dp of words
        int gw = (wide ? w / 2 : w) - 20, gh = Math.max(h - 104, 24);
        v.setImageViewBitmap(R.id.spark, Spark.draw(card.points, color, Math.round(gw * dp), Math.round(gh * dp), dp));
        if (wide) {
            v.removeAllViews(R.id.rows);
            for (Data.Row r : card.rows) {
                RemoteViews row = new RemoteViews(c.getPackageName(), R.layout.widget_row);
                row.setTextViewText(R.id.letter, r.symbol.isEmpty() ? "" : r.symbol.substring(0, 1).toUpperCase());
                row.setTextViewText(R.id.symbol, r.symbol);
                row.setTextViewText(R.id.value, r.value);
                row.setTextViewText(R.id.change, r.change == null ? "" : Money.move(r.change));
                row.setTextColor(R.id.change, c.getColor(r.change != null && r.change < 0 ? R.color.widget_down : R.color.widget_up));
                v.addView(R.id.rows, row);
            }
        }
        return v;
    }
}
