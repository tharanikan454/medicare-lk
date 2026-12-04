package com.medicarelk.app.ui;

import android.view.LayoutInflater;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;
import com.medicarelk.app.databinding.ItemCatalogBinding;

final class CatalogAdapter extends ListAdapter<CatalogAdapter.Card, CatalogAdapter.Holder> {
    record Card(String key, String name, String subtitle, String meta, String availability, String badge,
                int art, String actionLabel, Runnable open, Runnable action) {}

    CatalogAdapter() {
        super(new DiffUtil.ItemCallback<>() {
            @Override public boolean areItemsTheSame(@NonNull Card a, @NonNull Card b) { return a.key().equals(b.key()); }
            @Override public boolean areContentsTheSame(@NonNull Card a, @NonNull Card b) {
                return a.name().equals(b.name()) && a.subtitle().equals(b.subtitle()) && a.meta().equals(b.meta())
                        && a.availability().equals(b.availability()) && a.badge().equals(b.badge())
                        && a.art() == b.art() && a.actionLabel().equals(b.actionLabel());
            }
        });
    }

    @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
        return new Holder(ItemCatalogBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));
    }

    @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
        bind(holder.binding, getItem(position));
    }

    static void bind(ItemCatalogBinding b, Card card) {
        b.image.setImageResource(card.art());
        b.image.setBackgroundColor(android.graphics.Color.TRANSPARENT);
        b.image.setClipToOutline(true);
        android.graphics.drawable.GradientDrawable shape = new android.graphics.drawable.GradientDrawable();
        shape.setColor(0xFFF2ECFC);
        shape.setCornerRadius(13 * b.image.getResources().getDisplayMetrics().density);
        b.image.setBackground(shape);
        boolean featured = !card.badge().isEmpty();
        b.badge.setText(card.badge());
        b.badge.setVisibility(featured ? android.view.View.VISIBLE : android.view.View.GONE);
        b.getRoot().setStrokeColor(androidx.core.content.ContextCompat.getColor(b.getRoot().getContext(),
                featured ? com.medicarelk.app.R.color.soft_purple : com.medicarelk.app.R.color.line));
        b.title.setText(card.name());
        b.subtitle.setText(card.subtitle());
        b.metadata.setText(card.meta());
        b.availability.setText(card.availability());
        b.action.setText(card.actionLabel());
        b.getRoot().setOnClickListener(view -> card.open().run());
        b.action.setOnClickListener(view -> card.action().run());
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final ItemCatalogBinding binding;
        Holder(ItemCatalogBinding binding) { super(binding.getRoot()); this.binding = binding; }
    }
}
