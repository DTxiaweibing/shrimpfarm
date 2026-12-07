package com.shrimpfarm.app.finance;

/** Builds the compact goods-detail line shown under an AR/AP bill; labels come from resources. */
public final class ArApBillDetail {

    public interface Labels {
        String carNo();

        String weight();

        String price();

        String specs();
    }

    private ArApBillDetail() {
    }

    public static String text(ArApBill bill, Labels labels) {
        return text(bill.carNo, bill.weight, bill.price, bill.specs, labels);
    }

    public static String text(String carNo, double weight, double price, String specs, Labels labels) {
        StringBuilder out = new StringBuilder();
        appendPart(out, labels.carNo(), carNo);
        if (weight > 0) appendPart(out, labels.weight(), number(weight));
        if (price > 0) appendPart(out, labels.price(), number(price));
        appendPart(out, labels.specs(), specs);
        return out.toString();
    }

    private static void appendPart(StringBuilder out, String label, String value) {
        if (value == null || value.trim().isEmpty()) return;
        if (out.length() > 0) out.append("  ");
        out.append(label).append(' ').append(value.trim());
    }

    private static String number(double value) {
        double rounded = Math.round(value * 100) / 100.0;
        if (rounded == Math.rint(rounded)) return String.valueOf((long) rounded);
        String text = String.valueOf(rounded);
        while (text.endsWith("0")) text = text.substring(0, text.length() - 1);
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }
}
