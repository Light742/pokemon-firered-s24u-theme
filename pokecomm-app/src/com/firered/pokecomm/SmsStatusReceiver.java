package com.firered.pokecomm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.text.TextUtils;

/**
 * Manifest-registered BroadcastReceiver for carrier SMS SENT and DELIVERED PendingIntents.
 * Fixing Android 14/15 (One UI 7) behavior where dynamically registered RECEIVER_NOT_EXPORTED
 * receivers drop PendingIntent callbacks dispatched by com.android.phone, and ensuring sent
 * messages update the phone conversation database even if the user leaves ChatActivity immediately.
 */
public class SmsStatusReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null) return;
        String action = intent.getAction();
        String tok = intent.getStringExtra("cb_token");
        if (TextUtils.isEmpty(tok) || !tok.equals(GbaPrefs.getBroadcastToken(context))) {
            return;
        }

        long msgId = intent.getLongExtra("msg_id", -1L);
        String address = intent.getStringExtra("address");
        String uriStr = intent.getStringExtra("provider_uri");
        int rc = getResultCode();

        if (SmsRepository.ACTION_SMS_SENT.equals(action)) {
            String body = intent.getStringExtra("body");
            long ts = intent.getLongExtra("ts", System.currentTimeMillis());
            int subId = intent.getIntExtra("sub_id", -1);
            SmsRepository.onCarrierSentCallback(context, msgId, address, body, ts, subId, uriStr, rc);
        } else if (SmsRepository.ACTION_SMS_DELIVERED.equals(action)) {
            SmsRepository.onCarrierDeliveredCallback(context, msgId, address, uriStr, rc);
        }
    }
}
