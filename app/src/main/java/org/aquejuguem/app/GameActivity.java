package org.aquejuguem.app;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;

public class GameActivity extends Activity {
    private final Handler main = new Handler(Looper.getMainLooper());
    private long[] shelfIds;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_game);
        long gameId = getIntent().getLongExtra("gameId", -1);
        shelfIds = getIntent().getLongArrayExtra("shelfIds");
        Db db = new Db(this);
        final GameItem g;
        final ArrayList<GameShelfStatus> statuses;
        final GameTags tags;
        try {
            g = db.getGame(gameId);
            statuses = g == null ? new ArrayList<>() : db.getGameShelves(gameId);
            tags = g == null ? new GameTags() : db.getGameTags(gameId);
        } finally {
            db.close();
        }
        if (g == null) {
            Util.toast(this, getString(R.string.game_not_found));
            finish();
            return;
        }
        setTitle(getString(R.string.title_game));
        TextView title = findViewById(R.id.textGameTitle);
        TextView meta = findViewById(R.id.textGameMeta);
        TextView ratings = findViewById(R.id.textGameRatings);
        TextView extra = findViewById(R.id.textGameExtra);
        TextView tagsView = findViewById(R.id.textGameTags);
        TextView shelves = findViewById(R.id.textGameShelves);
        ImageView thumb = findViewById(R.id.imageGame);
        Button open = findViewById(R.id.btnOpenBgg);
        title.setText(g.year > 0 ? getString(R.string.game_name_year, g.name, g.year) : g.name);
        meta.setText(GameFormat.meta(this, g));
        ratings.setText(buildRatingsLocalized(g));
        String extraText = buildExtra(g);
        if (extraText.isEmpty()) {
            extra.setVisibility(View.GONE);
        } else {
            extra.setText(extraText);
        }
        if (tags.isEmpty()) {
            tagsView.setVisibility(View.GONE);
        } else {
            tagsView.setText(buildClickableTags(tags));
            tagsView.setMovementMethod(LinkMovementMethod.getInstance());
        }
        shelves.setText(buildShelves(statuses));
        if (g.thumbUrl != null && !g.thumbUrl.isEmpty()) {
            loadThumb(g.thumbUrl, thumb);
        } else {
            thumb.setVisibility(View.GONE);
        }
        open.setOnClickListener(v -> Util.openUrl(this, "https://boardgamegeek.com/boardgame/" + g.bggId));
        View poweredBy = findViewById(R.id.imgPoweredByBgg);
        if (poweredBy != null) poweredBy.setOnClickListener(v -> Util.openUrl(this, Util.BGG_HOME));
    }

    private String buildExtra(GameItem g) {
        ArrayList<String> parts = new ArrayList<>();
        if (g.weight > 0f) parts.add(getString(R.string.game_weight, g.weight));
        if (g.type != null && !g.type.isEmpty()) {
            if ("boardgameexpansion".equals(g.type)) parts.add(getString(R.string.game_type_expansion));
            else parts.add(getString(R.string.game_type_boardgame));
        }
        String best = GameFormat.playersList(g.bestPlayers);
        if (!best.isEmpty()) parts.add(getString(R.string.game_best_with, best));
        String rec = GameFormat.playersList(g.recPlayers);
        if (!rec.isEmpty()) parts.add(getString(R.string.game_recommended_for, rec));
        return GameFormat.join(parts, " · ");
    }

    private String buildRatingsLocalized(GameItem g) {
        ArrayList<String> parts = new ArrayList<>();
        if (g.bggAvg > 0f) {
            if (g.bggRank > 0) parts.add(getString(R.string.rating_bgg_rank, g.bggAvg, g.bggRank));
            else parts.add(getString(R.string.rating_bgg, g.bggAvg));
        }
        return parts.isEmpty() ? getString(R.string.no_ratings) : GameFormat.join(parts, " · ");
    }

    private SpannableStringBuilder buildClickableTags(GameTags tags) {
        SpannableStringBuilder sb = new SpannableStringBuilder();
        appendTagLinks(sb, R.string.game_categories, tags.categories, "category");
        appendTagLinks(sb, R.string.game_mechanics, tags.mechanics, "mechanic");
        appendTagLinks(sb, R.string.game_families, tags.families, "family");
        appendTagLinks(sb, R.string.game_designers, tags.designers, "designer");
        appendTagLinks(sb, R.string.game_publishers, tags.publishers, "publisher");
        return sb;
    }

    private void appendTagLinks(SpannableStringBuilder sb, int labelRes, ArrayList<String> values, final String kind) {
        if (values == null || values.isEmpty()) return;
        if (sb.length() > 0) sb.append("\n");
        sb.append(getString(labelRes)).append(": ");
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(", ");
            final String value = values.get(i);
            int start = sb.length();
            sb.append(value);
            int end = sb.length();
            sb.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    openTagResults(kind, value);
                }

                @Override
                public void updateDrawState(TextPaint ds) {
                    super.updateDrawState(ds);
                    ds.setColor(getResources().getColor(R.color.colorPrimary));
                    ds.setUnderlineText(false);
                }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private void openTagResults(String kind, String value) {
        Intent i = new Intent(this, TagResultsActivity.class);
        i.putExtra("tagKind", kind);
        i.putExtra("tagValue", value);
        i.putExtra("shelfIds", shelfIds);
        startActivity(i);
    }

    private String buildShelves(ArrayList<GameShelfStatus> statuses) {
        if (statuses.isEmpty()) return getString(R.string.status_none);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < statuses.size(); i++) {
            if (i > 0) sb.append("\n");
            GameShelfStatus s = statuses.get(i);
            ArrayList<String> parts = new ArrayList<>();
            if (s.own) parts.add(getString(R.string.status_own));
            if (s.wishlist) parts.add(getString(R.string.status_wishlist));
            if (s.fortrade) parts.add(getString(R.string.status_trade));
            if (s.preordered) parts.add(getString(R.string.status_preorder));
            if (s.userRating > 0f) parts.add(getString(R.string.rating_mine_short, s.userRating));
            if (s.numplays > 0) parts.add(getString(R.string.plays_count, s.numplays));
            if (s.acquisitionDate != null && !s.acquisitionDate.isEmpty()) {
                parts.add(getString(R.string.game_acquisition_date, s.acquisitionDate));
            }
            sb.append(s.username).append(": ");
            sb.append(parts.isEmpty() ? getString(R.string.status_none) : GameFormat.join(parts, " · "));
        }
        return sb.toString();
    }

    private void loadThumb(final String urlStr, final ImageView image) {
        new Thread(() -> {
            Bitmap bmp = null;
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(urlStr).openConnection();
                conn.setConnectTimeout(15000);
                conn.setReadTimeout(20000);
                conn.setRequestProperty("User-Agent", "AQueJuguem/1.0");
                if (conn.getResponseCode() == 200) {
                    try (InputStream in = conn.getInputStream()) {
                        bmp = BitmapFactory.decodeStream(in);
                    }
                }
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
            }
            final Bitmap result = bmp;
            main.post(() -> {
                if (isFinishing()) return;
                if (result != null) image.setImageBitmap(result);
                else image.setVisibility(View.GONE);
            });
        }).start();
    }
}
