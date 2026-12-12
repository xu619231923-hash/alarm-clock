package com.chak.alarm;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.TimePicker;
import android.widget.Toast;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/**
 * 添加 / 编辑闹钟：选时间、填标签、选重复星期、震动开关。
 * 不选任何星期 = 一次性闹钟。
 */
public class EditAlarmActivity extends Activity {

    private AlarmStore store;
    private AlarmItem item;          // 正在编辑的闹钟（新建时 id = -1）
    private TimePicker timePicker;
    private EditText labelInput;
    private Switch vibrateSwitch;
    private final Button[] weekdayButtons = new Button[7];

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_alarm);
        store = new AlarmStore(this);

        int alarmId = getIntent().getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1);
        item = alarmId >= 0 ? store.findById(alarmId) : null;
        boolean isNew = item == null;
        if (isNew) {
            item = new AlarmItem();
            item.id = -1;
            Calendar now = Calendar.getInstance();
            item.hour = now.get(Calendar.HOUR_OF_DAY);
            item.minute = now.get(Calendar.MINUTE);
        }

        TextView title = findViewById(R.id.edit_title);
        title.setText(isNew ? "添加闹钟" : "编辑闹钟");

        timePicker = findViewById(R.id.time_picker);
        timePicker.setIs24HourView(true);
        timePicker.setHour(item.hour);
        timePicker.setMinute(item.minute);

        labelInput = findViewById(R.id.label_input);
        labelInput.setText(item.label);

        vibrateSwitch = findViewById(R.id.vibrate_switch);
        vibrateSwitch.setChecked(item.vibrate);

        buildWeekdayButtons();

        findViewById(R.id.save_button).setOnClickListener(v -> save());

        Button deleteButton = findViewById(R.id.delete_button);
        if (!isNew) {
            deleteButton.setVisibility(View.VISIBLE);
            deleteButton.setOnClickListener(v -> {
                AlarmScheduler.cancel(this, item.id);
                AlarmScheduler.cancelSnooze(this, item.id);
                store.delete(item.id);
                Toast.makeText(this, "闹钟已删除", Toast.LENGTH_SHORT).show();
                finish();
            });
        }
    }

    /** 周一到周日七个圆形选择按钮。 */
    private void buildWeekdayButtons() {
        LinearLayout row = findViewById(R.id.weekday_row);
        int size = (int) (42 * getResources().getDisplayMetrics().density);
        int margin = (int) (3 * getResources().getDisplayMetrics().density);
        for (int i = 0; i < 7; i++) {
            final int index = i;
            Button b = new Button(this);
            b.setText(AlarmItem.WEEKDAY_NAMES[i]);
            b.setTextSize(14);
            b.setAllCaps(false);
            b.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(size, size);
            lp.setMargins(margin, 0, margin, 0);
            b.setLayoutParams(lp);
            b.setOnClickListener(v -> {
                item.repeatDays ^= (1 << index);
                paintWeekdayButton(index);
            });
            weekdayButtons[i] = b;
            row.addView(b);
            paintWeekdayButton(i);
        }
    }

    private void paintWeekdayButton(int index) {
        boolean selected = (item.repeatDays & (1 << index)) != 0;
        Button b = weekdayButtons[index];
        GradientDrawable bg = new GradientDrawable();
        bg.setShape(GradientDrawable.OVAL);
        if (selected) {
            bg.setColors(new int[]{Color.parseColor("#7FB3D9"), Color.parseColor("#6FC7BC")});
            b.setTextColor(Color.WHITE);
        } else {
            bg.setColor(Color.parseColor("#80FFFFFF"));
            bg.setStroke(1, Color.parseColor("#99FFFFFF"));
            b.setTextColor(Color.parseColor("#2C4A63"));
        }
        b.setBackground(bg);
    }

    private void save() {
        item.hour = timePicker.getHour();
        item.minute = timePicker.getMinute();
        item.label = labelInput.getText().toString().trim();
        item.vibrate = vibrateSwitch.isChecked();
        item.enabled = true; // 保存即开启

        store.save(item);
        AlarmScheduler.schedule(this, item);

        long at = item.nextTriggerMillis(System.currentTimeMillis());
        String when = new SimpleDateFormat("M月d日 HH:mm", Locale.CHINA).format(new Date(at));
        Toast.makeText(this, "闹钟已开启：" + when, Toast.LENGTH_SHORT).show();
        finish();
    }
}
