package org.aquejuguem.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.preference.PreferenceManager;
import android.provider.OpenableColumns;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.InputStream;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class MainActivity extends Activity {
    private static final int REQ_IMPORT_CSV = 1001;
    private static final String PREF_DISABLED_SHELVES = "disabled_collections";
    private static final String STATE_TAB = "selected_tab";

    private Db db;
    private final ArrayList<Shelf> shelves = new ArrayList<>();
    private ShelfAdapter manageAdapter;
    private ShelfAdapter collectionsAdapter;
    private GameListController gamesController;
    private final Handler main = new Handler(Looper.getMainLooper());
    private AlertDialog syncDialog;
    private TextView syncProgressText;
    private ProgressBar syncProgressBar;
    private Button syncCancelButton;
    private volatile boolean syncCancelRequested;
    private boolean busy;
    private int currentTab;
    private View[] pages;
    private View[] tabs;
    private ImageView[] tabIcons;
    private TextView[] tabLabels;
    private Button btnActiveCollections;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        db = new Db(this);

        pages = new View[]{
                findViewById(R.id.pageGames),
                findViewById(R.id.pageCollections),
                findViewById(R.id.pageManage),
                findViewById(R.id.pageSettings)
        };
        tabs = new View[]{
                findViewById(R.id.tabGames),
                findViewById(R.id.tabCollections),
                findViewById(R.id.tabManage),
                findViewById(R.id.tabSettings)
        };
        int[] iconIds = {R.id.imgTabGames, R.id.imgTabCollections, R.id.imgTabManage, R.id.imgTabSettings};
        int[] labelIds = {R.id.txtTabGames, R.id.txtTabCollections, R.id.txtTabManage, R.id.txtTabSettings};
        tabIcons = new ImageView[4];
        tabLabels = new TextView[4];
        for (int i = 0; i < 4; i++) {
            tabIcons[i] = findViewById(iconIds[i]);
            tabLabels[i] = findViewById(labelIds[i]);
            final int index = i;
            tabs[i].setOnClickListener(v -> selectTab(index));
        }

        ListView manageList = findViewById(R.id.listShelves);
        manageList.setEmptyView(findViewById(R.id.emptyShelves));
        manageAdapter = new ShelfAdapter();
        manageList.setAdapter(manageAdapter);
        manageList.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < shelves.size()) {
                syncShelves(Collections.singletonList(shelves.get(position)));
            }
        });
        manageList.setOnItemLongClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < shelves.size()) showShelfOptions(shelves.get(position));
            return true;
        });

        ListView collectionsList = findViewById(R.id.listCollections);
        collectionsList.setEmptyView(findViewById(R.id.emptyCollections));
        collectionsAdapter = new ShelfAdapter();
        collectionsList.setAdapter(collectionsAdapter);
        collectionsList.setOnItemClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < shelves.size()) openCollection(shelves.get(position));
        });
        collectionsList.setOnItemLongClickListener((parent, view, position, id) -> {
            if (position >= 0 && position < shelves.size()) showShelfOptions(shelves.get(position));
            return true;
        });

        btnActiveCollections = findViewById(R.id.btnActiveCollections);
        btnActiveCollections.setOnClickListener(v -> showActiveCollectionsDialog());
        gamesController = new GameListController(this, findViewById(R.id.pageGames), db, this::activeShelfIds);

        findViewById(R.id.btnAddShelf).setOnClickListener(v -> showAddDialog());
        findViewById(R.id.btnImportCsv).setOnClickListener(v -> pickCsv());
        findViewById(R.id.btnSyncAll).setOnClickListener(v -> syncShelves(new ArrayList<>(shelves)));
        findViewById(R.id.btnClearData).setOnClickListener(v -> confirmClearData());
        findViewById(R.id.btnAbout).setOnClickListener(v -> Util.showAbout(this));
        View poweredBy = findViewById(R.id.imgPoweredByBgg);
        if (poweredBy != null) poweredBy.setOnClickListener(v -> Util.openUrl(this, Util.BGG_HOME));

        int startTab = savedInstanceState == null ? 0 : savedInstanceState.getInt(STATE_TAB, 0);
        selectTab(startTab);
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshAll();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.menu_main, menu);
        return true;
    }

    @Override
    public boolean onPrepareOptionsMenu(Menu menu) {
        boolean main = currentTab == 0;
        MenuItem load = menu.findItem(R.id.action_load_preset);
        if (load != null) load.setVisible(main);
        MenuItem save = menu.findItem(R.id.action_save_preset);
        if (save != null) save.setVisible(main);
        return super.onPrepareOptionsMenu(menu);
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_load_preset) {
            showMainPresetsDialog();
            return true;
        }
        if (id == R.id.action_save_preset) {
            showSaveMainPresetDialog();
            return true;
        }
        return super.onOptionsItemSelected(item);
    }

    private void showSaveMainPresetDialog() {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.view_preset_name_hint);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.view_preset_save)
                .setView(input)
                .setPositiveButton(R.string.save, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Util.toast(this, getString(R.string.view_preset_name_required));
                        return;
                    }
                    if (gamesController != null) {
                        db.saveViewPreset(name, gamesController.buildViewPresetJson());
                        Util.toast(this, getString(R.string.view_preset_saved));
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showMainPresetsDialog() {
        final ArrayList<FilterPreset> presets = db.getViewPresets();
        if (presets.isEmpty()) {
            new AlertDialog.Builder(this)
                    .setTitle(R.string.view_preset_load)
                    .setMessage(R.string.view_preset_empty)
                    .setPositiveButton(R.string.close, null)
                    .show();
            return;
        }
        String[] names = new String[presets.size()];
        for (int i = 0; i < presets.size(); i++) names[i] = presets.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle(R.string.view_preset_load)
                .setItems(names, (d, which) -> {
                    loadMainPreset(presets.get(which));
                    if (d != null) d.dismiss();
                })
                .setNeutralButton(R.string.delete, (d, w) -> showDeleteMainPresetDialog(presets))
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showDeleteMainPresetDialog(final ArrayList<FilterPreset> presets) {
        String[] names = new String[presets.size()];
        for (int i = 0; i < presets.size(); i++) names[i] = presets.get(i).name;
        new AlertDialog.Builder(this)
                .setTitle(R.string.view_preset_delete_title)
                .setItems(names, (d, which) -> {
                    db.deleteViewPreset(presets.get(which).id);
                    Util.toast(this, getString(R.string.view_preset_deleted));
                    if (d != null) d.dismiss();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void loadMainPreset(FilterPreset preset) {
        if (gamesController != null) {
            gamesController.loadViewPreset(preset.data);
            Util.toast(this, getString(R.string.view_preset_loaded, preset.name));
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_TAB, currentTab);
    }

    @Override
    protected void onDestroy() {
        syncCancelRequested = true;
        if (gamesController != null) gamesController.destroy();
        if (syncDialog != null && syncDialog.isShowing()) syncDialog.dismiss();
        if (db != null) db.close();
        super.onDestroy();
    }

    private void selectTab(int index) {
        if (index < 0 || index > 3) index = 0;
        currentTab = index;
        int selectedColor = getResources().getColor(R.color.colorPrimary);
        int normalColor = getResources().getColor(R.color.colorSecondaryText);
        for (int i = 0; i < 4; i++) {
            boolean selected = i == index;
            pages[i].setVisibility(selected ? View.VISIBLE : View.GONE);
            tabs[i].setSelected(selected);
            int color = selected ? selectedColor : normalColor;
            tabIcons[i].setColorFilter(color);
            tabLabels[i].setTextColor(color);
            tabLabels[i].setTypeface(null, selected ? Typeface.BOLD : Typeface.NORMAL);
        }
        invalidateOptionsMenu();
    }

    private void refreshAll() {
        shelves.clear();
        shelves.addAll(db.getShelves());
        if (manageAdapter != null) manageAdapter.notifyDataSetChanged();
        if (collectionsAdapter != null) collectionsAdapter.notifyDataSetChanged();
        TextView manageSubtitle = findViewById(R.id.textShelvesSubtitle);
        manageSubtitle.setText(getString(R.string.shelves_count, shelves.size()));
        TextView collectionsSubtitle = findViewById(R.id.textCollectionsSubtitle);
        collectionsSubtitle.setText(getString(R.string.collections_subtitle, shelves.size()));
        updateActiveCollectionsButton();
        if (gamesController != null) gamesController.refresh(true);
    }

    private SharedPreferences prefs() {
        return PreferenceManager.getDefaultSharedPreferences(this);
    }

    private ArrayList<Long> activeShelfIds() {
        Set<String> disabled = prefs().getStringSet(PREF_DISABLED_SHELVES, Collections.<String>emptySet());
        ArrayList<Long> ids = new ArrayList<>();
        for (Shelf s : shelves) {
            if (!disabled.contains(String.valueOf(s.id))) ids.add(s.id);
        }
        return ids;
    }

    private void updateActiveCollectionsButton() {
        if (btnActiveCollections == null) return;
        int active = activeShelfIds().size();
        btnActiveCollections.setText(getString(R.string.active_collections_button, active, shelves.size()));
    }

    private void showActiveCollectionsDialog() {
        if (shelves.isEmpty()) {
            Util.toast(this, getString(R.string.shelf_empty));
            return;
        }
        final String[] names = new String[shelves.size()];
        final boolean[] checked = new boolean[shelves.size()];
        Set<String> disabled = prefs().getStringSet(PREF_DISABLED_SHELVES, Collections.<String>emptySet());
        for (int i = 0; i < shelves.size(); i++) {
            names[i] = shelves.get(i).username;
            checked[i] = !disabled.contains(String.valueOf(shelves.get(i).id));
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.active_collections_title)
                .setMultiChoiceItems(names, checked, (d, which, isChecked) -> checked[which] = isChecked)
                .setPositiveButton(R.string.filter_apply, (d, w) -> {
                    Set<String> newDisabled = new HashSet<>();
                    for (int i = 0; i < shelves.size(); i++) {
                        if (!checked[i]) newDisabled.add(String.valueOf(shelves.get(i).id));
                    }
                    prefs().edit().putStringSet(PREF_DISABLED_SHELVES, newDisabled).apply();
                    updateActiveCollectionsButton();
                    gamesController.refresh(true);
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void openCollection(Shelf shelf) {
        Intent i = new Intent(this, CollectionActivity.class);
        i.putExtra("shelfId", shelf.id);
        i.putExtra("shelfName", shelf.username);
        startActivity(i);
    }

    private void showAddDialog() {
        final EditText input = new EditText(this);
        input.setHint(R.string.add_shelf_hint);
        input.setSingleLine(true);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.add_shelf_title)
                .setView(input)
                .setPositiveButton(R.string.add_shelf_ok, (d, w) -> {
                    String user = input.getText().toString().trim();
                    if (user.isEmpty()) return;
                    long id = db.addShelf(user);
                    if (id <= 0) {
                        Util.toast(this, getString(R.string.add_shelf_exists));
                        return;
                    }
                    refreshAll();
                    syncShelves(Collections.singletonList(new Shelf(id, user, 0, 0)));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void pickCsv() {
        if (busy) {
            Util.toast(this, getString(R.string.sync_busy));
            return;
        }
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.setType("*/*");
        try {
            startActivityForResult(i, REQ_IMPORT_CSV);
        } catch (Exception e) {
            Util.toast(this, getString(R.string.import_error));
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_IMPORT_CSV && resultCode == RESULT_OK
                && data != null && data.getData() != null) {
            importCsv(data.getData());
        } else if (gamesController != null) {
            gamesController.onActivityResult(requestCode, resultCode, data);
        }
    }

    private String shelfNameFromUri(Uri uri) {
        String name = null;
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) name = c.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) c.close();
        }
        if (name == null || name.trim().isEmpty()) {
            String path = uri.getLastPathSegment();
            name = path == null ? "" : path;
        }
        int slash = name.lastIndexOf('/');
        if (slash >= 0) name = name.substring(slash + 1);
        if (name.toLowerCase(java.util.Locale.ROOT).endsWith(".csv")) {
            name = name.substring(0, name.length() - 4);
        }
        name = name.trim();
        return name.isEmpty() ? getString(R.string.import_default_name) : name;
    }

    private void importCsv(final Uri uri) {
        if (busy) {
            Util.toast(this, getString(R.string.sync_busy));
            return;
        }
        busy = true;
        final String defaultName = shelfNameFromUri(uri);
        final ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage(getString(R.string.import_reading));
        pd.setCancelable(false);
        pd.show();
        new Thread(() -> {
            List<SyncEntry> entries = null;
            try (InputStream in = getContentResolver().openInputStream(uri)) {
                if (in == null) throw new java.io.IOException("Cannot open file");
                entries = BggCsv.parse(in);
            } catch (Exception e) {
                android.util.Log.w("AQueJuguem", "CSV import failed", e);
            }
            final List<SyncEntry> parsed = entries;
            main.post(() -> {
                busy = false;
                if (pd.isShowing()) pd.dismiss();
                if (isFinishing()) return;
                if (parsed == null) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(R.string.import_error_title)
                            .setMessage(R.string.import_error)
                            .setPositiveButton(R.string.close, null)
                            .show();
                } else if (parsed.isEmpty()) {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(R.string.import_error_title)
                            .setMessage(R.string.import_empty)
                            .setPositiveButton(R.string.close, null)
                            .show();
                } else {
                    showImportNameDialog(parsed, defaultName);
                }
            });
        }).start();
    }

    private void showImportNameDialog(final List<SyncEntry> entries, String defaultName) {
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setText(defaultName);
        input.setHint(R.string.import_hint);
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        input.setPadding(pad, pad, pad, pad);
        new AlertDialog.Builder(this)
                .setTitle(R.string.import_title)
                .setMessage(R.string.import_hint_note)
                .setView(input)
                .setPositiveButton(R.string.import_ok, (d, w) -> {
                    String name = input.getText().toString().trim();
                    if (name.isEmpty()) {
                        Util.toast(this, getString(R.string.import_name_required));
                        return;
                    }
                    long id = db.addShelf(name);
                    if (id <= 0) {
                        Util.toast(this, getString(R.string.add_shelf_exists));
                        showImportNameDialog(entries, name);
                        return;
                    }
                    db.saveCollection(id, entries);
                    refreshAll();
                    Util.toast(this, getString(R.string.import_done, entries.size()));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showShelfOptions(Shelf shelf) {
        String[] options = {getString(R.string.shelf_sync_single), getString(R.string.shelf_delete)};
        new AlertDialog.Builder(this)
                .setTitle(shelf.username)
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        syncShelves(Collections.singletonList(shelf));
                    } else {
                        new AlertDialog.Builder(this)
                                .setTitle(R.string.shelf_delete)
                                .setMessage(getString(R.string.shelf_delete_confirm, shelf.username))
                                .setPositiveButton(R.string.shelf_delete, (dd, ww) -> {
                                    db.deleteShelf(shelf.id);
                                    refreshAll();
                                })
                                .setNegativeButton(R.string.cancel, null)
                                .show();
                    }
                })
                .show();
    }

    private String token() {
        String t = getString(R.string.bgg_app_token);
        return t == null ? "" : t.trim();
    }

    private void showSyncDialog() {
        View v = LayoutInflater.from(this).inflate(R.layout.dialog_sync_progress, null);
        syncProgressText = v.findViewById(R.id.textSyncProgress);
        syncProgressBar = v.findViewById(R.id.progressSync);
        syncCancelButton = v.findViewById(R.id.btnCancelSync);
        syncProgressBar.setIndeterminate(true);
        syncCancelButton.setOnClickListener(view -> {
            syncCancelRequested = true;
            if (syncProgressText != null) syncProgressText.setText(R.string.sync_cancelling);
            if (syncCancelButton != null) syncCancelButton.setEnabled(false);
        });
        syncDialog = new AlertDialog.Builder(this)
                .setView(v)
                .setCancelable(false)
                .create();
        syncDialog.show();
    }

    private void syncShelves(List<Shelf> targets) {
        if (busy) {
            Util.toast(this, getString(R.string.sync_busy));
            return;
        }
        if (targets.isEmpty()) {
            Util.toast(this, getString(R.string.shelf_empty));
            return;
        }
        final String token = token();
        busy = true;
        syncCancelRequested = false;
        showSyncDialog();
        syncProgressText.setText(R.string.sync_running_multi);
        syncProgressBar.setIndeterminate(true);
        final BggClient.SyncCallback callback = new BggClient.SyncCallback() {
            @Override
            public boolean isCancelled() {
                return syncCancelRequested;
            }

            @Override
            public void onCollectionFetch(final String username) {
                main.post(() -> {
                    if (isFinishing() || syncProgressText == null) return;
                    syncProgressText.setText(getString(R.string.sync_fetching_collection, username));
                    syncProgressBar.setIndeterminate(true);
                });
            }

            @Override
            public void onDetailsProgress(final String username, final int done, final int total) {
                main.post(() -> {
                    if (isFinishing() || syncProgressText == null) return;
                    if (total <= 0) {
                        syncProgressText.setText(getString(R.string.sync_details_starting, username));
                        syncProgressBar.setIndeterminate(true);
                    } else {
                        int pct = (int) ((done * 100L) / total);
                        syncProgressBar.setIndeterminate(false);
                        syncProgressBar.setMax(total);
                        syncProgressBar.setProgress(done);
                        syncProgressText.setText(getString(R.string.sync_details_progress, username, done, total, pct));
                    }
                });
            }
        };
        new Thread(() -> {
            final StringBuilder errors = new StringBuilder();
            int ok = 0;
            boolean cancelled = false;
            for (Shelf s : targets) {
                if (syncCancelRequested) {
                    cancelled = true;
                    break;
                }
                try {
                    Map<Integer, SyncEntry> cached = db.getCachedGameMetadata();
                    List<SyncEntry> entries = BggClient.fetchCollection(s.username, token, cached, callback);
                    db.saveCollection(s.id, entries);
                    ok++;
                    if (syncCancelRequested) {
                        cancelled = true;
                        break;
                    }
                } catch (BggClient.CancelledException e) {
                    cancelled = true;
                    break;
                } catch (Exception e) {
                    if (syncCancelRequested) {
                        cancelled = true;
                        break;
                    }
                    android.util.Log.w("AQueJuguem", "Sync failed for " + s.username, e);
                    errors.append(getString(R.string.sync_error_shelf, s.username)).append("\n");
                }
            }
            final int okCount = ok;
            final boolean wasCancelled = cancelled;
            main.post(() -> {
                busy = false;
                if (syncDialog != null && syncDialog.isShowing()) syncDialog.dismiss();
                if (isFinishing()) return;
                refreshAll();
                if (wasCancelled) {
                    Util.toast(MainActivity.this, getString(R.string.sync_cancelled));
                } else if (errors.length() == 0) {
                    Util.toast(MainActivity.this, getString(R.string.sync_done_multi, okCount));
                } else {
                    new AlertDialog.Builder(MainActivity.this)
                            .setTitle(R.string.sync_error_title)
                            .setMessage(errors.toString().trim())
                            .setPositiveButton(R.string.close, null)
                            .show();
                }
            });
        }).start();
    }

    private void confirmClearData() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.pref_data_title)
                .setMessage(R.string.settings_clear_confirm)
                .setPositiveButton(R.string.delete, (d, w) -> {
                    db.clearAll();
                    prefs().edit().remove(PREF_DISABLED_SHELVES).apply();
                    refreshAll();
                    Util.toast(this, getString(R.string.clear_done));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private class ShelfAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return shelves.size();
        }

        @Override
        public Object getItem(int position) {
            return shelves.get(position);
        }

        @Override
        public long getItemId(int position) {
            return shelves.get(position).id;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            View v = convertView;
            if (v == null) {
                v = LayoutInflater.from(MainActivity.this).inflate(R.layout.row_shelf, parent, false);
            }
            Shelf s = shelves.get(position);
            TextView name = v.findViewById(R.id.textShelfName);
            TextView summary = v.findViewById(R.id.textShelfSummary);
            name.setText(s.username);
            String when = s.lastSync > 0
                    ? DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(new Date(s.lastSync))
                    : getString(R.string.shelf_never);
            summary.setText(getString(R.string.shelf_summary, s.count, when));
            return v;
        }
    }
}
