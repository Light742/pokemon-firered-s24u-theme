package com.firered.pokecomm;

import android.content.Context;
import android.database.Cursor;
import android.provider.Telephony;
import android.text.TextUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Real-world DEX-OS SMS Scanner Engine for the 03 | DEX SCANNER tab:
 *  1) LIVE OTP VAULT: Automatically extracts 4-8 digit verification codes (GCash, Banks, Google, etc.) for 1-tap copy!
 *  2) TEAM ROCKET SHIELD: Scans real incoming SMS for phishing links & scam patterns!
 */
public final class SmsScannerEngine {

    public static final class OtpHit {
        public String code;
        public String sender;
        public String snippet;
        public long timestamp;
    }

    public static final class SpamHit {
        public String sender;
        public String reason;
        public String snippet;
        public long timestamp;
    }

    public static final class ScanReport {
        public int totalScanned;
        public final List<OtpHit> otps = new ArrayList<>();
        public final List<SpamHit> threats = new ArrayList<>();
    }

    private static final Pattern OTP_DIGITS = Pattern.compile("\\b([0-9]{4,8})\\b");
    private static final String[] OTP_KEYWORDS = {
        "otp", "verification", "verify", "passcode", "pin", "code", "one-time", "mpin", "authentication", "login"
    };
    private static final String[] SPAM_KEYWORDS = {
        "claim your prize", "you won", "congratulations", "account suspended", "verify immediately",
        "bit.ly/", "tinyurl.com/", "t.ly/", "free bonus", "click the link", "urgent action",
        "casino", "jackpot", "loan approved", "pogo", "gcash reward"
    };

    public static ScanReport scanInbox(Context ctx) {
        ScanReport rep = new ScanReport();

        if (!SmsRepository.hasReadSmsPermission(ctx)) {
            // Provide realistic Kanto Demo scan sample when SMS permission isn't granted yet
            rep.totalScanned = 5;
            OtpHit sample = new OtpHit();
            sample.code = "151006";
            sample.sender = "SILPH CO. / GCASH";
            sample.snippet = "Grant SMS access to auto-extract real OTP codes from your Galaxy S24 Ultra inbox!";
            sample.timestamp = System.currentTimeMillis();
            rep.otps.add(sample);
            return rep;
        }

        Cursor c = null;
        try {
            c = ctx.getContentResolver().query(
                Telephony.Sms.Inbox.CONTENT_URI,
                new String[] { Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE },
                null, null, Telephony.Sms.DATE + " DESC"
            );
            if (c != null) {
                while (c.moveToNext() && rep.totalScanned < 250) {
                    rep.totalScanned++;
                    String addr = c.getString(0);
                    String body = c.getString(1);
                    long ts = c.getLong(2);
                    if (TextUtils.isEmpty(body)) continue;
                    String low = body.toLowerCase(Locale.US);

                    // 1. Check for OTP verification code
                    if (rep.otps.size() < 12 && containsAny(low, OTP_KEYWORDS)) {
                        Matcher m = OTP_DIGITS.matcher(body);
                        if (m.find()) {
                            OtpHit h = new OtpHit();
                            h.code = m.group(1);
                            h.sender = TextUtils.isEmpty(addr) ? "UNKNOWN" : addr;
                            h.snippet = body.replace('\n', ' ');
                            h.timestamp = ts;
                            rep.otps.add(h);
                        }
                    }

                    // 2. Check for Team Rocket phishing/spam threat
                    if (rep.threats.size() < 15) {
                        String reason = detectSpamReason(low);
                        if (reason != null) {
                            SpamHit s = new SpamHit();
                            s.sender = TextUtils.isEmpty(addr) ? "UNKNOWN" : addr;
                            s.reason = reason;
                            s.snippet = body.replace('\n', ' ');
                            s.timestamp = ts;
                            rep.threats.add(s);
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        } finally {
            if (c != null) c.close();
        }
        return rep;
    }

    private static boolean containsAny(String text, String[] needles) {
        for (String n : needles) {
            if (text.contains(n)) return true;
        }
        return false;
    }

    private static String detectSpamReason(String low) {
        if (low.contains("bit.ly/") || low.contains("tinyurl.com/") || low.contains("t.ly/")) {
            return "SHORTENED LINK DETECTED";
        }
        if ((low.contains("http://") || low.contains("https://"))
            && (low.contains("suspend") || low.contains("verify") || low.contains("expire") || low.contains("claim"))) {
            return "PHISHING LINK PATTERN";
        }
        for (String kw : SPAM_KEYWORDS) {
            if (low.contains(kw)) return "SUSPICIOUS KEYWORD: " + kw.toUpperCase(Locale.US);
        }
        return null;
    }
}
