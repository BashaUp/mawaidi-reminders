package com.abumuhammad.reminders;

import android.content.Context;
import android.net.Uri;
import android.provider.Settings;

public class Sounds {
    // Simple non-musical alert tones only (rings, bells, beeps, knocks, whistle).
    // Existing keys tone1..tone3 keep their meaning so saved reminders are unaffected.
    public static final String[] KEYS = {
        "tone1", "tone2", "tone3", "tone4", "tone5", "tone6",
        "tone7", "tone8", "tone9", "tone10", "tone11", "tone12", "default"
    };
    public static final String[] NAMES = {
        "رنين هادئ", "جرس واضح", "نبضات تنبيه", "منبه كلاسيكي",
        "أجراس متتالية", "تنبيه إلكتروني", "تنبيه قوي", "رنين هاتف",
        "طرقات", "صفارة خفيفة", "جرس مدرسة", "نبضات متصاعدة الصوت",
        "صوت الجهاز الافتراضي"
    };
    private static final int[] RES = {
        R.raw.tone1, R.raw.tone2, R.raw.tone3, R.raw.tone4,
        R.raw.tone5, R.raw.tone6, R.raw.tone7, R.raw.tone8,
        R.raw.tone9, R.raw.tone10, R.raw.tone11, R.raw.tone12
    };

    public static Uri uriFor(Context c, String sound) {
        if (sound == null || sound.equals("default")) return Settings.System.DEFAULT_NOTIFICATION_URI;
        if (sound.startsWith("uri:")) return Uri.parse(sound.substring(4));
        for (int i = 0; i < RES.length; i++)
            if (KEYS[i].equals(sound))
                return Uri.parse("android.resource://" + c.getPackageName() + "/" + RES[i]);
        return Settings.System.DEFAULT_NOTIFICATION_URI;
    }

    public static String displayName(String sound) {
        if (sound != null && sound.startsWith("uri:")) return "صوت من الجهاز";
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(sound)) return NAMES[i];
        return NAMES[0];
    }
}
