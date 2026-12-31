package org.aquejuguem.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.BaseAdapter;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.NumberPicker;
import android.widget.TextView;

import java.text.Collator;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

public class FilterActivity extends Activity {
    private static final int F_OWN = 0;
    private static final int F_PLAYERS = 1;
    private static final int F_BEST = 2;
    private static final int F_REC = 3;
    private static final int F_TIME = 4;
    private static final int F_YEAR = 5;
    private static final int F_TYPE = 6;
    private static final int F_AGE = 7;
    private static final int F_WEIGHT = 8;
    private static final int F_BGG = 9;
    private static final int F_MINE = 10;
    private static final int F_PLAYS = 11;
    private static final int F_TRADE = 12;
    private static final int F_WISHLIST = 13;
    private static final int F_PREORDER = 14;
    private static final int F_CATEGORY = 15;
    private static final int F_MECHANIC = 16;
    private static final int F_FAMILY = 17;
    private static final int F_DESIGNER = 18;
    private static final int F_PUBLISHER = 19;

    private static final int HEADER = -1;
    private static final int[] GROUP_GAME = {
            F_TYPE, F_PLAYERS, F_BEST, F_REC, F_TIME, F_WEIGHT, F_AGE, F_YEAR
    };
    private static final int[] GROUP_TAGS = {
            F_CATEGORY, F_MECHANIC, F_FAMILY, F_DESIGNER, F_PUBLISHER
    };
    private static final int[] GROUP_RATINGS = {F_BGG, F_MINE};
    private static final int[] GROUP_PLAYS = {F_PLAYS};
    private static final int[] GROUP_STATUS = {F_OWN, F_TRADE, F_WISHLIST, F_PREORDER};

    private static class Entry {
        final int filterId;
        final int headerRes;
        Entry(int filterId, int headerRes) {
            this.filterId = filterId;
            this.headerRes = headerRes;
        }
    }

    private final ArrayList<Entry> entries = new ArrayList<>();
    private Db db;
    private FilterCriteria criteria;
    private FilterAdapter adapter;

    private interface IntPicked {
        void onPicked(int value);
    }

    private interface RangePicked {
        void onPicked(int minValue, int maxValue);
    }

    private interface StringPicked {
        void onPicked(String value);
    }

    private interface FloatRangePicked {
        void onPicked(float minValue, float maxValue);
    }

    private interface ListPicked {
        void onPicked(ArrayList<String> values, boolean requireAll);
    }

    private static class PickerData {
        String[] labels;
        int[] values;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setTitle(R.string.action_filter);
        setContentView(R.layout.activity_filter);
        db = new Db(this);
        criteria = FilterCriteria.fromBundle(getIntent().getExtras());
        addGroup(R.string.filter_section_game, GROUP_GAME);
        addGroup(R.string.filter_section_tags, GROUP_TAGS);
        addGroup(R.string.filter_section_ratings, GROUP_RATINGS);
        addGroup(R.string.filter_section_plays, GROUP_PLAYS);
        addGroup(R.string.filter_section_status, GROUP_STATUS);
        ListView list = findViewById(R.id.listFilters);
        adapter = new FilterAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < entries.size()) {
                Entry e = entries.get(position);
                if (e.filterId != HEADER) openPicker(e.filterId);
            }
        });
        findViewById(R.id.btnApply).setOnClickListener(v -> {
            Intent data = new Intent();
            data.putExtras(criteria.toBundle());
            setResult(RESULT_OK, data);
            finish();
        });
        findViewById(R.id.btnClear).setOnClickListener(v -> {
            String text = criteria.text;
            int sort = criteria.sort;
            ArrayList<Long> ids = new ArrayList<>(criteria.shelfIds);
            criteria = new FilterCriteria();
            criteria.text = text;
            criteria.sort = sort;
            criteria.shelfIds.addAll(ids);
            adapter.notifyDataSetChanged();
        });
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_filter, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_load_preset) {
            showPresetsDialog();
            return true;
        }
        if (id == R.id.action_save_preset) {
            showSavePresetDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showSavePresetDialog() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.preset_name_hint);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.preset_save)
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Util.toast(this, getString(R.string.preset_name_required));
                        return;
                    }
                    db.savePreset(name, criteria.toPresetJson());
                    Util.toast(this, getString(R.string.preset_saved));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showPresetsDialog() {
        final ArrayList<FilterPreset> presets = db.getPresets();
        if (presets.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.preset_load)
                    .setMessage(R.string.preset_empty)
                    .setPositiveButton(R.string.close, null)
                    .show();
            return;
        }
        String[] names = new String[presets.size()];
        for (int i = 0; i < presets.size(); i++) names[i] = presets.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle(R.string.preset_load)
                .setItems(names, (d, which) -> {
                    loadPreset(presets.get(which));
                    if (d != null) d.dismiss();
                })
                .setNeutralButton(R.string.delete, (d, w) -> showDeletePresetDialog(presets))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showDeletePresetDialog(final ArrayList<FilterPreset> presets) {
        String[] names = new String[presets.size()];
        for (int i = 0; i < presets.size(); i++) names[i] = presets.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle(R.string.preset_delete_title)
                .setItems(names, (d, which) -> {
                    db.deletePreset(presets.get(which).id);
                    Util.toast(this, getString(R.string.preset_deleted));
                    if (d != null) d.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void loadPreset(FilterPreset preset) {
        FilterCriteria loaded = FilterCriteria.fromPresetJson(preset.data);
        loaded.text = criteria.text;
        loaded.sort = criteria.sort;
        loaded.sortReverse = criteria.sortReverse;
        loaded.shelfIds.addAll(criteria.shelfIds);
        criteria = loaded;
        adapter.notifyDataSetChanged();
        Util.toast(this, getString(R.string.preset_loaded, preset.name));
    }

    private void addGroup(int headerRes, int[] filterIds) {
        entries.add(new Entry(HEADER, headerRes));
        for (int id : filterIds) entries.add(new Entry(id, 0));
    }

    @Override
    protected void onDestroy() {
        if (db != null) db.close();
        super.onDestroy();
    }

    private PickerData intPickerData(int max) {
        PickerData d = new PickerData();
        d.labels = new String[max + 1];
        d.values = new int[max + 1];
        d.labels[0] = getString(R.string.hint_any);
        d.values[0] = 0;
        for (int i = 1; i <= max; i++) {
            d.labels[i] = String.valueOf(i);
            d.values[i] = i;
        }
        return d;
    }

    private PickerData playsPickerData() {
        PickerData d = new PickerData();
        d.labels = new String[102];
        d.values = new int[102];
        d.labels[0] = getString(R.string.hint_any);
        d.values[0] = -1;
        for (int i = 0; i <= 100; i++) {
            d.labels[i + 1] = String.valueOf(i);
            d.values[i + 1] = i;
        }
        return d;
    }

    private PickerData tenthsPickerData(int maxTenths) {
        PickerData d = new PickerData();
        d.labels = new String[maxTenths + 1];
        d.values = new int[maxTenths + 1];
        d.labels[0] = getString(R.string.hint_any);
        d.values[0] = 0;
        for (int i = 1; i <= maxTenths; i++) {
            d.labels[i] = String.format(Locale.US, "%.1f", i / 10f);
            d.values[i] = i;
        }
        return d;
    }

    private PickerData yearPickerData() {
        int currentYear = Calendar.getInstance().get(Calendar.YEAR);
        int startYear = 2000;
        int count = currentYear - startYear + 1;
        PickerData d = new PickerData();
        d.labels = new String[count + 1];
        d.values = new int[count + 1];
        d.labels[0] = getString(R.string.hint_any);
        d.values[0] = 0;
        for (int i = 1; i <= count; i++) {
            int year = startYear + i - 1;
            d.labels[i] = String.valueOf(year);
            d.values[i] = year;
        }
        return d;
    }

    private static int indexOfValue(int[] values, int target) {
        for (int i = 0; i < values.length; i++) {
            if (values[i] == target) return i;
        }
        if (target < 0) return 0;
        int best = 0;
        int bestDiff = Integer.MAX_VALUE;
        for (int i = 0; i < values.length; i++) {
            int diff = Math.abs(values[i] - target);
            if (diff < bestDiff) {
                bestDiff = diff;
                best = i;
            }
        }
        return best;
    }

    private void setupPicker(NumberPicker picker, String[] labels, int current) {
        picker.setMinValue(0);
        picker.setMaxValue(labels.length - 1);
        picker.setDisplayedValues(labels);
        picker.setWrapSelectorWheel(false);
        picker.setValue(Math.max(0, Math.min(labels.length - 1, current)));
    }

    private void showNumberPicker(int titleRes, String[] labels, int current, final IntPicked cb) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_number_picker, null);
        final NumberPicker picker = view.findViewById(R.id.picker);
        setupPicker(picker, labels, current);
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setView(view)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    cb.onPicked(picker.getValue());
                    adapter.notifyDataSetChanged();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showRangePicker(int titleRes, final PickerData data, int currentMin, int currentMax,
                                 final RangePicked cb) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_range_picker, null);
        final NumberPicker pickerMin = view.findViewById(R.id.pickerMin);
        final NumberPicker pickerMax = view.findViewById(R.id.pickerMax);
        setupPicker(pickerMin, data.labels, indexOfValue(data.values, currentMin));
        setupPicker(pickerMax, data.labels, indexOfValue(data.values, currentMax));
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setView(view)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    int a = data.values[pickerMin.getValue()];
                    int b = data.values[pickerMax.getValue()];
                    if (a >= 0 && b >= 0 && a > b) {
                        int t = a;
                        a = b;
                        b = t;
                    }
                    cb.onPicked(a, b);
                    adapter.notifyDataSetChanged();
                })
                .setNeutralButton(R.string.filter_clear, (d, w) -> {
                    cb.onPicked(-1, -1);
                    adapter.notifyDataSetChanged();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private String[] stringArray(int res) {
        CharSequence[] cs = getResources().getTextArray(res);
        String[] out = new String[cs.length];
        for (int i = 0; i < cs.length; i++) out[i] = cs[i].toString();
        return out;
    }

    private static class TagMultiAdapter extends BaseAdapter {
        private final List<String> items;
        private final ArrayList<String> selected;
        private final LayoutInflater inflater;

        TagMultiAdapter(LayoutInflater inflater, List<String> items, ArrayList<String> selected) {
            this.inflater = inflater;
            this.items = items;
            this.selected = selected;
        }

        @Override
        public int getCount() {
            return items.size();
        }

        @Override
        public Object getItem(int position) {
            return items.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = inflater.inflate(R.layout.row_tag_check, parent, false);
            }
            String value = items.get(position);
            TextView text = v.findViewById(R.id.textTagValue);
            CheckBox check = v.findViewById(R.id.checkTag);
            text.setText(value);
            check.setChecked(selected.contains(value));
            return v;
        }
    }

    private void showTagMultiPicker(final int titleRes, final String kind, final ArrayList<String> current,
                                    boolean currentRequireAll, final ListPicked cb) {
        ArrayList<String> all = db.getDistinctTags(kind, criteria.shelfIds);
        Collator collator = Collator.getInstance(Locale.getDefault());
        Collections.sort(all, collator);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_tag_multi_picker, null);
        final EditText search = view.findViewById(R.id.etTagSearch);
        final ListView list = view.findViewById(R.id.listTagValues);
        final android.widget.RadioButton rbOr = view.findViewById(R.id.rbTagOr);
        final android.widget.RadioButton rbAnd = view.findViewById(R.id.rbTagAnd);
        if (currentRequireAll) rbAnd.setChecked(true);
        else rbOr.setChecked(true);
        final ArrayList<String> selected = new ArrayList<>(current);
        final ArrayList<String> filtered = new ArrayList<>();
        filtered.addAll(all);
        final TagMultiAdapter tagAdapter = new TagMultiAdapter(LayoutInflater.from(this), filtered, selected);
        list.setAdapter(tagAdapter);
        list.setOnItemClickListener((parent, v, position, id) -> {
            if (position >= 0 && position < filtered.size()) {
                String value = filtered.get(position);
                if (selected.contains(value)) selected.remove(value);
                else selected.add(value);
                tagAdapter.notifyDataSetChanged();
            }
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String q = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
                filtered.clear();
                if (q.isEmpty()) {
                    filtered.addAll(all);
                } else {
                    for (String value : all) {
                        if (value.toLowerCase(Locale.getDefault()).contains(q)) filtered.add(value);
                    }
                }
                tagAdapter.notifyDataSetChanged();
            }
        });
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setView(view)
                .setPositiveButton(R.string.filter_apply, (d, w) -> {
                    ArrayList<String> ordered = new ArrayList<>();
                    for (String value : all) {
                        if (selected.contains(value)) ordered.add(value);
                    }
                    for (String value : selected) {
                        if (!ordered.contains(value)) ordered.add(value);
                    }
                    cb.onPicked(ordered, rbAnd.isChecked());
                    adapter.notifyDataSetChanged();
                })
                .setNeutralButton(R.string.filter_clear, (d, w) -> {
                    cb.onPicked(new ArrayList<>(), rbAnd.isChecked());
                    adapter.notifyDataSetChanged();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showTagPicker(final int titleRes, final String kind, final String current, final StringPicked cb) {
        ArrayList<String> all = db.getDistinctTags(kind, criteria.shelfIds);
        Collator collator = Collator.getInstance(Locale.getDefault());
        Collections.sort(all, collator);
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_tag_picker, null);
        final EditText search = view.findViewById(R.id.etTagSearch);
        final ListView list = view.findViewById(R.id.listTagValues);
        final ArrayList<String> filtered = new ArrayList<>();
        filtered.addAll(all);
        final ArrayAdapter<String> tagAdapter = new ArrayAdapter<>(this, android.R.layout.simple_list_item_1, filtered);
        list.setAdapter(tagAdapter);
        final AlertDialog[] dialogRef = new AlertDialog[1];
        list.setOnItemClickListener((parent, v, position, id) -> {
            if (position >= 0 && position < filtered.size()) {
                cb.onPicked(filtered.get(position));
                adapter.notifyDataSetChanged();
            }
            if (dialogRef[0] != null) dialogRef[0].dismiss();
        });
        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                String q = s == null ? "" : s.toString().trim().toLowerCase(Locale.getDefault());
                filtered.clear();
                if (q.isEmpty()) {
                    filtered.addAll(all);
                } else {
                    for (String value : all) {
                        if (value.toLowerCase(Locale.getDefault()).contains(q)) filtered.add(value);
                    }
                }
                tagAdapter.notifyDataSetChanged();
            }
        });
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setView(view)
                .setNeutralButton(R.string.filter_clear, (d, w) -> {
                    cb.onPicked("");
                    adapter.notifyDataSetChanged();
                })
                .setNegativeButton(R.string.cancel, null)
                .create();
        dialogRef[0] = dialog;
        dialog.show();
    }

    private static void setupUnitPicker(NumberPicker picker, int max, int value) {
        picker.setMinValue(0);
        picker.setMaxValue(max);
        picker.setWrapSelectorWheel(false);
        picker.setValue(Math.max(0, Math.min(max, value)));
    }

    private void showYearRangePicker(int currentMin, int currentMax, final RangePicked cb) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_year_range_picker, null);
        final NumberPicker minCentury = view.findViewById(R.id.pickerMinCentury);
        final NumberPicker minYear = view.findViewById(R.id.pickerMinYear);
        final NumberPicker maxCentury = view.findViewById(R.id.pickerMaxCentury);
        final NumberPicker maxYear = view.findViewById(R.id.pickerMaxYear);
        String[] centuries = {"19", "20"};
        String[] years = new String[100];
        for (int i = 0; i < 100; i++) years[i] = String.format(Locale.US, "%02d", i);
        int minC = currentMin > 0 && currentMin >= 2000 ? 1 : 0;
        int minY = currentMin > 0 ? currentMin % 100 : 99;
        int maxC = currentMax > 0 && currentMax < 2000 ? 0 : 1;
        int maxY = currentMax > 0 ? currentMax % 100 : 0;
        setupPicker(minCentury, centuries, minC);
        setupPicker(minYear, years, minY);
        setupPicker(maxCentury, centuries, maxC);
        setupPicker(maxYear, years, maxY);
        new AlertDialog.Builder(this)
                .setTitle(R.string.filter_year)
                .setView(view)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    int a = (minCentury.getValue() == 0 ? 1900 : 2000) + minYear.getValue();
                    int b = (maxCentury.getValue() == 0 ? 1900 : 2000) + maxYear.getValue();
                    if (a > b) {
                        int t = a;
                        a = b;
                        b = t;
                    }
                    cb.onPicked(a, b);
                    adapter.notifyDataSetChanged();
                })
                .setNeutralButton(R.string.filter_clear, (d, w) -> {
                    cb.onPicked(0, 0);
                    adapter.notifyDataSetChanged();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showDecimalRangePicker(int titleRes, final int maxInt, float currentMin, float currentMax,
                                        final FloatRangePicked cb) {
        View view = LayoutInflater.from(this).inflate(R.layout.dialog_decimal_range_picker, null);
        final NumberPicker minIntPicker = view.findViewById(R.id.pickerMinInt);
        final NumberPicker minDecPicker = view.findViewById(R.id.pickerMinDec);
        final NumberPicker maxIntPicker = view.findViewById(R.id.pickerMaxInt);
        final NumberPicker maxDecPicker = view.findViewById(R.id.pickerMaxDec);
        int mi = Math.max(0, Math.min(maxInt, (int) currentMin));
        int md = Math.max(0, Math.min(9, Math.round((currentMin - mi) * 10f)));
        int xi = Math.max(0, Math.min(maxInt, (int) currentMax));
        int xd = Math.max(0, Math.min(9, Math.round((currentMax - xi) * 10f)));
        setupUnitPicker(minIntPicker, maxInt, mi);
        setupUnitPicker(minDecPicker, 9, md);
        setupUnitPicker(maxIntPicker, maxInt, xi);
        setupUnitPicker(maxDecPicker, 9, xd);
        new AlertDialog.Builder(this)
                .setTitle(titleRes)
                .setView(view)
                .setPositiveButton(R.string.ok, (d, w) -> {
                    float a = minIntPicker.getValue() + minDecPicker.getValue() / 10f;
                    float b = maxIntPicker.getValue() + maxDecPicker.getValue() / 10f;
                    a = Math.min(maxInt, a);
                    b = Math.min(maxInt, b);
                    if (a > 0f && b > 0f && a > b) {
                        float t = a;
                        a = b;
                        b = t;
                    }
                    cb.onPicked(a, b);
                    adapter.notifyDataSetChanged();
                })
                .setNeutralButton(R.string.filter_clear, (d, w) -> {
                    cb.onPicked(0f, 0f);
                    adapter.notifyDataSetChanged();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void openPicker(int id) {
        switch (id) {
            case F_CATEGORY: {
                showTagMultiPicker(R.string.filter_category, "category", criteria.categories, criteria.categoryAnd, (v, andMode) -> {
                    criteria.categories = v;
                    criteria.categoryAnd = andMode;
                });
                break;
            }
            case F_MECHANIC: {
                showTagMultiPicker(R.string.filter_mechanic, "mechanic", criteria.mechanics, criteria.mechanicAnd, (v, andMode) -> {
                    criteria.mechanics = v;
                    criteria.mechanicAnd = andMode;
                });
                break;
            }
            case F_FAMILY: {
                showTagMultiPicker(R.string.filter_family, "family", criteria.families, criteria.familyAnd, (v, andMode) -> {
                    criteria.families = v;
                    criteria.familyAnd = andMode;
                });
                break;
            }
            case F_DESIGNER: {
                showTagPicker(R.string.filter_designer, "designer", criteria.designer, v -> criteria.designer = v);
                break;
            }
            case F_PUBLISHER: {
                showTagPicker(R.string.filter_publisher, "publisher", criteria.publisher, v -> criteria.publisher = v);
                break;
            }
            case F_OWN: {
                String[] labels = stringArray(R.array.filter_yes_no_options);
                showNumberPicker(R.string.filter_own, labels, criteria.own, v -> criteria.own = v);
                break;
            }
            case F_TRADE: {
                String[] labels = stringArray(R.array.filter_yes_no_options);
                showNumberPicker(R.string.filter_trade, labels, criteria.trade, v -> criteria.trade = v);
                break;
            }
            case F_WISHLIST: {
                String[] labels = stringArray(R.array.filter_yes_no_options);
                showNumberPicker(R.string.filter_wishlist, labels, criteria.wishlist, v -> criteria.wishlist = v);
                break;
            }
            case F_PREORDER: {
                String[] labels = stringArray(R.array.filter_yes_no_options);
                showNumberPicker(R.string.filter_preorder, labels, criteria.preorder, v -> criteria.preorder = v);
                break;
            }
            case F_PLAYERS: {
                String[] labels = intPickerData(12).labels;
                showNumberPicker(R.string.filter_players, labels, Math.min(12, criteria.players), v -> criteria.players = v);
                break;
            }
            case F_BEST: {
                String[] labels = intPickerData(12).labels;
                showNumberPicker(R.string.filter_best_with, labels, Math.min(12, criteria.bestPlayers), v -> criteria.bestPlayers = v);
                break;
            }
            case F_REC: {
                String[] labels = intPickerData(12).labels;
                showNumberPicker(R.string.filter_recommended_for, labels, Math.min(12, criteria.recPlayers), v -> criteria.recPlayers = v);
                break;
            }
            case F_TIME: {
                String[] labels = stringArray(R.array.filter_time_options);
                showNumberPicker(R.string.filter_time, labels, Math.max(0, Math.min(labels.length - 1, criteria.timeRange)), v -> criteria.timeRange = v);
                break;
            }
            case F_TYPE: {
                String[] labels = stringArray(R.array.filter_type_options);
                showNumberPicker(R.string.filter_type, labels, Math.max(0, Math.min(labels.length - 1, criteria.type)), v -> criteria.type = v);
                break;
            }
            case F_AGE: {
                String[] labels = intPickerData(21).labels;
                showNumberPicker(R.string.filter_age, labels, Math.min(21, criteria.age), v -> criteria.age = v);
                break;
            }
            case F_YEAR: {
                showYearRangePicker(criteria.yearMin, criteria.yearMax, (min, max) -> {
                    criteria.yearMin = min;
                    criteria.yearMax = max;
                });
                break;
            }
            case F_WEIGHT: {
                showDecimalRangePicker(R.string.filter_weight, 5, criteria.weightMin, criteria.weightMax, (min, max) -> {
                    criteria.weightMin = min;
                    criteria.weightMax = max;
                });
                break;
            }
            case F_BGG: {
                showDecimalRangePicker(R.string.filter_bgg_rating, 10, criteria.bggMin, criteria.bggMax, (min, max) -> {
                    criteria.bggMin = min;
                    criteria.bggMax = max;
                });
                break;
            }
            case F_MINE: {
                showDecimalRangePicker(R.string.filter_my_rating, 10, criteria.mineMin, criteria.mineMax, (min, max) -> {
                    criteria.mineMin = min;
                    criteria.mineMax = max;
                });
                break;
            }
            case F_PLAYS: {
                final PickerData data = playsPickerData();
                showRangePicker(R.string.filter_plays, data, criteria.playsMin, criteria.playsMax, (min, max) -> {
                    criteria.playsMin = min;
                    criteria.playsMax = max;
                });
                break;
            }
        }
    }

    private String any() {
        return getString(R.string.hint_any);
    }

    private String decimal(float v) {
        return String.format(Locale.US, "%.1f", v);
    }

    private String rangeText(String min, String max) {
        if (min.isEmpty() && max.isEmpty()) return any();
        if (!min.isEmpty() && !max.isEmpty()) return getString(R.string.filter_value_range, min, max);
        if (!min.isEmpty()) return getString(R.string.filter_value_min, min);
        return getString(R.string.filter_value_max, max);
    }

    private String tagText(String value) {
        return value == null || value.isEmpty() ? any() : value;
    }

    private String tagListText(List<String> values) {
        if (values == null || values.isEmpty()) return any();
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) sb.append(", ");
            sb.append(values.get(i));
        }
        return sb.toString();
    }

    private String valueFor(int id) {
        String[] yesNo = stringArray(R.array.filter_yes_no_options);
        switch (id) {
            case F_CATEGORY: return tagListText(criteria.categories);
            case F_MECHANIC: return tagListText(criteria.mechanics);
            case F_FAMILY: return tagListText(criteria.families);
            case F_DESIGNER: return tagText(criteria.designer);
            case F_PUBLISHER: return tagText(criteria.publisher);
            case F_OWN: return yesNo[Math.max(0, Math.min(2, criteria.own))];
            case F_TRADE: return yesNo[Math.max(0, Math.min(2, criteria.trade))];
            case F_WISHLIST: return yesNo[Math.max(0, Math.min(2, criteria.wishlist))];
            case F_PREORDER: return yesNo[Math.max(0, Math.min(2, criteria.preorder))];
            case F_PLAYERS: return criteria.players > 0 ? String.valueOf(criteria.players) : any();
            case F_BEST: return criteria.bestPlayers > 0 ? String.valueOf(criteria.bestPlayers) : any();
            case F_REC: return criteria.recPlayers > 0 ? String.valueOf(criteria.recPlayers) : any();
            case F_TIME: {
                String[] a = stringArray(R.array.filter_time_options);
                return a[Math.max(0, Math.min(a.length - 1, criteria.timeRange))];
            }
            case F_TYPE: {
                String[] a = stringArray(R.array.filter_type_options);
                return a[Math.max(0, Math.min(a.length - 1, criteria.type))];
            }
            case F_AGE:
                return criteria.age > 0 ? getString(R.string.age_plus, criteria.age) : any();
            case F_YEAR:
                return rangeText(criteria.yearMin > 0 ? String.valueOf(criteria.yearMin) : "",
                        criteria.yearMax > 0 ? String.valueOf(criteria.yearMax) : "");
            case F_WEIGHT:
                return rangeText(criteria.weightMin > 0f ? decimal(criteria.weightMin) : "",
                        criteria.weightMax > 0f ? decimal(criteria.weightMax) : "");
            case F_BGG:
                return rangeText(criteria.bggMin > 0f ? decimal(criteria.bggMin) : "",
                        criteria.bggMax > 0f ? decimal(criteria.bggMax) : "");
            case F_MINE:
                return rangeText(criteria.mineMin > 0f ? decimal(criteria.mineMin) : "",
                        criteria.mineMax > 0f ? decimal(criteria.mineMax) : "");
            case F_PLAYS:
                return rangeText(criteria.playsMin >= 0 ? String.valueOf(criteria.playsMin) : "",
                        criteria.playsMax >= 0 ? String.valueOf(criteria.playsMax) : "");
        }
        return "";
    }

    private String titleFor(int id) {
        switch (id) {
            case F_CATEGORY: return getString(R.string.filter_category);
            case F_MECHANIC: return getString(R.string.filter_mechanic);
            case F_FAMILY: return getString(R.string.filter_family);
            case F_DESIGNER: return getString(R.string.filter_designer);
            case F_PUBLISHER: return getString(R.string.filter_publisher);
            case F_OWN: return getString(R.string.filter_own);
            case F_PLAYERS: return getString(R.string.filter_players);
            case F_BEST: return getString(R.string.filter_best_with);
            case F_REC: return getString(R.string.filter_recommended_for);
            case F_TIME: return getString(R.string.filter_time);
            case F_YEAR: return getString(R.string.filter_year);
            case F_TYPE: return getString(R.string.filter_type);
            case F_AGE: return getString(R.string.filter_age);
            case F_WEIGHT: return getString(R.string.filter_weight);
            case F_BGG: return getString(R.string.filter_bgg_rating);
            case F_MINE: return getString(R.string.filter_my_rating);
            case F_PLAYS: return getString(R.string.filter_plays);
            case F_TRADE: return getString(R.string.filter_trade);
            case F_WISHLIST: return getString(R.string.filter_wishlist);
            case F_PREORDER: return getString(R.string.filter_preorder);
        }
        return "";
    }

    private class FilterAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return entries.size();
        }

        @Override
        public Object getItem(int position) {
            return entries.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public int getViewTypeCount() {
            return 2;
        }

        @Override
        public int getItemViewType(int position) {
            return entries.get(position).filterId == HEADER ? 1 : 0;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            Entry entry = entries.get(position);
            if (entry.filterId == HEADER) {
                View v = convertView;
                if (v == null || !(v instanceof TextView)) {
                    v = LayoutInflater.from(FilterActivity.this).inflate(R.layout.row_filter_header, parent, false);
                }
                ((TextView) v).setText(entry.headerRes);
                return v;
            }
            View v = convertView;
            if (v == null || (v instanceof TextView)) {
                v = LayoutInflater.from(FilterActivity.this).inflate(R.layout.row_filter, parent, false);
            }
            TextView title = v.findViewById(R.id.textFilterTitle);
            TextView value = v.findViewById(R.id.textFilterValue);
            title.setText(titleFor(entry.filterId));
            value.setText(valueFor(entry.filterId));
            return v;
        }
    }
}
