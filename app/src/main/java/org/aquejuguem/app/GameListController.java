package org.aquejuguem.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.GridView;
import android.widget.ImageButton;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;

public class GameListController {
    private static final String TAG = "AQueJuguem";
    private static final String PREF_VIEW_MODE = "pref_view_mode";
    public static final int REQ_FILTER = 2001;

    public interface ShelfIdProvider {
        ArrayList<Long> getShelfIds();
    }

    private final Activity activity;
    private final Db db;
    private final ShelfIdProvider shelfProvider;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final View searchRow;
    private final EditText etSearch;
    private final ImageButton btnClearSearch;
    private final ImageButton btnViewMode;
    private final ImageButton btnSearch;
    private final ImageButton btnSort;
    private final ImageButton btnFilter;
    private final ListView listGames;
    private final GridView gridGames;
    private final TextView textItemCount;
    private final TextView emptyGames;
    private final ProgressBar progressGames;
    private final GameAdapter adapter = new GameAdapter();
    private final GameGridAdapter gridAdapter = new GameGridAdapter();
    private FilterCriteria criteria = new FilterCriteria();
    private int viewMode;
    private int generation;
    private boolean destroyed;

    private final Runnable searchRunnable = new Runnable() {
        @Override
        public void run() {
            updateTopIcons();
            refresh(true);
        }
    };

    public GameListController(Activity activity, View root, Db db, ShelfIdProvider shelfProvider) {
        this(activity, root, db, shelfProvider, null);
    }

    public GameListController(Activity activity, View root, Db db, ShelfIdProvider shelfProvider, FilterCriteria initial) {
        this.activity = activity;
        this.db = db;
        this.shelfProvider = shelfProvider;
        if (initial != null) criteria = initial.copy();
        viewMode = PreferenceManager.getDefaultSharedPreferences(activity).getInt(PREF_VIEW_MODE, 0);
        searchRow = root.findViewById(R.id.searchRow);
        etSearch = root.findViewById(R.id.etSearch);
        btnClearSearch = root.findViewById(R.id.btnClearSearch);
        btnViewMode = root.findViewById(R.id.btnViewMode);
        btnSearch = root.findViewById(R.id.btnSearch);
        btnSort = root.findViewById(R.id.btnSort);
        btnFilter = root.findViewById(R.id.btnFilter);
        listGames = root.findViewById(R.id.listGames);
        gridGames = root.findViewById(R.id.gridGames);
        textItemCount = root.findViewById(R.id.textItemCount);
        emptyGames = root.findViewById(R.id.emptyGames);
        progressGames = root.findViewById(R.id.progressGames);

        listGames.setAdapter(adapter);
        gridGames.setAdapter(gridAdapter);
        listGames.setOnItemClickListener((parent, view, position, id) -> openGame(position, adapter.getItem(position)));
        gridGames.setOnItemClickListener((parent, view, position, id) -> openGame(position, gridAdapter.getItem(position)));

        etSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                criteria.text = s == null ? "" : s.toString();
                btnClearSearch.setVisibility(criteria.text.isEmpty() ? View.GONE : View.VISIBLE);
                main.removeCallbacks(searchRunnable);
                main.postDelayed(searchRunnable, 250);
            }
        });

        btnClearSearch.setOnClickListener(v -> clearSearchText());
        btnSearch.setOnClickListener(v -> {
            if (searchRow.getVisibility() == View.VISIBLE) hideSearch();
            else showSearch();
        });
        btnSort.setOnClickListener(v -> showSortDialog());
        btnFilter.setOnClickListener(v -> openFilterActivity());
        btnViewMode.setOnClickListener(v -> toggleViewMode());
        updateTopIcons();
    }

    private void openGame(int position, GameItem game) {
        if (position < 0 || game == null) return;
        Intent i = new Intent(activity, GameActivity.class);
        i.putExtra("gameId", game.id);
        ArrayList<Long> ids = shelfProvider.getShelfIds();
        if (ids != null) {
            long[] arr = new long[ids.size()];
            for (int j = 0; j < arr.length; j++) arr[j] = ids.get(j);
            i.putExtra("shelfIds", arr);
        }
        activity.startActivity(i);
    }

    private void toggleViewMode() {
        viewMode = viewMode == 0 ? 1 : 0;
        SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(activity);
        p.edit().putInt(PREF_VIEW_MODE, viewMode).apply();
        if (adapter.getCount() > 0) {
            listGames.setVisibility(viewMode == 0 ? View.VISIBLE : View.GONE);
            gridGames.setVisibility(viewMode == 1 ? View.VISIBLE : View.GONE);
        }
        updateTopIcons();
    }

    private void showSearch() {
        searchRow.setVisibility(View.VISIBLE);
        etSearch.requestFocus();
        etSearch.postDelayed(() -> {
            if (destroyed) return;
            InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
            if (imm != null) imm.showSoftInput(etSearch, InputMethodManager.SHOW_IMPLICIT);
        }, 100);
        updateTopIcons();
    }

    private void clearSearchText() {
        main.removeCallbacks(searchRunnable);
        etSearch.setText("");
        criteria.text = "";
        btnClearSearch.setVisibility(View.GONE);
        refresh(true);
        updateTopIcons();
    }

    private void hideSearch() {
        InputMethodManager imm = (InputMethodManager) activity.getSystemService(Context.INPUT_METHOD_SERVICE);
        if (imm != null) imm.hideSoftInputFromWindow(etSearch.getWindowToken(), 0);
        searchRow.setVisibility(View.GONE);
        if (!criteria.text.isEmpty()) {
            main.removeCallbacks(searchRunnable);
            etSearch.setText("");
            criteria.text = "";
            btnClearSearch.setVisibility(View.GONE);
            refresh(true);
        }
        updateTopIcons();
    }

    private void showSortDialog() {
        final String[] options = stringArray(R.array.sort_options);
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_sort, null);
        final CheckBox reverse = view.findViewById(R.id.cbSortReverse);
        final ListView list = view.findViewById(R.id.listSortOptions);
        ArrayAdapter<String> sortAdapter = new ArrayAdapter<>(
                activity, android.R.layout.simple_list_item_single_choice, options);
        list.setAdapter(sortAdapter);
        list.setChoiceMode(ListView.CHOICE_MODE_SINGLE);
        list.setItemChecked(Math.max(0, Math.min(options.length - 1, criteria.sort)), true);
        reverse.setChecked(criteria.sortReverse);
        new AlertDialog.Builder(activity)
                .setTitle(R.string.sort_title)
                .setView(view)
                .setPositiveButton(R.string.filter_apply, (d, w) -> {
                    int choice = list.getCheckedItemPosition();
                    if (choice < 0) choice = criteria.sort;
                    criteria.sort = Math.max(0, Math.min(options.length - 1, choice));
                    criteria.sortReverse = reverse.isChecked();
                    updateTopIcons();
                    refresh(true);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private String[] stringArray(int res) {
        CharSequence[] cs = activity.getResources().getTextArray(res);
        String[] out = new String[cs.length];
        for (int i = 0; i < cs.length; i++) out[i] = cs[i].toString();
        return out;
    }

    private void openFilterActivity() {
        FilterCriteria copy = criteria.copy();
        ArrayList<Long> ids = shelfProvider.getShelfIds();
        copy.shelfIds.clear();
        if (ids != null) copy.shelfIds.addAll(ids);
        Intent i = new Intent(activity, FilterActivity.class);
        i.putExtras(copy.toBundle());
        activity.startActivityForResult(i, REQ_FILTER);
    }

    public void onActivityResult(int requestCode, int resultCode, Intent data) {
        if (requestCode == REQ_FILTER && resultCode == Activity.RESULT_OK && data != null) {
            criteria = FilterCriteria.fromBundle(data.getExtras());
            updateTopIcons();
            refresh(true);
        }
    }

    private void updateTopIcons() {
        int active = activity.getResources().getColor(R.color.colorPrimary);
        int normal = Color.rgb(55, 66, 62);
        btnSearch.setColorFilter((searchRow.getVisibility() == View.VISIBLE || criteria.hasText()) ? active : normal);
        btnClearSearch.setColorFilter(normal);
        btnViewMode.setImageResource(viewMode == 0 ? R.drawable.ic_action_grid : R.drawable.ic_action_list);
        btnViewMode.setColorFilter(viewMode == 1 ? active : normal);
        btnSort.setColorFilter((criteria.sort != 0 || criteria.sortReverse) ? active : normal);
        btnFilter.setColorFilter(criteria.activeCount() > 0 ? active : normal);
    }

    public String buildViewPresetJson() {
        try {
            org.json.JSONObject o = new org.json.JSONObject(criteria.toPresetJson());
            o.put("sort", criteria.sort);
            o.put("sortReverse", criteria.sortReverse);
            o.put("text", criteria.text == null ? "" : criteria.text);
            o.put("viewMode", viewMode);
            return o.toString();
        } catch (Exception e) {
            return criteria.toPresetJson();
        }
    }

    public void loadViewPreset(String data) {
        try {
            org.json.JSONObject o = new org.json.JSONObject(data);
            FilterCriteria loaded = FilterCriteria.fromPresetJson(data);
            loaded.sort = o.has("sort") ? o.optInt("sort", criteria.sort) : criteria.sort;
            loaded.sortReverse = o.has("sortReverse") ? o.optBoolean("sortReverse", criteria.sortReverse) : criteria.sortReverse;
            loaded.text = o.has("text") ? o.optString("text", "") : criteria.text;
            loaded.shelfIds.addAll(criteria.shelfIds);
            if (o.has("viewMode")) {
                viewMode = o.optInt("viewMode", viewMode) == 1 ? 1 : 0;
                SharedPreferences p = PreferenceManager.getDefaultSharedPreferences(activity);
                p.edit().putInt(PREF_VIEW_MODE, viewMode).apply();
            }
            criteria = loaded;
            main.removeCallbacks(searchRunnable);
            if (!etSearch.getText().toString().equals(criteria.text)) {
                etSearch.setText(criteria.text);
            }
            main.removeCallbacks(searchRunnable);
            if (criteria.text.isEmpty()) {
                searchRow.setVisibility(View.GONE);
                btnClearSearch.setVisibility(View.GONE);
            } else {
                searchRow.setVisibility(View.VISIBLE);
                btnClearSearch.setVisibility(View.VISIBLE);
            }
            if (adapter.getCount() > 0) {
                listGames.setVisibility(viewMode == 0 ? View.VISIBLE : View.GONE);
                gridGames.setVisibility(viewMode == 1 ? View.VISIBLE : View.GONE);
            }
            updateTopIcons();
            refresh(true);
        } catch (Exception e) {
            Log.w(TAG, "Could not load view preset", e);
        }
    }

    public void refresh(boolean showProgress) {
        if (destroyed) return;
        ArrayList<Long> ids = shelfProvider.getShelfIds();
        if (ids == null) ids = new ArrayList<>();
        final int gen = ++generation;
        if (ids.isEmpty()) {
            adapter.setItems(Collections.<GameItem>emptyList());
            gridAdapter.setItems(Collections.<GameItem>emptyList());
            textItemCount.setText("");
            progressGames.setVisibility(View.GONE);
            listGames.setVisibility(View.GONE);
            gridGames.setVisibility(View.GONE);
            emptyGames.setText(R.string.empty_no_active_collections);
            emptyGames.setVisibility(View.VISIBLE);
            return;
        }
        final FilterCriteria query = criteria.copy();
        query.shelfIds.clear();
        query.shelfIds.addAll(ids);
        if (showProgress) {
            progressGames.setVisibility(View.VISIBLE);
            listGames.setVisibility(View.GONE);
            gridGames.setVisibility(View.GONE);
            textItemCount.setText("");
            emptyGames.setVisibility(View.GONE);
        }
        new Thread(() -> {
            ArrayList<GameItem> found;
            try {
                found = db.searchGames(query);
            } catch (Exception e) {
                Log.w(TAG, "Game query failed", e);
                found = new ArrayList<>();
            }
            final ArrayList<GameItem> result = found;
            main.post(() -> {
                if (destroyed || gen != generation || activity.isFinishing()) return;
                progressGames.setVisibility(View.GONE);
                adapter.setItems(result);
                gridAdapter.setItems(result);
                textItemCount.setText(activity.getResources().getQuantityString(R.plurals.games_count, result.size(), result.size()));
                if (result.isEmpty()) {
                    listGames.setVisibility(View.GONE);
                    gridGames.setVisibility(View.GONE);
                    emptyGames.setText(R.string.empty_results);
                    emptyGames.setVisibility(View.VISIBLE);
                } else {
                    emptyGames.setVisibility(View.GONE);
                    listGames.setVisibility(viewMode == 0 ? View.VISIBLE : View.GONE);
                    gridGames.setVisibility(viewMode == 1 ? View.VISIBLE : View.GONE);
                }
            });
        }).start();
    }

    public void destroy() {
        destroyed = true;
        generation++;
        main.removeCallbacksAndMessages(null);
    }
}
