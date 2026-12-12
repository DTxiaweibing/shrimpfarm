package com.shrimpfarm.app.hq;

import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.shrimpfarm.app.DatabaseHelper;
import com.shrimpfarm.app.R;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 校准行情：先确认远端有数据，再清空本地行情缓存，最后整段重新拉取。
 *
 * <p>顺序很重要：先取远端日期、再删本地，断网或远端为空时不会把还能用的缓存清掉。</p>
 */
public final class HqCalibration {

    public interface Callback {
        /** days 为重新落库的天数；error 为 null 表示成功。 */
        void onDone(int days, String error);
    }

    private static final String TAG = "HqCalibration";
    private static final String DATE_PATTERN = "yyyy-MM-dd";
    static final int WINDOW_DAYS = 365;

    private HqCalibration() {
    }

    /** 后台执行校准，回调切回主线程。 */
    public static void run(Context context, DatabaseHelper db, Callback callback) {
        new Thread(() -> {
            int days = 0;
            String error = null;
            try {
                days = calibrate(db, WINDOW_DAYS);
                if (days == 0) {
                    error = context.getString(R.string.hq_calibrate_empty);
                }
            } catch (Exception e) {
                Log.w(TAG, "校准行情失败: " + e.getMessage());
                error = String.valueOf(e.getMessage());
            }
            final int resultDays = days;
            final String resultError = error;
            new Handler(Looper.getMainLooper()).post(
                    () -> callback.onDone(resultDays, resultError));
        }, "hq-calibrate").start();
    }

    /** 清空本地行情后重拉整个窗口；远端窗口内没有数据时保留本地，返回 0。 */
    static int calibrate(DatabaseHelper db, int windowDays) throws IOException {
        SimpleDateFormat format = new SimpleDateFormat(DATE_PATTERN, Locale.CHINA);
        String today = format.format(new Date());
        Calendar from = Calendar.getInstance();
        from.add(Calendar.DAY_OF_YEAR, -(windowDays - 1));

        List<String> remote = HqSupabaseClient.fetchRemoteDates(format.format(from.getTime()), today);
        List<String> dates = planDates(today, remote, windowDays);
        if (dates.isEmpty()) return 0;

        db.getWritableDatabase().delete(DatabaseHelper.TABLE_MARKET_PRICES, null, null);
        return HqBackfill.fetchAndSave(db, dates).size();
    }

    /** 校准要重拉的日期：窗口内全部远端日期（本地缓存按“已清空”处理）。 */
    static List<String> planDates(String today, List<String> remoteDates, int windowDays) {
        return HqSyncPlanner.missingDates(today, Collections.emptyList(), remoteDates, windowDays);
    }
}
