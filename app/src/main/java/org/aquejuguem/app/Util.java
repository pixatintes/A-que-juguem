package org.aquejuguem.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

public class Util {
    public static final String BGG_HOME = "https://boardgamegeek.com/";

    public static void toast(Activity a, String msg) {
        if (a != null && !a.isFinishing()) {
            Toast.makeText(a, msg, Toast.LENGTH_SHORT).show();
        }
    }

    public static void openUrl(Activity a, String url) {
        try {
            a.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
        } catch (Exception e) {
            toast(a, a.getString(R.string.no_browser));
        }
    }

    public static String versionName(Activity a) {
        try {
            PackageInfo pi = a.getPackageManager().getPackageInfo(a.getPackageName(), 0);
            return pi.versionName == null ? "1.0.0" : pi.versionName;
        } catch (Exception e) {
            return "1.0.0";
        }
    }

    public static void showAbout(Activity a) {
        View view = LayoutInflater.from(a).inflate(R.layout.dialog_about, null);
        TextView msg = view.findViewById(R.id.textAbout);
        msg.setText(a.getString(R.string.about_text, versionName(a)));
        ImageView logo = view.findViewById(R.id.imgPoweredByBgg);
        logo.setOnClickListener(v -> openUrl(a, BGG_HOME));
        new AlertDialog.Builder(a)
                .setTitle(a.getString(R.string.about_title))
                .setView(view)
                .setPositiveButton(R.string.close, null)
                .show();
    }
}
