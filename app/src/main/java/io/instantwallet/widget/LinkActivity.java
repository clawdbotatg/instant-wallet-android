package io.instantwallet.widget;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

import io.instantwallet.R;

/**
 * How the widgets learn which wallet is this phone's. The wallet lives in the browser, where this app can't
 * look. So the app opens the wallet page with a number (BalanceWidget.open), and the page's green button is a
 * link back here: instantwallet://wallet?ask=<that number>&address=0x…&name=…
 * Without the right number nothing changes, so no other site can point the widget at another wallet.
 * Only an address and a name come through. No key.
 */
public class LinkActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Uri u = getIntent().getData();
        if (u != null && "wallet".equals(u.getHost())) {
            String ask = u.getQueryParameter("ask"), address = u.getQueryParameter("address"), name = u.getQueryParameter("name");
            if (ask != null && ask.equals(Store.box(this).getString("ask", null))
                    && address != null && address.matches("^0x[0-9a-fA-F]{40}$")) {
                Store.wallet(this, address, name == null || name.isEmpty() || name.length() > 80 ? null : name);
                Store.newAsk(this);
                BalanceWidget.now(this);
                Toast.makeText(this, R.string.widget_linked, Toast.LENGTH_SHORT).show();
            }
        }
        finish();
    }
}
