package com.chak.alarm;

import org.json.JSONException;
import org.json.JSONObject;

import java.util.Calendar;
import java.util.Locale;

/**
 * 一个闹钟的数据模型。
 *
 * repeatDays 是位掩码：第 0 位 = 周一，第 1 位 = 周二，……第 6 位 = 周日。
 * repeatDays == 0 表示只响一次（一次性闹钟）。
 */
public class AlarmItem {

    public static final String[] WEEKDAY_NAMES = {"一", "二", "三", "四", "五", "六", "日"};

    public int id;
    public int hour;       // 0-23
    public int minute;     // 0-59
    public String label;
    public boolean enabled;
    public int repeatDays; // 位掩码，0 = 一次性
    public boolean vibrate;

    public AlarmItem() {
        this.label = "";
        this.enabled = true;
        this.repeatDays = 0;
        this.vibrate = true;
    }

    public String timeText() {
        return String.format(Locale.CHINA, "%02d:%02d", hour, minute);
    }

    /** 重复规则的人话描述，如「每天」「工作日」「周一 周三」「只响一次」。 */
    public String repeatText() {
        if (repeatDays == 0) return "只响一次";
        if (repeatDays == 0x7F) return "每天";
        if (repeatDays == 0x1F) return "工作日";      // 周一~周五
        if (repeatDays == 0x60) return "周末";        // 周六+周日
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < 7; i++) {
            if ((repeatDays & (1 << i)) != 0) {
                if (sb.length() > 0) sb.append(' ');
                sb.append("周").append(WEEKDAY_NAMES[i]);
            }
        }
        return sb.toString();
    }

    public String displayLabel() {
        return (label == null || label.trim().isEmpty()) ? "闹钟" : label.trim();
    }

    /**
     * 计算下一次响铃时间（毫秒时间戳），严格大于 nowMillis。
     * 一次性闹钟：今天还没到就今天，已过就明天。
     * 重复闹钟：从今天起向后找第一个命中的星期。
     */
    public long nextTriggerMillis(long nowMillis) {
        for (int addDays = 0; addDays < 8; addDays++) {
            Calendar c = Calendar.getInstance();
            c.setTimeInMillis(nowMillis);
            c.add(Calendar.DAY_OF_YEAR, addDays);
            c.set(Calendar.HOUR_OF_DAY, hour);
            c.set(Calendar.MINUTE, minute);
            c.set(Calendar.SECOND, 0);
            c.set(Calendar.MILLISECOND, 0);
            if (c.getTimeInMillis() <= nowMillis) continue;
            if (repeatDays == 0) return c.getTimeInMillis();
            // Calendar: 周日=1, 周一=2, ..., 周六=7 → 转成 周一=0..周日=6
            int idx = (c.get(Calendar.DAY_OF_WEEK) + 5) % 7;
            if ((repeatDays & (1 << idx)) != 0) return c.getTimeInMillis();
        }
        // 理论上到不了这里（8 天内必然命中），兜底返回明天同一时间
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(nowMillis);
        c.add(Calendar.DAY_OF_YEAR, 1);
        c.set(Calendar.HOUR_OF_DAY, hour);
        c.set(Calendar.MINUTE, minute);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    public JSONObject toJson() {
        JSONObject o = new JSONObject();
        try {
            o.put("id", id);
            o.put("hour", hour);
            o.put("minute", minute);
            o.put("label", label == null ? "" : label);
            o.put("enabled", enabled);
            o.put("repeatDays", repeatDays);
            o.put("vibrate", vibrate);
        } catch (JSONException ignored) {
        }
        return o;
    }

    public static AlarmItem fromJson(JSONObject o) {
        AlarmItem a = new AlarmItem();
        a.id = o.optInt("id");
        a.hour = o.optInt("hour");
        a.minute = o.optInt("minute");
        a.label = o.optString("label", "");
        a.enabled = o.optBoolean("enabled", true);
        a.repeatDays = o.optInt("repeatDays", 0);
        a.vibrate = o.optBoolean("vibrate", true);
        return a;
    }
}
