package com.firered.pokecomm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ContentValues;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.provider.Telephony;
import android.telephony.SmsMessage;

public class SmsReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "pokecomm_firered_sms";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        boolean isDeliver = Telephony.Sms.Intents.SMS_DELIVER_ACTION.equals(action);
        boolean isReceived = Telephony.Sms.Intents.SMS_RECEIVED_ACTION.equals(action);
        if (!isDeliver && !isReceived) return;

        // Avoid duplicate notifications when we are Default SMS App (both DELIVER and RECEIVED fire)
        if (isReceived && SmsRepository.isDefaultSmsApp(context)) {
            return;
        }

        SmsMessage[] msgs = Telephony.Sms.Intents.getMessagesFromIntent(intent);
        if (msgs == null || msgs.length == 0) return;

        String sender = msgs[0].getDisplayOriginatingAddress();
        StringBuilder fullBody = new StringBuilder();
        long ts = msgs[0].getTimestampMillis();
        for (SmsMessage m : msgs) {
            if (m != null && m.getDisplayMessageBody() != null) {
                fullBody.append(m.getDisplayMessageBody());
            }
        }
        String body = fullBody.toString();
        long now = System.currentTimeMillis();
        long effectiveTs = Math.max(ts > 0 ? ts : now, now);

        // Always persist durably into LocalIncomingStore so DEX INBOX puts this message at the TOP
        // immediately (0ms!) whether or not PokéComm is the Android Default SMS App!
        SmsRepository.recordLocalIncoming(context, sender, body, effectiveTs);

        if (isDeliver && SmsRepository.isDefaultSmsApp(context)) {
            SmsRepository.insertSystemSms(
                context,
                sender,
                body,
                effectiveTs,
                Telephony.Sms.MESSAGE_TYPE_INBOX,
                Telephony.Sms.STATUS_NONE,
                -1
            );
        }

        GbaSoundEngine.playReceiveChime(context);
        showNotification(context, sender, body);

        final Context appCtx = context.getApplicationContext();
        final String fSender = sender;
        SmsRepository.notifyAppSmsUpdated(appCtx, fSender, -1L, 0, null);

        // Delayed reconciliation ping once Samsung/Google Messages finishes writing to Telephony.Sms
        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
            @Override
            public void run() {
                SmsRepository.notifyAppSmsUpdated(appCtx, fSender, -1L, 0, null);
            }
        }, 1600L);
    }

    private void showNotification(Context ctx, String sender, String body) {
        try {
            NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "PokéComm FireRed Mail",
                    NotificationManager.IMPORTANCE_HIGH
                );
                ch.setDescription("Incoming GBA FireRed SMS notifications");
                nm.createNotificationChannel(ch);
            }

            String display = SmsRepository.resolveContactName(ctx, sender, null);
            Intent open = new Intent(ctx, ChatActivity.class);
            open.putExtra("address", sender);
            open.putExtra("name", display);
            open.putExtra("demo", false);
            open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);

            PendingIntent pi = PendingIntent.getActivity(
                ctx,
                Math.abs((sender == null ? "" : sender).hashCode()),
                open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
            );

            Notification.Builder nb = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                ? new Notification.Builder(ctx, CHANNEL_ID)
                : new Notification.Builder(ctx);

            nb.setSmallIcon(R.drawable.spr_pokeball)
              .setContentTitle("POKéMAIL: " + display)
              .setContentText(body)
              .setAutoCancel(true)
              .setContentIntent(pi);

            nm.notify(Math.abs((sender == null ? "" : sender).hashCode()), nb.build());
        } catch (Throwable ignored) {
        }
    }
}
