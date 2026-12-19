package com.abumuhammad.reminders;

import android.app.*;
import android.content.*;
import android.media.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;

public class AlarmService extends Service {
    private MediaPlayer player;
    private Vibrator vibrator;
    private final Handler handler = new Handler(Looper.getMainLooper());

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && "STOP".equals(intent.getAction())) { stopAll(); return START_NOT_STICKY; }
        Scheduler.ensureChannels(this);
        String title = intent != null ? intent.getStringExtra("title") : "موعد";
        String body = intent != null ? intent.getStringExtra("body") : "";
        String sound = intent != null ? intent.getStringExtra("sound") : "tone1";
        boolean bypass = intent != null && intent.getBooleanExtra("bypass", false);

        Intent stop = new Intent(this, AlarmService.class);
        stop.setAction("STOP");
        PendingIntent stopPi = PendingIntent.getService(this, 77, stop,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        Intent open = new Intent(this, MainActivity.class);
        PendingIntent openPi = PendingIntent.getActivity(this, 78, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification n = new Notification.Builder(this, bypass ? Scheduler.CH_ALARM : Scheduler.CH_NORMAL)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("⏰ " + title)
                .setContentText(body)
                .setStyle(new Notification.BigTextStyle().bigText(body))
                .setContentIntent(openPi)
                .addAction(new Notification.Action.Builder(null, "إيقاف التنبيه", stopPi).build())
                .setAutoCancel(true)
                .build();
        try {
            if (Build.VERSION.SDK_INT >= 34)
                startForeground(5001, n, android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK);
            else
                startForeground(5001, n);
        } catch (Exception e) {
            try { startForeground(5001, n); } catch (Exception ignored) {}
        }

        playSound(sound, bypass);
        vibrate();
        handler.postDelayed(this::stopAll, 90000);
        return START_NOT_STICKY;
    }

    private void playSound(String sound, boolean bypass) {
        try {
            Uri uri = Sounds.uriFor(this, sound);
            if (uri == null) uri = Settings.System.DEFAULT_ALARM_ALERT_URI;
            player = new MediaPlayer();
            AudioAttributes attrs = new AudioAttributes.Builder()
                    .setUsage(bypass ? AudioAttributes.USAGE_ALARM : AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            player.setAudioAttributes(attrs);
            player.setDataSource(this, uri);
            player.setLooping(true);
            player.prepare();
            player.start();
        } catch (Exception e) {
            // fallback: default ringtone
            try {
                android.media.Ringtone rt = RingtoneManager.getRingtone(this, Settings.System.DEFAULT_ALARM_ALERT_URI);
                if (rt != null) rt.play();
            } catch (Exception ignored) {}
        }
    }

    private void vibrate() {
        try {
            vibrator = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (vibrator != null) {
                long[] pattern = {0, 600, 400, 600, 400, 600};
                if (Build.VERSION.SDK_INT >= 26)
                    vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0));
                else vibrator.vibrate(pattern, 0);
            }
        } catch (Exception ignored) {}
    }

    private void stopAll() {
        handler.removeCallbacksAndMessages(null);
        try { if (player != null) { player.stop(); player.release(); player = null; } } catch (Exception ignored) {}
        try { if (vibrator != null) vibrator.cancel(); } catch (Exception ignored) {}
        stopForeground(true);
        stopSelf();
    }

    @Override public void onDestroy() {
        try { if (player != null) { player.release(); player = null; } } catch (Exception ignored) {}
        try { if (vibrator != null) vibrator.cancel(); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
