package com.shrimpfarm.app.finance;

import android.widget.EditText;
import android.widget.Spinner;

/** 只读查看时禁止输入，但保留正常文字颜色，便于看清账目。 */
final class ReadOnlyInput {

    private ReadOnlyInput() {
    }

    static void lock(EditText et) {
        et.setFocusable(false);
        et.setFocusableInTouchMode(false);
        et.setClickable(false);
        et.setCursorVisible(false);
    }

    /** 下拉框只读：点不开但不能置灰，否则内容看不清。 */
    static void lockSpinner(Spinner sp) {
        sp.setEnabled(true);
        sp.setClickable(false);
        sp.setFocusable(false);
        sp.setFocusableInTouchMode(false);
        sp.setOnTouchListener((v, event) -> true);
    }
}
