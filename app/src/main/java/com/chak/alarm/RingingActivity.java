package com.chak.alarm;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.media.AudioAttributes;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.VibratorManager;
import android.view.WindowManager;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 响铃界面：锁屏上全屏显示，循环播放系统闹钟铃声 + 震动（可关），
 * 提供「关闭闹钟」和「稍后提醒 5 分钟」。
 * 无人操作 10 分钟后自动停止，避免一直响。
 */
public class RingingActivity extends Activity {

    private static final long SNOOZE_MILLIS = 5 * 60 * 1000L;
    private static final long AUTO_STOP_MILLIS = 10 * 60 * 1000L;

    private int alarmId = -1;
    private Ringtone ringtone;
    private Vibrator vibrator;
    private PowerManager.WakeLock wakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable autoStop = () -> finishRinging(false);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        // 锁屏上显示并点亮屏幕（Manifest 里也声明了 showWhenLocked / turnScreenOn）
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        setContentView(R.layout.activity_ringing);

        alarmId = getIntent().getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1);
        AlarmItem item = alarmId >= 0 ? new AlarmStore(this).findById(alarmId) : null;

        TextView timeText = findViewById(R.id.ringing_time);
        TextView labelText = findViewById(R.id.ringing_label);
        timeText.setText(item != null
                ? item.timeText()
                : new SimpleDateFormat("HH:mm", Locale.CHINA).format(new Date()));
        labelText.setText(item != null ? item.displayLabel() : "闹钟");

        findViewById(R.id.dismiss_button).setOnClickListener(v -> finishRinging(false));
        findViewById(R.id.snooze_button).setOnClickListener(v -> finishRinging(true));

        acquireWakeLock();
        startRingtone();
        if (item == null || item.vibrate) startVibration();

        handler.postDelayed(autoStop, AUTO_STOP_MILLIS);
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        // 全屏通知和兜底拉起可能各触发一次，界面已在响铃就不要重启铃声
        setIntent(intent);
    }

    /** 结束响铃。snooze=true 时 5 分钟后再响一次。 */
    private void finishRinging(boolean snooze) {
        handler.removeCallbacks(autoStop);
        stopRingtoneAndVibration();
        if (alarmId >= 0) {
            AlarmReceiver.cancelNotification(this, alarmId);
            if (snooze) {
                AlarmScheduler.scheduleSnooze(this, alarmId, SNOOZE_MILLIS);
                Toast.makeText(this, "5 分钟后再提醒", Toast.LENGTH_SHORT).show();
            } else {
                AlarmScheduler.cancelSnooze(this, alarmId);
            }
        }
        finish();
    }

    private void startRingtone() {
        Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);
        if (uri == null) uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
        if (uri == null) return;
        ringtone = RingtoneManager.getRingtone(this, uri);
        if (ringtone == null) return;
        ringtone.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build());
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ringtone.setLooping(true);
        }
        ringtone.play();
    }

    private void startVibration() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            VibratorManager vm = (VibratorManager) getSystemService(Context.VIBRATOR_MANAGER_SERVICE);
            if (vm != null) vibrator = vm.getDefaultVibrator();
        } else {
            vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);
        }
        if (vibrator == null || !vibrator.hasVibrator()) return;
        long[] pattern = {0, 600, 400, 600, 400};
        vibrator.vibrate(VibrationEffect.createWaveform(pattern, 0)); // 0 = 循环
    }

    private void stopRingtoneAndVibration() {
        if (ringtone != null && ringtone.isPlaying()) ringtone.stop();
        if (vibrator != null) vibrator.cancel();
    }

    private void acquireWakeLock() {
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm == null) return;
        wakeLock = pm.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK, "alarm:ringing");
        wakeLock.acquire(AUTO_STOP_MILLIS + 60_000L);
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacks(autoStop);
        stopRingtoneAndVibration();
        if (wakeLock != null && wakeLock.isHeld()) wakeLock.release();
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        // 响铃时按返回键不退出，必须点「关闭」或「稍后提醒」
    }
}
