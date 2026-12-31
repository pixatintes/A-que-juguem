package org.aquejuguem.app;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;

import java.util.ArrayList;
import java.util.Collections;

public class CollectionActivity extends Activity {
    private Db db;
    private GameListController gamesController;
    private long shelfId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        shelfId = getIntent().getLongExtra("shelfId", -1);
        String name = getIntent().getStringExtra("shelfName");
        if (name != null && !name.isEmpty()) setTitle(name);
        setContentView(R.layout.activity_collection);
        View root = findViewById(android.R.id.content);
        View activeButton = root.findViewById(R.id.btnActiveCollections);
        if (activeButton != null) activeButton.setVisibility(View.GONE);
        db = new Db(this);
        gamesController = new GameListController(this, root, db, () -> {
            ArrayList<Long> ids = new ArrayList<>();
            if (shelfId > 0) ids.add(shelfId);
            return ids;
        });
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
