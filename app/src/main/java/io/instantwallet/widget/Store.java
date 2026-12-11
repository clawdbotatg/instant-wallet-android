package io.instantwallet.widget;

import android.content.Context;
import android.content.SharedPreferences;

import java.security.SecureRandom;

/** What the widgets keep on the phone: which wallet, the last read, the last graph. No key, ever. */
final class Store {
    private Store() {}

    static SharedPreferences box(Context c) {
        return c.getSharedPreferences("widgets", Context.MODE_PRIVATE);
    }

    /** The wallet the widgets show, or null. The wallet page hands it over (LinkActivity). */
    static String address(Context c) {
        return box(c).getString("address", null);
    }

    static String name(Context c) {
        return box(c).getString("name", null);
    }

    static void wallet(Context c, String address, String name) {
        box(c).edit().putString("address", address).putString("name", name)
                .remove("snapshot").remove("history").apply();
    }

    /**
     * A number only this app and the wallet page it opens know. The page sends it back with the wallet's
     * address, so no other site can change what the widget shows. A new one after each use.
     */
    static String ask(Context c) {
        String a = box(c).getString("ask", null);
        if (a == null) a = newAsk(c);
        return a;
    }

    static String newAsk(Context c) {
        byte[] b = new byte[16];
        new SecureRandom().nextBytes(b);
        StringBuilder s = new StringBuilder();
        for (byte x : b) s.append(String.format("%02x", x));
        box(c).edit().putString("ask", s.toString()).apply();
        return s.toString();
    }
}
