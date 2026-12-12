package com.chak.alarm;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/**
 * 开机完成 / 系统时间或时区变化后，重新注册所有已开启的闹钟。
 * （重启后系统里注册的闹钟会被清空，必须恢复。）
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        AlarmScheduler.rescheduleAll(context);
    }
}
