package org.aquejuguem.app;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class ImageLoader {
    private static final String USER_AGENT = "AQueJuguem/1.0 (org.aquejuguem.app; https://github.com/pixatintes/A-que-juguem)";
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(4);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final LruCache<String, Bitmap> CACHE = new LruCache<String, Bitmap>(
            (int) Math.min(16 * 1024 * 1024, Runtime.getRuntime().maxMemory() / 8)) {
        @Override
        protected int sizeOf(String key, Bitmap value) {
            return value.getByteCount() / 1024;
        }
    };

    private ImageLoader() {
    }

    public static void load(final ImageView view, String url) {
        final String u = url == null ? "" : url.trim();
        if (u.isEmpty()) {
            view.setTag(null);
            view.setImageDrawable(null);
            return;
        }
        view.setTag(u);
        Bitmap cached = CACHE.get(u);
        if (cached != null) {
            view.setImageBitmap(cached);
            return;
        }
        view.setImageDrawable(null);
        EXECUTOR.execute(() -> {
            final Bitmap bitmap = fetch(u);
            if (bitmap != null) CACHE.put(u, bitmap);
            MAIN.post(() -> {
                if (u.equals(view.getTag())) {
                    if (bitmap != null) view.setImageBitmap(bitmap);
                    else view.setImageDrawable(null);
                }
            });
        });
    }

    private static Bitmap fetch(String urlStr) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(urlStr).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(20000);
            conn.setRequestProperty("User-Agent", USER_AGENT);
            if (conn.getResponseCode() == 200) {
                try (InputStream in = conn.getInputStream()) {
                    return BitmapFactory.decodeStream(in);
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (conn != null) conn.disconnect();
        }
        return null;
    }
}
