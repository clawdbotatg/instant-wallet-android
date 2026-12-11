package io.instantwallet.widget;

import android.content.Context;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.TreeSet;

/**
 * Where the widgets get their numbers. The same two reads the iPhone widgets make (its Shared/WidgetData.swift):
 *   - coins and dollars: the site's /api/portfolio, the 40 biggest coins and the total of all of them
 *   - the graph: the site's /api/price/history (past prices; no wallet address is sent)
 * The total's graph is today's coins at past prices. It is not a record of past balances.
 */
final class Data {
    private Data() {}

    static final String SITE = "https://instantwallet.io";
    /** How long a read is good for. */
    static final long FRESH = 10 * 60 * 1000L;

    /** One coin, summed over every network it is held on. */
    static final class Coin {
        String symbol, key, logo;
        double amount, usd;
        Double price;
        boolean stable;
    }

    static final class Snapshot {
        String address;
        long at;
        double total;
        List<Coin> coins = new ArrayList<>();
    }

    static final class Row {
        String symbol, value, logo;
        Double change;
        double[] points = new double[0];
    }

    /** What a widget draws. */
    static final class Card {
        static final int OK = 0, NO_WALLET = 1, NO_DATA = 2;
        int state = OK;
        String value = "";
        Double change;
        double[] points = new double[0];
        String low, high;
        List<Row> rows = new ArrayList<>();
    }

    // ---- reads

    private static String get(String path) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(SITE + path).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(8000);
            if (c.getResponseCode() != 200) return null;
            try (InputStream in = c.getInputStream()) {
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                for (int n; (n = in.read(b)) > 0; ) out.write(b, 0, n);
                return out.toString("UTF-8");
            }
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private static double total(JSONObject p) {
        if (!p.isNull("totalUsd")) return p.optDouble("totalUsd", 0);
        double t = 0;
        JSONArray a = p.optJSONArray("assets");
        for (int i = 0; a != null && i < a.length(); i++) t += a.optJSONObject(i).optDouble("usd", 0);
        return t;
    }

    /** A network didn't answer, and it matters: there is no read yet, or the total fell by a tenth. */
    private static boolean shortRead(JSONObject p, Snapshot old) {
        JSONArray late = p.optJSONArray("late");
        if (late == null || late.length() == 0) return false;
        if (old == null || System.currentTimeMillis() - old.at > 6 * 3600 * 1000L) return old == null;
        return total(p) < old.total * 0.9;
    }

    private static JSONObject portfolio(String address) {
        try {
            String s = get("/api/portfolio?address=" + URLEncoder.encode(address, "UTF-8") + "&top=40");
            return s == null ? null : new JSONObject(s);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * Reads the wallet again and keeps it. False when nothing new was kept (no connection, or a read still
     * younger than FRESH and not forced). A network that didn't answer is asked once more; if it still
     * doesn't, the last good read stays.
     */
    static boolean refresh(Context c, boolean force) {
        String address = Store.address(c);
        if (address == null) return false;
        Snapshot old = snapshot(c);
        if (!force && old != null && System.currentTimeMillis() - old.at < FRESH && history(c, old) != null) return false;
        JSONObject p = portfolio(address);
        if (p == null) return false;
        if (shortRead(p, old)) {
            try { Thread.sleep(1500); } catch (InterruptedException ignored) {}
            JSONObject again = portfolio(address);
            if (again != null) p = again;
            if (shortRead(p, old) && old != null) return false;
        }
        try {
            Snapshot s = new Snapshot();
            s.address = address;
            s.at = System.currentTimeMillis();
            s.total = total(p);
            s.coins = merge(p.optJSONArray("assets"));
            if (!address.equals(Store.address(c))) return false;     // the wallet changed while we read
            Store.box(c).edit().putString("snapshot", pack(s)).apply();
            readHistory(c, s);
            for (int i = 0; i < s.coins.size() && i < 8; i++) readLogo(c, s.coins.get(i).logo);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private static boolean near(Double a, Double b) {
        if (a == null || b == null || a <= 0 || b <= 0) return false;
        return Math.abs(a - b) / Math.max(a, b) < 0.02;
    }

    /**
     * One row per coin: the same symbol at the same price (2%) on several networks is one coin.
     * A same-named coin at another price is a different coin (often a fake) and keeps its own row.
     */
    private static List<Coin> merge(JSONArray assets) {
        List<JSONObject> all = new ArrayList<>();
        for (int i = 0; assets != null && i < assets.length(); i++) all.add(assets.optJSONObject(i));
        Collections.sort(all, (x, y) -> Double.compare(y.optDouble("usd", 0), x.optDouble("usd", 0)));
        List<Coin> out = new ArrayList<>();
        for (JSONObject a : all) {
            double usd = a.optDouble("usd", 0);
            double amount;
            try { amount = Double.parseDouble(a.optString("formatted")); } catch (Exception e) { continue; }
            if (usd < 0.01) continue;
            Double price = a.isNull("price") ? null : a.optDouble("price");
            String sym = a.optString("symbol").toUpperCase();
            Coin same = null;
            for (Coin o : out) if (o.symbol.toUpperCase().equals(sym) && near(o.price, price)) { same = o; break; }
            if (same != null) {
                same.amount += amount;
                same.usd += usd;
                continue;
            }
            String token = a.optString("asset").toLowerCase();
            Coin k = new Coin();
            k.symbol = a.optString("symbol");
            k.amount = amount;
            k.usd = usd;
            k.price = price;
            k.logo = a.isNull("logo") ? null : a.optString("logo");
            k.key = a.optInt("chainId") + ":" + (token.equals("0x0000000000000000000000000000000000000000") ? "eth" : token);
            k.stable = sym.matches("^(USDC|USDT|DAI|USDBC|USDS|PYUSD|XDAI)$");
            out.add(k);
        }
        Collections.sort(out, (x, y) -> Double.compare(y.usd, x.usd));
        return out;
    }

    // ---- coin pictures

    private static File logoFile(Context c, String url) {
        long h = 0xcbf29ce484222325L;     // FNV-1a
        for (byte x : url.getBytes()) h = (h ^ (x & 0xff)) * 0x100000001b3L;
        return new File(new File(c.getCacheDir(), "coin-pictures"), Long.toHexString(h) + ".png");
    }

    private static String logoUrl(String path) {
        if (path == null || path.isEmpty()) return null;
        String url = path.startsWith("/") ? SITE + path : path;
        return url.startsWith("https://") ? url : null;
    }

    /** A coin's picture, small and round, kept on the phone for 30 days so a refresh downloads none. */
    private static void readLogo(Context c, String path) {
        String url = logoUrl(path);
        if (url == null) return;
        File f = logoFile(c, url);
        if (f.exists() && System.currentTimeMillis() - f.lastModified() < 30L * 86_400_000) return;
        HttpURLConnection con = null;
        try {
            con = (HttpURLConnection) new URL(url).openConnection();
            con.setConnectTimeout(6000);
            con.setReadTimeout(6000);
            if (con.getResponseCode() != 200) return;
            Bitmap raw;
            try (InputStream in = con.getInputStream()) { raw = BitmapFactory.decodeStream(in); }
            if (raw == null) return;
            int side = 96;
            Bitmap out = Bitmap.createBitmap(side, side, Bitmap.Config.ARGB_8888);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
            BitmapShader sh = new BitmapShader(Bitmap.createScaledBitmap(raw, side, side, true), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
            p.setShader(sh);
            new Canvas(out).drawCircle(side / 2f, side / 2f, side / 2f, p);
            f.getParentFile().mkdirs();
            try (FileOutputStream o = new FileOutputStream(f)) { out.compress(Bitmap.CompressFormat.PNG, 100, o); }
        } catch (Exception ignored) {
        } finally {
            if (con != null) con.disconnect();
        }
    }

    /** The kept picture, or null (the row draws the coin's first letter). No network. */
    static Bitmap logo(Context c, String path) {
        String url = logoUrl(path);
        if (url == null) return null;
        File f = logoFile(c, url);
        return f.exists() ? BitmapFactory.decodeFile(f.getPath()) : null;
    }

    // ---- kept on the phone

    private static String pack(Snapshot s) throws Exception {
        JSONArray coins = new JSONArray();
        for (Coin k : s.coins) {
            JSONObject o = new JSONObject().put("symbol", k.symbol).put("key", k.key).put("amount", k.amount)
                    .put("usd", k.usd).put("stable", k.stable);
            if (k.price != null) o.put("price", k.price);
            if (k.logo != null) o.put("logo", k.logo);
            coins.put(o);
        }
        return new JSONObject().put("address", s.address).put("at", s.at).put("total", s.total).put("coins", coins).toString();
    }

    /** The last good read of the wallet the widgets show, or null. */
    static Snapshot snapshot(Context c) {
        String address = Store.address(c), raw = Store.box(c).getString("snapshot", null);
        if (address == null || raw == null) return null;
        try {
            JSONObject o = new JSONObject(raw);
            if (!address.equalsIgnoreCase(o.optString("address"))) return null;
            Snapshot s = new Snapshot();
            s.address = address;
            s.at = o.optLong("at");
            s.total = o.optDouble("total", 0);
            JSONArray coins = o.optJSONArray("coins");
            for (int i = 0; coins != null && i < coins.length(); i++) {
                JSONObject j = coins.getJSONObject(i);
                Coin k = new Coin();
                k.symbol = j.optString("symbol");
                k.key = j.optString("key");
                k.amount = j.optDouble("amount", 0);
                k.usd = j.optDouble("usd", 0);
                k.price = j.has("price") ? j.optDouble("price") : null;
                k.stable = j.optBoolean("stable");
                k.logo = j.has("logo") ? j.optString("logo") : null;
                s.coins.add(k);
            }
            return s;
        } catch (Exception e) {
            return null;
        }
    }

    /** The coins whose past prices are asked for: 12 at most; a stable coin is a flat line and isn't asked. */
    private static String keys(Snapshot s) {
        TreeSet<String> keys = new TreeSet<>();
        int n = 0;
        for (Coin k : s.coins) {
            if (k.stable) continue;
            if (n++ >= 12) break;
            keys.add(k.key);
        }
        StringBuilder b = new StringBuilder();
        for (String k : keys) b.append(b.length() > 0 ? "," : "").append(k);
        return b.toString();
    }

    /** One day of past prices for the snapshot's coins, asked and kept. Kept as it was when the ask fails. */
    private static void readHistory(Context c, Snapshot s) {
        String keys = keys(s);
        if (keys.isEmpty()) {
            Store.box(c).edit().putString("history", "{\"keys\":\"\",\"coins\":{}}").apply();
            return;
        }
        try {
            String raw = get("/api/price/history?range=1d&coins=" + URLEncoder.encode(keys, "UTF-8"));
            if (raw == null) return;
            JSONObject coins = new JSONObject(raw).optJSONObject("coins");
            if (coins == null || coins.length() == 0) return;
            Store.box(c).edit().putString("history", new JSONObject().put("keys", keys).put("coins", coins).toString()).apply();
        } catch (Exception ignored) {
        }
    }

    /** The kept past prices, coin key -> [[seconds, dollars]], oldest first. Null when they are for other coins. */
    private static JSONObject history(Context c, Snapshot s) {
        try {
            JSONObject o = new JSONObject(Store.box(c).getString("history", ""));
            return keys(s).equals(o.optString("keys")) ? o.optJSONObject("coins") : null;
        } catch (Exception e) {
            return null;
        }
    }

    // ---- what a widget draws

    /** A coin's past prices, ending at its price now. */
    private static List<double[]> prices(Coin k, JSONObject h, long at) {
        List<double[]> out = new ArrayList<>();
        if (k.price == null || k.stable) return out;
        JSONArray a = h == null ? null : h.optJSONArray(k.key);
        for (int i = 0; a != null && i < a.length(); i++) {
            JSONArray p = a.optJSONArray(i);
            if (p != null && p.length() == 2) out.add(new double[]{p.optDouble(0), p.optDouble(1)});
        }
        out.add(new double[]{at / 1000.0, k.price});
        return out;
    }

    /** The price at t: the last point at or before it. */
    private static Double at(List<double[]> s, double t) {
        if (s.isEmpty()) return null;
        double v = s.get(0)[1];
        for (double[] p : s) {
            if (p[0] <= t) v = p[1]; else break;
        }
        return v;
    }

    private static Double change(double[] pts) {
        if (pts.length < 2 || pts[0] <= 0) return null;
        return pts[pts.length - 1] / pts[0] - 1;
    }

    private static double[] second(List<double[]> s) {
        double[] out = new double[s.size()];
        for (int i = 0; i < out.length; i++) out[i] = s.get(i)[1];
        return out;
    }

    /** The whole wallet, from what is kept on the phone. No network. */
    static Card card(Context c) {
        Card card = new Card();
        if (Store.address(c) == null) {
            card.state = Card.NO_WALLET;
            return card;
        }
        Snapshot s = snapshot(c);
        if (s == null) {
            card.state = Card.NO_DATA;
            return card;
        }
        JSONObject h = history(c, s);
        // each coin's amount now, at its price then; a coin with no history counts at today's dollars
        List<List<double[]>> series = new ArrayList<>();
        List<double[]> grid = new ArrayList<>();
        double listed = 0;
        for (Coin k : s.coins) {
            List<double[]> p = prices(k, h, s.at);
            series.add(p);
            if (p.size() > grid.size()) grid = p;
            listed += k.usd;
        }
        double rest = Math.max(s.total - listed, 0);     // the small coins not in the list
        double[] totals = new double[grid.size()];
        for (int g = 0; g < totals.length; g++) {
            double sum = rest;
            for (int i = 0; i < s.coins.size(); i++) {
                Double p = at(series.get(i), grid.get(g)[0]);
                sum += p != null ? p * s.coins.get(i).amount : s.coins.get(i).usd;
            }
            totals[g] = sum;
        }
        card.value = Money.usd(s.total);
        card.points = totals;
        card.change = change(totals);
        if (totals.length > 1) {
            double lo = totals[0], hi = totals[0];
            for (double t : totals) { lo = Math.min(lo, t); hi = Math.max(hi, t); }
            card.low = Money.usd(lo);
            card.high = Money.usd(hi);
        }
        for (int i = 0; i < s.coins.size() && i < 8; i++) {
            Coin k = s.coins.get(i);
            Row r = new Row();
            r.symbol = k.symbol;
            r.logo = k.logo;
            r.value = Money.usd(k.usd);
            r.points = second(series.get(i));
            r.change = k.stable ? Double.valueOf(0) : change(r.points);
            card.rows.add(r);
        }
        return card;
    }
}
