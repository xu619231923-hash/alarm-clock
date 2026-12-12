package com.chak.alarm;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

/**
 * 负责把闹钟注册到系统 AlarmManager，以及取消注册。
 *
 * 使用 setAlarmClock()：这是系统为闹钟应用准备的接口，
 * 准时触发、不受省电策略延迟，且不需要 SCHEDULE_EXACT_ALARM 权限，
 * 状态栏还会显示下一个闹钟的图标。
 */
public class AlarmScheduler {

    public static final String EXTRA_ALARM_ID = "alarm_id";
    public static final String EXTRA_SNOOZE = "snooze";

    /** 稍后提醒的 PendingIntent 请求码偏移，避免和正式闹钟冲突。 */
    private static final int SNOOZE_REQUEST_OFFSET = 100_000;

    /** 注册（或重新注册）一个已开启的闹钟到它的下一次响铃时间。 */
    public static void schedule(Context context, AlarmItem item) {
        if (!item.enabled) {
            cancel(context, item.id);
            return;
        }
        long triggerAt = item.nextTriggerMillis(System.currentTimeMillis());
        setAlarmClock(context, triggerAt, operationIntent(context, item.id, false));
    }

    /** 取消某个闹钟的注册（不影响它的稍后提醒）。 */
    public static void cancel(Context context, int alarmId) {
        AlarmManager am = alarmManager(context);
        if (am != null) am.cancel(operationIntent(context, alarmId, false));
    }

    /** 稍后提醒：delayMillis 毫秒后再响一次同一个闹钟。 */
    public static void scheduleSnooze(Context context, int alarmId, long delayMillis) {
        long triggerAt = System.currentTimeMillis() + delayMillis;
        setAlarmClock(context, triggerAt, operationIntent(context, alarmId, true));
    }

    public static void cancelSnooze(Context context, int alarmId) {
        AlarmManager am = alarmManager(context);
        if (am != null) am.cancel(operationIntent(context, alarmId, true));
    }

    /** 开机 / 改时间后，把所有已开启的闹钟重新注册一遍。 */
    public static void rescheduleAll(Context context) {
        for (AlarmItem item : new AlarmStore(context).loadAll()) {
            if (item.enabled) schedule(context, item);
        }
    }

    private static void setAlarmClock(Context context, long triggerAt, PendingIntent operation) {
        AlarmManager am = alarmManager(context);
        if (am == null) return;
        // showIntent：用户点状态栏闹钟图标时打开的应用界面
        Intent show = new Intent(context, MainActivity.class);
        PendingIntent showIntent = PendingIntent.getActivity(
                context, 0, show,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        am.setAlarmClock(new AlarmManager.AlarmClockInfo(triggerAt, showIntent), operation);
    }

    private static PendingIntent operationIntent(Context context, int alarmId, boolean snooze) {
        Intent intent = new Intent(context, AlarmReceiver.class);
        intent.putExtra(EXTRA_ALARM_ID, alarmId);
        intent.putExtra(EXTRA_SNOOZE, snooze);
        int requestCode = snooze ? alarmId + SNOOZE_REQUEST_OFFSET : alarmId;
        return PendingIntent.getBroadcast(
                context, requestCode, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static AlarmManager alarmManager(Context context) {
        return (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
    }
}
