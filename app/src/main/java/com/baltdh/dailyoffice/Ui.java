package com.baltdh.dailyoffice;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

/** Fábrica dos componentes visuais. As cores vêm dos recursos e acompanham o modo escuro. */
final class Ui {
    private final Context context;
    private final float density;

    Ui(Context context) {
        this.context = context;
        density = context.getResources().getDisplayMetrics().density;
    }

    int dp(int value) { return Math.round(value * density); }

    int color(int resource) { return context.getColor(resource); }

    LinearLayout column() {
        LinearLayout layout = new LinearLayout(context);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    LinearLayout row() {
        LinearLayout layout = new LinearLayout(context);
        layout.setGravity(Gravity.CENTER_VERTICAL);
        return layout;
    }

    LinearLayout card() {
        LinearLayout card = column();
        card.setPadding(dp(18), dp(16), dp(18), dp(16));
        GradientDrawable background = rounded(R.color.surface, 20);
        background.setStroke(dp(1), color(R.color.outline));
        card.setBackground(background);
        return card;
    }

    TextView text(String value, int size, int colorResource, boolean bold) {
        TextView view = new TextView(context);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color(colorResource));
        if (bold) view.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return view;
    }

    Button button(String label, int backgroundResource, int textResource) {
        Button button = new Button(context);
        button.setText(label);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setStateListAnimator(null);
        button.setMinHeight(dp(48));
        button.setPadding(dp(12), 0, dp(12), 0);
        paint(button, backgroundResource, textResource);
        return button;
    }

    Button primaryButton(String label) { return button(label, R.color.primary, R.color.on_primary); }

    Button softButton(String label) { return button(label, R.color.primary_soft, R.color.primary); }

    void paint(Button button, int backgroundResource, int textResource) {
        button.setBackground(ripple(rounded(backgroundResource, 14)));
        button.setTextColor(color(textResource));
    }

    /** Destaca a opção ativa de um grupo. */
    void paintChoice(Button button, boolean selected) {
        paint(button, selected ? R.color.primary : R.color.primary_soft,
                selected ? R.color.on_primary : R.color.primary);
        button.setSelected(selected);
    }

    EditText field(int id, String hint, int inputType) {
        EditText field = new EditText(context);
        field.setId(id);
        field.setSingleLine(true);
        field.setTextSize(16);
        field.setTextColor(color(R.color.ink));
        field.setHintTextColor(color(R.color.muted));
        field.setHint(hint);
        field.setInputType(inputType);
        field.setMinHeight(dp(50));
        field.setPadding(dp(14), dp(12), dp(14), dp(12));
        field.setBackground(outlined());
        return field;
    }

    GradientDrawable outlined() {
        GradientDrawable background = rounded(R.color.field, 14);
        background.setStroke(dp(1), color(R.color.outline));
        return background;
    }

    /** Campo de seleção com a seta que indica a lista. */
    Drawable dropdown() {
        Drawable arrow = context.getDrawable(R.drawable.ic_expand).mutate();
        arrow.setTint(color(R.color.muted));
        LayerDrawable layers = new LayerDrawable(new Drawable[]{outlined(), arrow});
        layers.setLayerGravity(1, Gravity.CENTER_VERTICAL | Gravity.END);
        layers.setLayerSize(1, dp(24), dp(24));
        layers.setLayerInsetEnd(1, dp(12));
        return layers;
    }

    ArrayAdapter<String> choices(String[] values) {
        return new ArrayAdapter<String>(context, android.R.layout.simple_spinner_dropdown_item, values) {
            @Override public View getView(int position, View convert, ViewGroup parent) {
                View view = style(super.getView(position, convert, parent));
                view.setPadding(dp(14), 0, dp(44), 0);
                return view;
            }
            @Override public View getDropDownView(int position, View convert, ViewGroup parent) {
                return style(super.getDropDownView(position, convert, parent));
            }
            private View style(View view) {
                ((TextView) view).setTextColor(color(R.color.ink));
                ((TextView) view).setTextSize(16);
                return view;
            }
        };
    }

    ImageView icon(int drawable, int colorResource) {
        ImageView icon = new ImageView(context);
        icon.setImageResource(drawable);
        icon.setImageTintList(ColorStateList.valueOf(color(colorResource)));
        return icon;
    }

    ImageView badge(int drawable, int backgroundResource, int iconResource) {
        ImageView icon = icon(drawable, iconResource);
        icon.setPadding(dp(10), dp(10), dp(10), dp(10));
        icon.setBackground(rounded(backgroundResource, 14));
        return icon;
    }

    GradientDrawable rounded(int colorResource, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color(colorResource));
        shape.setCornerRadius(dp(radius));
        return shape;
    }

    GradientDrawable hero() {
        GradientDrawable shape = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{color(R.color.hero_start), color(R.color.hero_end)});
        shape.setCornerRadius(dp(24));
        return shape;
    }

    Drawable ripple(Drawable content) {
        return new RippleDrawable(ColorStateList.valueOf(color(R.color.muted) & 0x33FFFFFF), content, content);
    }

    LinearLayout.LayoutParams below(int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(top);
        return params;
    }

    /** Divide a linha em partes iguais; left é o espaço até o item anterior. */
    LinearLayout.LayoutParams share(int left) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, -2, 1);
        params.leftMargin = dp(left);
        return params;
    }
}
