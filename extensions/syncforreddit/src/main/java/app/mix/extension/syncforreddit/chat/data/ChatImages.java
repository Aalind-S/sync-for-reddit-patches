/*
 * Copyright 2026 IMXEren.
 * https://gitlab.com/IMXEren/mix-patches
 *
 * See the included NOTICE file for GPLv3 §7(b) and §7(c) terms that apply to this code.
 */
package app.mix.extension.syncforreddit.chat.data;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ImageDecoder;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import app.mix.extension.syncforreddit.CurrentAccount;
import app.morphe.extension.shared.Utils;

/** Loads chat images, reactions and stickers, animating GIFs where Android can (9+). */
public final class ChatImages {
    static final int CACHE_KB = 12 * 1024;
    // Encoded bytes are cached, as an animated drawable can only be shown by one view at a time.
    private static final LruCache<String, byte[]> CACHE = new LruCache<String, byte[]>(CACHE_KB) {
        @Override
        protected int sizeOf(String key, byte[] value) {
            return Math.max(1, value.length / 1024);
        }
    };
    // Still pictures decoded at the size shown, so a row bound again shows them at once.
    private static final LruCache<String, android.graphics.Bitmap> STILLS =
            new LruCache<String, android.graphics.Bitmap>(CACHE_KB) {
                @Override
                protected int sizeOf(String key, android.graphics.Bitmap value) {
                    return Math.max(1, value.getByteCount() / 1024);
                }
            };
    private static final ExecutorService IO = Executors.newFixedThreadPool(3);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private ChatImages() {}

    // Only UI code touches bindings. Queued work never owns a view or its Activity.
    private static final Map<ImageView, Binding> bindings = new WeakHashMap<>();
    private static final Map<String, ArrayDeque<Binding>> pending = new HashMap<>();

    private static final class Binding implements View.OnAttachStateChangeListener {
        final WeakReference<ImageView> target;
        final String account, url;
        final int size;
        volatile boolean cancelled;

        Binding(ImageView view, String account, String url, int size) {
            target = new WeakReference<>(view);
            this.account = account;
            this.url = url;
            this.size = size;
        }

        @Override public void onViewDetachedFromWindow(View view) {
            cancelled = true;
        }

        @Override public void onViewAttachedToWindow(View view) {
            if (cancelled && bindings.get(view) == this) {
                load((ImageView) view, account.equalsIgnoreCase(CurrentAccount.name()) ? url : null, size);
            }
        }

        void deliver(Drawable result) {
            ImageView view = target.get();
            if (view == null || cancelled || bindings.get(view) != this) return;
            bindings.remove(view);
            view.removeOnAttachStateChangeListener(this);
            if (result != null && account.equalsIgnoreCase(CurrentAccount.name())) {
                try {
                    startAnimation(result);
                } catch (RuntimeException unreadable) {
                    return;
                }
                view.setImageDrawable(result);
            }
        }
    }

    /** Bind on the UI thread, including during construction before first attachment. */
    public static void load(ImageView view, String url, int maxPx) {
        Binding old = bindings.remove(view);
        if (old != null) {
            old.cancelled = true;
            view.removeOnAttachStateChangeListener(old);
        }
        String account = CurrentAccount.name();
        if (url == null || account == null) return;
        String key = account + '\u0000' + url;
        Bitmap hit = STILLS.get(key + '\u0000' + maxPx);
        if (hit != null) {
            view.setImageDrawable(new BitmapDrawable(Utils.getContext().getResources(), hit));
            return;
        }
        Binding next = new Binding(view, account, url, maxPx);
        bindings.put(view, next);
        view.addOnAttachStateChangeListener(next);
        synchronized (pending) {
            ArrayDeque<Binding> queue = pending.get(key);
            if (queue != null) {
                queue.add(next);
                return;
            }
            queue = new ArrayDeque<>();
            queue.add(next);
            pending.put(key, queue);
        }
        IO.execute(() -> drain(key, account, url));
    }

    // Poll and retire atomically with registration. Only one worker reads a URL
    // per account, even when the encoded body is too large for the LRU.
    private static Binding take(String key) {
        synchronized (pending) {
            ArrayDeque<Binding> queue = pending.get(key);
            Binding next;
            while ((next = queue.poll()) != null) {
                if (!next.cancelled && next.target.get() != null) return next;
            }
            pending.remove(key);
            return null;
        }
    }

    private static void drain(String key, String account, String url) {
        byte[] bytes = CACHE.get(key);
        boolean attempted = bytes != null;
        Bitmap last = null;
        int lastSize = 0;
        Binding request;
        while ((request = take(key)) != null) {
            Binding binding = request;
            try {
                if (!account.equalsIgnoreCase(CurrentAccount.name())) {
                    MAIN.post(() -> binding.deliver(null));
                    continue;
                }
                if (!attempted) {
                    attempted = true;
                    bytes = ChatAvatars.bytes(url, account);
                    if (bytes != null) CACHE.put(key, bytes);
                }
                if (binding.cancelled || binding.target.get() == null) continue;
                String still = key + '\u0000' + binding.size;
                Bitmap shared = lastSize == binding.size && last != null ? last : STILLS.get(still);
                Drawable result;
                if (shared != null) {
                    result = new BitmapDrawable(Utils.getContext().getResources(), shared);
                } else {
                    // Each animated drawable owns playback state, even at identical sizes.
                    result = bytes == null ? null : decode(bytes, binding.size);
                    if (result instanceof BitmapDrawable) {
                        last = ((BitmapDrawable) result).getBitmap();
                        lastSize = binding.size;
                        STILLS.put(still, last);
                    }
                }
                MAIN.post(() -> binding.deliver(result));
            } catch (RuntimeException unreadable) {
                // One bad decode must not strand this URL or its later requests.
                MAIN.post(() -> binding.deliver(null));
            }
        }
    }

    private static void startAnimation(Drawable drawable) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && drawable instanceof AnimatedImageDrawable)
            ((AnimatedImageDrawable) drawable).start();
    }

    private static Drawable decode(byte[] bytes, int maxPx) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            try {
                return ImageDecoder.decodeDrawable(
                        ImageDecoder.createSource(ByteBuffer.wrap(bytes)), (decoder, info, source) -> {
                            int longer = Math.max(info.getSize().getWidth(), info.getSize().getHeight());
                            if (longer > maxPx) {
                                float scale = maxPx / (float) longer;
                                decoder.setTargetSize(Math.max(1, Math.round(info.getSize().getWidth() * scale)),
                                        Math.max(1, Math.round(info.getSize().getHeight() * scale)));
                            }
                        });
            } catch (IOException | RuntimeException unreadable) {
                return null;
            }
        }
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeByteArray(bytes, 0, bytes.length, bounds);
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (Math.max(bounds.outWidth, bounds.outHeight) / (options.inSampleSize * 2) >= maxPx)
            options.inSampleSize *= 2;
        android.graphics.Bitmap bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.length, options);
        return bitmap == null ? null : new BitmapDrawable(Utils.getContext().getResources(), bitmap);
    }
}
