package com.shrimpfarm.app.backup;

import android.content.Context;
import android.content.SharedPreferences;

import com.shrimpfarm.app.DatabaseHelper;

import org.json.JSONObject;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** 把白名单设置存入 DB（basic_data._prefs_snapshot），使 .db 备份天然携带完整设置信息。 */
public final class PrefsSnapshot {

    private static final String META_BATCH = "_meta";
    private static final String KEY = "_prefs_snapshot";
    private static final String[] PREF_FILES = {
            "app_prefs", "MixCalcPrefs", "alert_prefs", "expert_voice"
    };
    // 凭据类 prefs 永不入快照（认证会话/云盘密码/令牌等均不写入）
    private static final Set<String> SKIP_KEYS = new HashSet<>(Arrays.asList(
            "webdav_password", "github_token", "access_token", "refresh_token"));

    private PrefsSnapshot() {
    }

    public static void saveToDb(Context context) {
        try {
            DatabaseHelper db = DatabaseHelper.getInstance(context.getApplicationContext());
            JSONObject root = new JSONObject();
            for (String name : PREF_FILES) {
                root.put(name, dump(context.getSharedPreferences(name, Context.MODE_PRIVATE)));
            }
            db.saveBasicData(META_BATCH, KEY, root.toString());
        } catch (Exception ignored) {
            // 备份快照失败不阻断数据库备份
        }
    }

    public static void restoreFromDb(Context context) {
        try {
            DatabaseHelper db = DatabaseHelper.getInstance(context.getApplicationContext());
            String raw = db.getBasicData(META_BATCH, KEY);
            if (raw == null || raw.isEmpty()) return;
            JSONObject root = new JSONObject(raw);
            for (String name : PREF_FILES) {
                JSONObject entries = root.optJSONObject(name);
                if (entries == null) continue;
                apply(context.getSharedPreferences(name, Context.MODE_PRIVATE), entries);
            }
        } catch (Exception ignored) {
            // 旧备份无快照或解析失败时静默跳过
        }
    }

    private static JSONObject dump(SharedPreferences prefs) throws Exception {
        JSONObject out = new JSONObject();
        Map<String, ?> all = prefs.getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            String k = e.getKey();
            if (k == null || SKIP_KEYS.contains(k)) continue;
            Object v = e.getValue();
            JSONObject item = new JSONObject();
            if (v instanceof Boolean) {
                item.put("t", "b"); item.put("v", (Boolean) v);
            } else if (v instanceof Integer) {
                item.put("t", "i"); item.put("v", (Integer) v);
            } else if (v instanceof Long) {
                item.put("t", "l"); item.put("v", (Long) v);
            } else if (v instanceof Float) {
                item.put("t", "f"); item.put("v", ((Float) v).doubleValue());
            } else if (v instanceof String) {
                item.put("t", "s"); item.put("v", (String) v);
            } else {
                continue;
            }
            out.put(k, item);
        }
        return out;
    }

    private static void apply(SharedPreferences prefs, JSONObject entries) throws Exception {
        SharedPreferences.Editor ed = prefs.edit();
        java.util.Iterator<String> keys = entries.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            if (SKIP_KEYS.contains(k)) continue;
            JSONObject item = entries.optJSONObject(k);
            if (item == null) continue;
            String t = item.optString("t", "");
            switch (t) {
                case "b": ed.putBoolean(k, item.optBoolean("v")); break;
                case "i": ed.putInt(k, item.optInt("v")); break;
                case "l": ed.putLong(k, item.optLong("v")); break;
                case "f": ed.putFloat(k, (float) item.optDouble("v")); break;
                case "s": ed.putString(k, item.optString("v", "")); break;
                default: break;
            }
        }
        ed.apply();
    }
}
