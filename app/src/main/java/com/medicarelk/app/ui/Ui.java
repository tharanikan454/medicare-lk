package com.medicarelk.app.ui;

import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.*;
import android.view.inputmethod.EditorInfo;
import android.widget.*;
import androidx.annotation.DrawableRes;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.medicarelk.app.R;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

final class Ui {
    final ScreenFragment s;
    final MainActivity c;
    final int ink, muted, royal, lavender, canvas, white, line, fade, green, danger;
    Ui(ScreenFragment screen) {
        s = screen;
        c = screen.nav;
        ink = color(R.color.ink); muted = color(R.color.muted); royal = color(R.color.royal);
        lavender = color(R.color.lavender); canvas = color(R.color.canvas); white = color(R.color.white);
        line = color(R.color.line); fade = color(R.color.fade); green = color(R.color.success); danger = color(R.color.error);
    }
    int color(int id) { return ContextCompat.getColor(c, id); }
    int dp(float value) { return Math.round(value * c.getResources().getDisplayMetrics().density); }
    ColorStateList tint(int value) { return ColorStateList.valueOf(value); }

    GradientDrawable shape(int fill, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        if (stroke != 0) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    TextView text(String value, float size, int color, boolean bold) {
        TextView out = new TextView(c);
        out.setText(value);
        out.setTextSize(size);
        out.setTextColor(color);
        out.setFontFeatureSettings("kern");
        out.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
        out.setIncludeFontPadding(false);
        out.setLineSpacing(dp(3), 1);
        return out;
    }

    TextView label(LinearLayout into, String value, float size, int color, boolean bold) {
        TextView out = text(value, size, color, bold);
        into.addView(out, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        return out;
    }

    void headline(LinearLayout into, String title, String detail) {
        TextView heading = label(into, title, 29, ink, true);
        ViewCompat.setAccessibilityHeading(heading, true);
        if (!detail.isEmpty()) {
            space(into, 6);
            label(into, detail, 15, muted, false);
        }
        space(into, 18);
    }

    void top(String title, boolean back, int actionIcon, String actionName, Runnable action) {
        LinearLayout bar = s.binding.topBar;
        bar.setVisibility(View.VISIBLE);
        bar.removeAllViews();
        if (back) bar.addView(iconButton(R.drawable.ic_arrow_back, "Back", c::back));
        else {
            ImageView mark = icon(R.drawable.medicare_mark, 42);
            bar.addView(mark, new LinearLayout.LayoutParams(dp(42), dp(42)));
        }
        TextView caption = text(title, back ? 18 : 21, ink, true);
        LinearLayout.LayoutParams name = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        name.setMarginStart(dp(back ? 8 : 10));
        bar.addView(caption, name);
        if (actionIcon != 0) bar.addView(iconButton(actionIcon, actionName, action));
    }

    void top(String title) { top(title, true, 0, "", null); }

    void space(LinearLayout into, int height) { into.addView(new Space(c), new LinearLayout.LayoutParams(1, dp(height))); }

    LinearLayout column() {
        LinearLayout result = new LinearLayout(c);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }
    LinearLayout row() {
        LinearLayout result = new LinearLayout(c);
        result.setOrientation(LinearLayout.HORIZONTAL);
        result.setGravity(Gravity.CENTER_VERTICAL);
        return result;
    }

    LinearLayout card(LinearLayout parent, int fill, int padding) {
        MaterialCardView card = new MaterialCardView(c);
        card.setRadius(dp(20));
        card.setCardBackgroundColor(fill);
        card.setCardElevation(0);
        card.setStrokeWidth(fill == white ? dp(1) : 0);
        card.setStrokeColor(line);
        card.setPreventCornerOverlap(false);
        parent.addView(card, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        LinearLayout content = column();
        content.setPadding(dp(padding), dp(padding), dp(padding), dp(padding));
        card.addView(content, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        return content;
    }

    void section(LinearLayout body, String headline) {
        TextView heading = label(body, headline, 19, ink, true);
        ViewCompat.setAccessibilityHeading(heading, true);
        space(body, 10);
    }

    void section(LinearLayout body, String title, String link, Runnable action) {
        LinearLayout row = row();
        body.addView(row, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        TextView t = text(title, 19, ink, true);
        ViewCompat.setAccessibilityHeading(t, true);
        row.addView(t, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
        row.addView(button(link, 2, action));
        space(body, 3);
    }

    ImageView icon(@DrawableRes int resource, int size) {
        ImageView icon = new ImageView(c);
        icon.setImageResource(resource);
        icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        icon.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        return icon;
    }

    View iconButton(@DrawableRes int resource, String description, Runnable action) {
        ImageButton button = new ImageButton(c);
        button.setImageResource(resource);
        button.setScaleType(ImageView.ScaleType.CENTER);
        button.setBackground(new RippleDrawable(tint(0x296339B8), shape(lavender, 15, 0), null));
        button.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        button.setContentDescription(description);
        click(button, action);
        return button;
    }

    View iconTile(int icon, int size) {
        FrameLayout tile = new FrameLayout(c);
        tile.setBackground(shape(lavender, 13, 0));
        tile.setLayoutParams(new LinearLayout.LayoutParams(dp(size), dp(size)));
        ImageView image = icon(icon, 23);
        tile.addView(image, new FrameLayout.LayoutParams(dp(23), dp(23), Gravity.CENTER));
        return tile;
    }

    MaterialButton button(String title, int style, Runnable action) {
        MaterialButton button = new MaterialButton(c, null,
                style == 2 ? com.google.android.material.R.attr.borderlessButtonStyle : com.google.android.material.R.attr.materialButtonStyle);
        button.setText(title);
        button.setAllCaps(false);
        button.setTextSize(style == 2 ? 13 : 15);
        button.setCornerRadius(dp(16));
        button.setMinHeight(dp(style == 2 ? 48 : 56));
        button.setMinimumHeight(dp(style == 2 ? 48 : 56));
        button.setInsetTop(0);
        button.setInsetBottom(0);
        button.setElevation(0);
        button.setStateListAnimator(null);
        if (s.motion()) {
            android.animation.StateListAnimator press = new android.animation.StateListAnimator();
            press.addState(new int[]{android.R.attr.state_pressed}, scale(button, .985f, 100));
            press.addState(new int[]{}, scale(button, 1f, 100));
            button.setStateListAnimator(press);
        }
        button.setTextColor(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                new int[]{muted, style == 0 ? white : royal}));
        if (style == 0) {
            button.setBackgroundTintList(new ColorStateList(new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                    new int[]{line, royal}));
        } else if (style == 1) button.setBackgroundTintList(tint(lavender));
        else button.setBackgroundTintList(tint(0));
        click(button, action);
        return button;
    }

    MaterialButton button(LinearLayout into, String title, int style, Runnable action) {
        MaterialButton button = button(title, style, action);
        into.addView(button, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        return button;
    }

    void click(View view, Runnable action) {
        if (action == null) return;
        view.setOnClickListener(v -> {
            if (s.model.haptics) v.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            action.run();
        });
    }

    private android.animation.ObjectAnimator scale(View view, float value, long duration) {
        var animate = android.animation.ObjectAnimator.ofPropertyValuesHolder(view,
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_X, value),
                android.animation.PropertyValuesHolder.ofFloat(View.SCALE_Y, value));
        animate.setDuration(duration);
        return animate;
    }
    void menu(LinearLayout parent, int icon, String title, String sub, Runnable action) {
        LinearLayout row = row();
        row.setPadding(dp(8), dp(8), dp(8), dp(8));
        row.setMinimumHeight(dp(56));
        parent.addView(row, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        row.addView(iconTile(icon, 40));
        LinearLayout copy = column();
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
        p.setMarginStart(dp(10));
        row.addView(copy, p);
        label(copy, title, 15, ink, true);
        if (!sub.isEmpty()) {
            space(copy, 3);
            label(copy, sub, 13, muted, false);
        }
        row.addView(icon(R.drawable.ic_next, 23));
        row.setBackground(new RippleDrawable(tint(0x206339B8), shape(white, 11, 0), null));
        row.setFocusable(true);
        click(row, action);
    }

    void empty(LinearLayout parent, int icon, String title, String body, String action, Runnable effect) {
        LinearLayout content = card(parent, white, 17);
        content.addView(iconTile(icon, 49));
        space(content, 10);
        label(content, title, 17, ink, true);
        space(content, 4);
        label(content, body, 14, muted, false);
        if (effect != null) {
            space(content, 12);
            button(content, action, 1, effect);
        }
        if (s.motion()) {
            content.setAlpha(0);
            content.animate().alpha(1).setDuration(240).start();
        }
    }

    record Field(TextInputLayout layout, TextInputEditText edit) {
        String value() { return edit.getText() == null ? "" : edit.getText().toString(); }
        void error(String value) { layout.setError(value); }
        void put(String value) { edit.setText(value); }
    }

    Field field(LinearLayout parent, String hint, int inputType, String initial) {
        TextInputLayout box = new TextInputLayout(c, null, com.google.android.material.R.attr.textInputOutlinedStyle);
        box.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        box.setBoxBackgroundColor(white);
        box.setBoxCornerRadii(dp(15), dp(15), dp(15), dp(15));
        box.setHint(hint);
        box.setHintTextColor(tint(royal));
        if ((inputType & InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_PASSWORD) {
            box.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
            box.setEndIconContentDescription("Show or hide password");
        }
        TextInputEditText edit = new TextInputEditText(box.getContext());
        edit.setTextSize(16);
        edit.setInputType(inputType);
        edit.setText(initial);
        edit.setMinHeight(dp(56));
        edit.setImeOptions(EditorInfo.IME_ACTION_NEXT);
        if ((inputType & InputType.TYPE_TEXT_FLAG_MULTI_LINE) != 0) {
            edit.setMinLines(4);
            edit.setGravity(Gravity.TOP | Gravity.START);
        } else edit.setSingleLine(true);
        edit.setSaveEnabled(false);
        box.addView(edit, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        parent.addView(box, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        space(parent, 11);
        Field field = new Field(box, edit);
        onText(edit, value -> { if (box.getError() != null) box.setError(null); });
        return field;
    }

    void onText(EditText edit, Consumer<String> change) {
        edit.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { change.accept(s.toString()); }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    Spinner select(LinearLayout parent, String label, List<String> values, String selected) {
        TextView caption = label(parent, label, 14, muted, true);
        Spinner spinner = new Spinner(c, Spinner.MODE_DROPDOWN);
        spinner.setId(View.generateViewId());
        caption.setLabelFor(spinner.getId());
        spinner.setMinimumHeight(dp(48));
        spinner.setPadding(dp(8), 0, dp(6), 0);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(c, android.R.layout.simple_spinner_item, new ArrayList<>(values));
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinner.setAdapter(adapter);
        spinner.setSelection(Math.max(0, values.indexOf(selected)));
        parent.addView(spinner, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
        space(parent, 8);
        return spinner;
    }

    View progress(LinearLayout parent) {
        CircularProgressIndicator indicator = new CircularProgressIndicator(c);
        indicator.setIndeterminate(true);
        indicator.setIndicatorSize(dp(26));
        indicator.setIndicatorColor(royal);
        indicator.setContentDescription(c.getString(R.string.loading));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(42), dp(42));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(10);
        params.bottomMargin = dp(10);
        parent.addView(indicator, params);
        return indicator;
    }

    void confirm(String title, String message, String negative, String positive, Runnable yes) {
        new MaterialAlertDialogBuilder(c).setTitle(title).setMessage(message).setNegativeButton(negative, null)
                .setPositiveButton(positive, (dialog, which) -> yes.run()).show();
    }

    void message(String text) {
        if (s.binding == null) return;
        com.google.android.material.snackbar.Snackbar.make(s.binding.getRoot(), text,
                com.google.android.material.snackbar.Snackbar.LENGTH_LONG).show();
    }

    void detail(LinearLayout parent, String title, String value) {
        label(parent, title, 13, muted, true);
        space(parent, 3);
        label(parent, value, 15, ink, false);
        space(parent, 12);
    }

    static String chosen(Spinner view) { return String.valueOf(view.getSelectedItem()); }
    static String safe(String text) { return text == null ? "" : text; }
}
