package com.chak.alarm;

import android.Manifest;
import android.app.Activity;
import android.app.NotificationManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 主界面：闹钟列表。点卡片编辑，拨开关启用/停用，底部按钮添加。
 */
public class MainActivity extends Activity {

    private AlarmStore store;
    private LinearLayout listContainer;
    private TextView nextAlarmText;
    private TextView emptyText;
    private View permissionBanner;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        store = new AlarmStore(this);

        listContainer = findViewById(R.id.alarm_list);
        nextAlarmText = findViewById(R.id.next_alarm_text);
        emptyText = findViewById(R.id.empty_text);
        permissionBanner = findViewById(R.id.permission_banner);

        findViewById(R.id.add_button).setOnClickListener(v -> openEditor(-1));
        findViewById(R.id.permission_button).setOnClickListener(v -> openFullScreenSettings());

        requestNotificationPermission();
    }

    @Override
    protected void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        List<AlarmItem> alarms = store.loadAll();
        listContainer.removeAllViews();
        emptyText.setVisibility(alarms.isEmpty() ? View.VISIBLE : View.GONE);

        long now = System.currentTimeMillis();
        AlarmItem next = null;
        long nextAt = Long.MAX_VALUE;

        LayoutInflater inflater = LayoutInflater.from(this);
        for (AlarmItem item : alarms) {
            View card = inflater.inflate(R.layout.item_alarm, listContainer, false);
            TextView time = card.findViewById(R.id.item_time);
            TextView desc = card.findViewById(R.id.item_desc);
            Switch toggle = card.findViewById(R.id.item_switch);

            time.setText(item.timeText());
            desc.setText(item.displayLabel() + " · " + item.repeatText());
            float alpha = item.enabled ? 1f : 0.45f;
            time.setAlpha(alpha);
            desc.setAlpha(alpha);

            // 先设状态再挂监听，避免刷新时误触发
            toggle.setChecked(item.enabled);
            toggle.setOnCheckedChangeListener((button, checked) -> {
                item.enabled = checked;
                store.save(item);
                if (checked) {
                    AlarmScheduler.schedule(this, item);
                    toastNext(item);
                } else {
                    AlarmScheduler.cancel(this, item.id);
                    AlarmScheduler.cancelSnooze(this, item.id);
                }
                refresh();
            });

            card.setOnClickListener(v -> openEditor(item.id));
            listContainer.addView(card);

            if (item.enabled) {
                long at = item.nextTriggerMillis(now);
                if (at < nextAt) {
                    nextAt = at;
                    next = item;
                }
            }
        }

        if (next == null) {
            nextAlarmText.setText("暂无已开启的闹钟");
        } else {
            String when = new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA)
                    .format(new Date(nextAt));
            nextAlarmText.setText("下一个闹钟：" + when + "（" + next.displayLabel() + "）");
        }

        updatePermissionBanner();
    }

    private void openEditor(int alarmId) {
        Intent intent = new Intent(this, EditAlarmActivity.class);
        intent.putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId);
        startActivity(intent);
    }

    private void toastNext(AlarmItem item) {
        long at = item.nextTriggerMillis(System.currentTimeMillis());
        String when = new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(at));
        Toast.makeText(this, "闹钟已开启：" + when, Toast.LENGTH_SHORT).show();
    }

    /** Android 13+ 需要运行时申请通知权限，否则响铃通知发不出来。 */
    private void requestNotificationPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
        }
    }

    /** Android 14+ 全屏通知需要用户在设置里单独允许，未允许时显示提示条。 */
    private void updatePermissionBanner() {
        boolean needBanner = false;
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = getSystemService(NotificationManager.class);
            needBanner = nm != null && !nm.canUseFullScreenIntent();
        }
        permissionBanner.setVisibility(needBanner ? View.VISIBLE : View.GONE);
    }

    private void openFullScreenSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            // 个别系统没有这个设置页，退到应用详情页
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        }
    }
}
