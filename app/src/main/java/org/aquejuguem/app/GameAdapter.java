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

public class GameAdapter extends BaseAdapter {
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
            v = LayoutInflater.from(ctx).inflate(R.layout.row_result, parent, false);
        }
        GameItem g = items.get(position);
        ImageView image = v.findViewById(R.id.imageResult);
        TextView name = v.findViewById(R.id.textResultName);
        TextView meta = v.findViewById(R.id.textResultMeta);
        TextView best = v.findViewById(R.id.textResultBest);
        TextView ratings = v.findViewById(R.id.textResultRatings);
        TextView shelves = v.findViewById(R.id.textResultShelves);
        String url = g.thumbUrl != null && !g.thumbUrl.isEmpty() ? g.thumbUrl : g.imageUrl;
        ImageLoader.load(image, url);
        name.setText(g.year > 0 ? ctx.getString(R.string.game_name_year, g.name, g.year) : g.name);
        meta.setText(GameFormat.meta(ctx, g));
        String bestText = GameFormat.bestRecLine(g);
        if (bestText.isEmpty()) {
            best.setVisibility(View.GONE);
        } else {
            best.setVisibility(View.VISIBLE);
            best.setText(bestText);
        }
        ratings.setText(GameFormat.ratings(ctx, g));
        shelves.setText(GameFormat.shelves(ctx, g));
        return v;
    }
}
