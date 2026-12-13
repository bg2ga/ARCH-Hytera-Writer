package com.ham.pdcwriter;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TableLayout;
import android.widget.TableRow;
import android.widget.TextView;

final class UiKit {
    static final int BG = Color.rgb(242, 246, 249);
    static final int CARD = Color.WHITE;
    static final int PRIMARY = Color.rgb(11, 94, 135);
    static final int PRIMARY_DARK = Color.rgb(7, 65, 96);
    static final int ACCENT = Color.rgb(0, 145, 160);
    static final int TEXT = Color.rgb(32, 43, 52);
    static final int MUTED = Color.rgb(92, 108, 120);
    static final int LINE = Color.rgb(218, 227, 234);
    static final int ROW_ALT = Color.rgb(247, 251, 253);
    static final int TABLE_HEADER = Color.rgb(7, 65, 96);
    static final int OK = Color.rgb(25, 135, 84);
    static final int WARN = Color.rgb(180, 83, 9);
    static final int DANGER = Color.rgb(190, 45, 45);

    private UiKit() {}

    static int dp(Context c, int value) {
        return Math.round(value * c.getResources().getDisplayMetrics().density);
    }

    static GradientDrawable rounded(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, (int) radiusDp));
        return d;
    }

    static GradientDrawable bordered(int fill, int stroke, Context c) {
        GradientDrawable d = rounded(fill, 12, c);
        d.setStroke(dp(c, 1), stroke);
        return d;
    }

    static LinearLayout root(Context c) {
        LinearLayout root = new LinearLayout(c);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        root.setBackgroundColor(BG);
        return root;
    }

    static TextView title(Context c, String text) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextColor(PRIMARY_DARK);
        v.setTextSize(23);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    static TextView text(Context c, String text, float size, int color) {
        TextView v = new TextView(c);
        v.setText(text);
        v.setTextColor(color);
        v.setTextSize(size);
        v.setGravity(Gravity.CENTER_VERTICAL);
        return v;
    }

    static TextView card(Context c, String text) {
        TextView v = text(c, text, 14, Color.WHITE);
        v.setPadding(dp(c, 13), dp(c, 11), dp(c, 13), dp(c, 11));
        v.setLineSpacing(dp(c, 2), 1.0f);
        GradientDrawable d = rounded(PRIMARY, 12, c);
        v.setBackground(d);
        return v;
    }

    static Button button(Context c, String text, int color) {
        Button b = new Button(c);
        b.setText(text);
        b.setTextSize(14);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setMinHeight(dp(c, 42));
        b.setPadding(dp(c, 8), dp(c, 4), dp(c, 8), dp(c, 4));
        b.setBackground(rounded(color, 10, c));
        return b;
    }

    static Button outlineButton(Context c, String text, int color) {
        Button b = button(c, text, Color.WHITE);
        b.setTextColor(color);
        b.setBackground(bordered(Color.WHITE, color, c));
        return b;
    }

    static EditText input(Context c, String hint, String value, boolean numeric) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setText(value == null ? "" : value);
        e.setTextSize(15);
        e.setTextColor(TEXT);
        e.setHintTextColor(MUTED);
        e.setSingleLine(true);
        e.setFocusable(true);
        e.setFocusableInTouchMode(true);
        e.setClickable(true);
        e.setPadding(dp(c, 10), dp(c, 7), dp(c, 10), dp(c, 7));
        e.setBackground(bordered(Color.WHITE, LINE, c));
        if (numeric) {
            e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED);
        }
        return e;
    }

    static LinearLayout labeledField(Context c, String label, View input) {
        LinearLayout box = new LinearLayout(c);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(0, dp(c, 5), 0, dp(c, 5));
        TextView l = text(c, label, 12, MUTED);
        box.addView(l, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        box.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return box;
    }

    static TextView sectionLabel(Context c, String text) {
        TextView v = text(c, text, 13, PRIMARY_DARK);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(dp(c, 2), dp(c, 10), dp(c, 2), dp(c, 4));
        return v;
    }

    static TableLayout table(Context c) {
        TableLayout table = new TableLayout(c);
        table.setBackground(rounded(CARD, 11, c));
        table.setPadding(dp(c, 1), dp(c, 1), dp(c, 1), dp(c, 1));
        return table;
    }

    static TextView tableHeaderCell(Context c, String text) {
        TextView v = text(c, text, 11, Color.WHITE);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setGravity(Gravity.CENTER_VERTICAL);
        v.setPadding(dp(c, 7), dp(c, 7), dp(c, 5), dp(c, 7));
        return v;
    }

    static TextView tableLabelCell(Context c, String text, boolean alt) {
        TextView v = text(c, text, 12, TEXT);
        v.setTypeface(Typeface.DEFAULT_BOLD);
        v.setPadding(dp(c, 9), dp(c, 7), dp(c, 5), dp(c, 7));
        v.setBackgroundColor(alt ? ROW_ALT : CARD);
        return v;
    }

    static void addTableRow(Context c, TableLayout table, String label, View value, boolean alt) {
        TableRow row = new TableRow(c);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackgroundColor(alt ? ROW_ALT : CARD);
        row.addView(tableLabelCell(c, label, false), new TableRow.LayoutParams(0, dp(c, 50), 1.0f));
        if (value instanceof TextView) {
            ((TextView) value).setPadding(dp(c, 8), dp(c, 5), dp(c, 8), dp(c, 5));
        }
        row.addView(value, new TableRow.LayoutParams(0, dp(c, 50), 1.65f));
        table.addView(row, new TableLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    static TableRow tableHeader(Context c, String left, String right) {
        TableRow row = new TableRow(c);
        row.setBackgroundColor(TABLE_HEADER);
        row.addView(tableHeaderCell(c, left), new TableRow.LayoutParams(0, dp(c, 36), 1.0f));
        row.addView(tableHeaderCell(c, right), new TableRow.LayoutParams(0, dp(c, 36), 1.65f));
        return row;
    }
    static TextView status(Context c) {
        TextView v = text(c, "", 12, MUTED);
        v.setPadding(dp(c, 4), dp(c, 5), dp(c, 4), dp(c, 5));
        return v;
    }

    static LinearLayout row(Context c) {
        LinearLayout row = new LinearLayout(c);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        return row;
    }

    static void weight(View v, float weight) {
        v.setLayoutParams(new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, weight));
    }
}
