package org.acerhizm.cammod;

import android.content.Context;
import android.text.InputFilter;
import android.widget.EditText;
import android.widget.FrameLayout;

/** Single-line text dialog for the watermark fields. */
final class TextInput {
    interface Callback { void onText(String text); }

    /** Watermark text is drawn on one line; keep it to a sane length. */
    private static final int MAX_LENGTH = 40;

    private TextInput() {}

    static void show(Context ctx, String title, String current, final Callback cb) {
        final EditText field = new EditText(ctx);
        field.setSingleLine(true);
        field.setFilters(new InputFilter[] { new InputFilter.LengthFilter(MAX_LENGTH) });
        field.setText(current);
        field.setSelection(field.length());

        FrameLayout box = new FrameLayout(ctx);
        int pad = ColorPicker.dp(ctx, 20);
        box.setPadding(pad, ColorPicker.dp(ctx, 8), pad, 0);
        box.addView(field);

        miuix.appcompat.app.AlertDialog.a b = new miuix.appcompat.app.AlertDialog.a(ctx);
        b.H(title);
        b.J(box);
        b.B(ctx.getString(android.R.string.ok), (d, w) -> cb.onText(field.getText().toString().trim()));
        b.s(ctx.getString(android.R.string.cancel), null);
        b.u(I18n.get(ctx, "reset"), (d, w) -> cb.onText(""));
        b.K();
    }
}
