package org.aquejuguem.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import java.util.ArrayList;

public class TagResultsActivity extends Activity {
    private Db db;
    private GameListController gamesController;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_collection);
        View root = findViewById(android.R.id.content);
        View activeButton = root.findViewById(R.id.btnActiveCollections);
        if (activeButton != null) activeButton.setVisibility(View.GONE);

        long[] ids = getIntent().getLongArrayExtra("shelfIds");
        final ArrayList<Long> shelfIds = new ArrayList<>();
        if (ids != null) {
            for (long id : ids) if (id > 0) shelfIds.add(id);
        }
        String kind = getIntent().getStringExtra("tagKind");
        String value = getIntent().getStringExtra("tagValue");
        if (value == null) value = "";

        FilterCriteria initial = new FilterCriteria();
        if ("category".equals(kind)) initial.categories.add(value);
        else if ("mechanic".equals(kind)) initial.mechanics.add(value);
        else if ("family".equals(kind)) initial.families.add(value);
        else if ("designer".equals(kind)) initial.designer = value;
        else if ("publisher".equals(kind)) initial.publisher = value;

        int labelRes = R.string.filter_category;
        if ("mechanic".equals(kind)) labelRes = R.string.filter_mechanic;
        else if ("family".equals(kind)) labelRes = R.string.filter_family;
        else if ("designer".equals(kind)) labelRes = R.string.filter_designer;
        else if ("publisher".equals(kind)) labelRes = R.string.filter_publisher;
        setTitle(getString(R.string.tag_results_title, getString(labelRes), value));

        db = new Db(this);
        gamesController = new GameListController(this, root, db, () -> new ArrayList<>(shelfIds), initial);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gamesController != null) gamesController.refresh(true);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (gamesController != null) gamesController.onActivityResult(requestCode, resultCode, data);
    }

    @Override
    protected void onDestroy() {
        if (gamesController != null) gamesController.destroy();
        if (db != null) db.close();
        super.onDestroy();
    }
}
