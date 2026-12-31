package org.aquejuguem.app;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.ImageView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

public class GameGridAdapter extends BaseAdapter {
    private final ArrayList<GameItem> items = new ArrayList<>();

    public void setItems(List<GameItem> list) {
        items.clear();
        if (list != null) items.addAll(list);
        notifyDataSetChanged();
    }

    @Override
    public int getCount() {
        return items.size();
    }

    @Override
    public GameItem getItem(int position) {
        return items.get(position);
    }

    @Override
    public long getItemId(int position) {
        return items.get(position).id;
    }

    @Override
    public View getView(int position, View convertView, ViewGroup parent) {
        View v = convertView;
        Context ctx = parent.getContext();
        if (v == null) {
            v = LayoutInflater.from(ctx).inflate(R.layout.row_game_grid, parent, false);
        }
        GameItem g = items.get(position);
        ImageView image = v.findViewById(R.id.imageGrid);
        TextView name = v.findViewById(R.id.textGridName);
        TextView meta = v.findViewById(R.id.textGridMeta);
        TextView best = v.findViewById(R.id.textGridBest);
        String url = g.thumbUrl != null && !g.thumbUrl.isEmpty() ? g.thumbUrl : g.imageUrl;
        ImageLoader.load(image, url);
        name.setText(g.name);
        String metaText = GameFormat.meta(ctx, g);
        if (g.year > 0) metaText = metaText.isEmpty() ? String.valueOf(g.year) : g.year + " · " + metaText;
        meta.setText(metaText);
        String bestText = GameFormat.bestRecLine(g);
        if (bestText.isEmpty()) {
            best.setVisibility(View.GONE);
        } else {
            best.setVisibility(View.VISIBLE);
            best.setText(bestText);
        }
        return v;
    }
}
