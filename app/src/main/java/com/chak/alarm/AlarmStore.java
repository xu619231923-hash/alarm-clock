package com.chak.alarm;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * 闹钟的本地存储：全部闹钟以 JSON 数组存放在 SharedPreferences 里。
 * 数据量很小，不需要数据库。
 */
public class AlarmStore {

    private static final String PREFS = "alarms";
    private static final String KEY_LIST = "alarm_list";
    private static final String KEY_NEXT_ID = "next_id";

    private final SharedPreferences prefs;

    public AlarmStore(Context context) {
        prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public List<AlarmItem> loadAll() {
        List<AlarmItem> list = new ArrayList<>();
        String json = prefs.getString(KEY_LIST, "[]");
        try {
            JSONArray arr = new JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                list.add(AlarmItem.fromJson(arr.getJSONObject(i)));
            }
        } catch (JSONException ignored) {
            // 数据损坏时按空列表处理，避免崩溃
        }
        // 按时间排序，列表看起来整齐
        Collections.sort(list, (a, b) -> {
            int t = Integer.compare(a.hour * 60 + a.minute, b.hour * 60 + b.minute);
            return t != 0 ? t : Integer.compare(a.id, b.id);
        });
        return list;
    }

    public AlarmItem findById(int id) {
        for (AlarmItem a : loadAll()) {
            if (a.id == id) return a;
        }
        return null;
    }

    /** 新增（id<=0 时自动分配）或更新一个闹钟，返回保存后的对象。 */
    public AlarmItem save(AlarmItem item) {
        List<AlarmItem> list = loadAll();
        if (item.id <= 0) {
            item.id = prefs.getInt(KEY_NEXT_ID, 1);
            prefs.edit().putInt(KEY_NEXT_ID, item.id + 1).apply();
            list.add(item);
        } else {
            boolean replaced = false;
            for (int i = 0; i < list.size(); i++) {
                if (list.get(i).id == item.id) {
                    list.set(i, item);
                    replaced = true;
                    break;
                }
            }
            if (!replaced) list.add(item);
        }
        persist(list);
        return item;
    }

    public void delete(int id) {
        List<AlarmItem> list = loadAll();
        list.removeIf(a -> a.id == id);
        persist(list);
    }

    private void persist(List<AlarmItem> list) {
        JSONArray arr = new JSONArray();
        for (AlarmItem a : list) arr.put(a.toJson());
        prefs.edit().putString(KEY_LIST, arr.toString()).apply();
    }
}
