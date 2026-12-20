package io.instantwallet.wedgie;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.usb.UsbConstants;
import android.hardware.usb.UsbDevice;
import android.hardware.usb.UsbDeviceConnection;
import android.hardware.usb.UsbEndpoint;
import android.hardware.usb.UsbInterface;
import android.hardware.usb.UsbManager;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.widget.ScrollView;
import android.widget.TextView;
import android.content.ComponentName;
import android.net.Uri;
import androidx.browser.customtabs.CustomTabsCallback;
import androidx.browser.customtabs.CustomTabsClient;
import androidx.browser.customtabs.CustomTabsIntent;
import androidx.browser.customtabs.CustomTabsServiceConnection;
import androidx.browser.customtabs.CustomTabsSession;

import java.nio.charset.StandardCharsets;

/** Test only (PLAN.md, Wedgie step 1): take the wedgie's serial port and ask it hello. */
public class WedgieTest extends Activity {
    static final String TAG = "WedgieTest";
    static final String GRANT = "io.instantwallet.wedgie.GRANT";
    static final int VENDOR = 0x2e8a;

    TextView out;
    UsbManager usb;

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        out = new TextView(this);
        out.setTextSize(15);
        out.setPadding(40, 120, 40, 40);
        out.setTextIsSelectable(true);
        ScrollView s = new ScrollView(this);
        s.addView(out);
        setContentView(s);
        usb = (UsbManager) getSystemService(USB_SERVICE);
        String pm = getIntent().getStringExtra("pm");
        if (pm != null) channel(pm); else start();
    }

    void say(String line) {
        Log.i(TAG, line);
        runOnUiThread(() -> out.append(line + "\n"));
    }

    void start() {
        UsbDevice wedgie = null;
        for (UsbDevice d : usb.getDeviceList().values()) {
            say("found " + d.getManufacturerName() + " " + d.getProductName() + " vendor " + Integer.toHexString(d.getVendorId()));
            if (d.getVendorId() == VENDOR) wedgie = d;
        }
        if (wedgie == null) { say("no wedgie plugged in"); return; }
        if (usb.hasPermission(wedgie)) { talk(wedgie); return; }
        say("asking permission");
        final UsbDevice w = wedgie;
        BroadcastReceiver r = new BroadcastReceiver() {
            @Override public void onReceive(Context c, Intent i) {
                unregisterReceiver(this);
                if (usb.hasPermission(w)) talk(w); else say("permission refused");
            }
        };
        IntentFilter f = new IntentFilter(GRANT);
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(r, f, Context.RECEIVER_NOT_EXPORTED);
        else registerReceiver(r, f);
        int flags = Build.VERSION.SDK_INT >= 31 ? PendingIntent.FLAG_MUTABLE : 0;
        usb.requestPermission(wedgie, PendingIntent.getBroadcast(this, 0, new Intent(GRANT).setPackage(getPackageName()), flags));
    }

    void talk(UsbDevice d) {
        new Thread(() -> {
            UsbDeviceConnection c = usb.openDevice(d);
            if (c == null) { say("could not open"); return; }
            UsbInterface comm = null, data = null;
            for (int i = 0; i < d.getInterfaceCount(); i++) {
                UsbInterface f = d.getInterface(i);
                if (f.getInterfaceClass() == UsbConstants.USB_CLASS_COMM && comm == null) comm = f;
                if (f.getInterfaceClass() == UsbConstants.USB_CLASS_CDC_DATA && data == null) data = f;
            }
            if (comm == null || data == null) { say("no serial port on it"); return; }
            say("claim comm " + c.claimInterface(comm, true) + ", data " + c.claimInterface(data, true));
            UsbEndpoint in = null, outEp = null;
            for (int i = 0; i < data.getEndpointCount(); i++) {
                UsbEndpoint e = data.getEndpoint(i);
                if (e.getType() != UsbConstants.USB_ENDPOINT_XFER_BULK) continue;
                if (e.getDirection() == UsbConstants.USB_DIR_IN) in = e; else outEp = e;
            }
            int id = comm.getId();
            byte[] coding = {0x00, (byte) 0xC2, 0x01, 0x00, 0, 0, 8}; // 115200 8N1
            say("line coding " + c.controlTransfer(0x21, 0x20, 0, id, coding, 7, 1000));
            say("DTR/RTS " + c.controlTransfer(0x21, 0x22, 0x03, id, null, 0, 1000));
            try { Thread.sleep(300); } catch (InterruptedException ignored) {}
            byte[] buf = new byte[16384];
            while (c.bulkTransfer(in, buf, buf.length, 100) > 0) {} // drop anything waiting
            byte[] hello = "{\"id\":1,\"type\":\"hello\"}\n".getBytes(StandardCharsets.UTF_8);
            say("sent " + c.bulkTransfer(outEp, hello, hello.length, 2000) + " bytes");
            StringBuilder got = new StringBuilder();
            long end = System.currentTimeMillis() + 5000;
            while (System.currentTimeMillis() < end) {
                int n = c.bulkTransfer(in, buf, buf.length, 500);
                if (n > 0) got.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                if (got.indexOf("\n") >= 0 && got.indexOf("hello") >= 0) break;
            }
            say(got.length() == 0 ? "NO REPLY" : "REPLY: " + got.toString().trim());
            c.releaseInterface(data);
            c.releaseInterface(comm);
            c.close();
        }).start();
    }

    // Test only: can the app and the page talk through the browser's message channel?
    CustomTabsSession session;
    CustomTabsServiceConnection conn;
    void channel(String pkg) {
        final Uri origin = Uri.parse("https://instantwallet.io");
        conn = new CustomTabsServiceConnection() {
            @Override public void onCustomTabsServiceConnected(ComponentName n, CustomTabsClient client) {
                say("bound " + pkg);
                client.warmup(0);
                session = client.newSession(new CustomTabsCallback() {
                    @Override public void onRelationshipValidationResult(int rel, Uri u, boolean ok, Bundle x) {
                        say("relation " + rel + " " + u + " " + ok);
                        say("request channel after " + session.requestPostMessageChannel(origin));
                    }
                    @Override public void onMessageChannelReady(Bundle x) {
                        say("channel ready, post " + session.postMessage("hello from app", null));
                    }
                    @Override public void onPostMessage(String m, Bundle x) { say("page says: " + m); }
                });
                if (session == null) { say("no session"); return; }
                say("validate " + session.validateRelationship(CustomTabsService_RELATION_USE_AS_ORIGIN, origin, null));
                say("request channel " + session.requestPostMessageChannel(origin));
                CustomTabsIntent t = new CustomTabsIntent.Builder(session).build();
                t.intent.setPackage(pkg);
                t.launchUrl(WedgieTest.this, Uri.parse("https://instantwallet.io/"));
            }
            @Override public void onServiceDisconnected(ComponentName n) { say("unbound"); }
        };
        say("bind " + CustomTabsClient.bindCustomTabsService(this, pkg, conn));
    }
    static final int CustomTabsService_RELATION_USE_AS_ORIGIN = 1;
}
