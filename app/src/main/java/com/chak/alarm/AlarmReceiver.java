package com.chak.alarm;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 闹钟到点时系统回调这里。
 *
 * 做两件事：
 * 1. 处理下一次：重复闹钟注册下一次，一次性闹钟自动关闭；
 * 2. 发一条带全屏意图的高优先级通知，把响铃界面弹到锁屏上。
 *    （铃声和震动由 RingingActivity 负责。）
 */
public class AlarmReceiver extends BroadcastReceiver {

    public static final String CHANNEL_ID = "alarm_ringing";
    private static final int NOTIFICATION_ID_OFFSET = 200_000;

    public static int notificationId(int alarmId) {
        return NOTIFICATION_ID_OFFSET + alarmId;
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        int alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1);
        boolean snooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_SNOOZE, false);
        if (alarmId < 0) return;

        AlarmStore store = new AlarmStore(context);
        AlarmItem item = store.findById(alarmId);
        if (item == null) return;

        if (!snooze) {
            if (item.repeatDays != 0 && item.enabled) {
                // 重复闹钟：立刻注册下一次
                AlarmScheduler.schedule(context, item);
            } else if (item.repeatDays == 0) {
                // 一次性闹钟：响过就自动关闭
                item.enabled = false;
                store.save(item);
            }
        }

        showRinging(context, item);
    }

    private void showRinging(Context context, AlarmItem item) {
        Intent ringing = new Intent(context, RingingActivity.class);
        ringing.putExtra(AlarmScheduler.EXTRA_ALARM_ID, item.id);
        ringing.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP
                | Intent.FLAG_ACTIVITY_SINGLE_TOP);

        PendingIntent fullScreen = PendingIntent.getActivity(
                context, item.id, ringing,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        NotificationManager nm =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "闹钟响铃", NotificationManager.IMPORTANCE_HIGH);
            channel.setDescription("闹钟到点时的响铃提醒");
            channel.setSound(null, null);      // 铃声由响铃界面播放
            channel.enableVibration(false);    // 震动由响铃界面控制
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            nm.createNotificationChannel(channel);

            Notification notification = new Notification.Builder(context, CHANNEL_ID)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle(item.displayLabel())
                    .setContentText(item.timeText() + " 闹钟响了")
                    .setCategory(Notification.CATEGORY_ALARM)
                    .setVisibility(Notification.VISIBILITY_PUBLIC)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setContentIntent(fullScreen)
                    .setFullScreenIntent(fullScreen, true)
                    .build();
            try {
                nm.notify(notificationId(item.id), notification);
            } catch (SecurityException ignored) {
                // 没给通知权限时通知发不出去，下面还会尝试直接拉起界面
            }
        }

        // 兜底：直接尝试拉起响铃界面。
        // 锁屏/后台时系统可能拦截，拦截时以上面的全屏通知为准，不会崩溃。
        try {
            context.startActivity(ringing);
        } catch (Exception ignored) {
        }
    }

    /** 响铃结束（关闭/稍后提醒）时撤掉通知。 */
    public static void cancelNotification(Context context, int alarmId) {
        NotificationManager nm =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(notificationId(alarmId));
    }
}
