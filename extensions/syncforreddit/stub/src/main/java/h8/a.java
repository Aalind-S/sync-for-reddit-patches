package h8;

import android.net.Uri;

/**
 * Sync's backup folder: the one a reader chooses under Settings, Backup, kept as a tree uri with
 * a permission that outlives a restart.
 *
 * <p>Compile only, and named as the app names it. Only the members used are declared, and both
 * are public and static in the app, which is checked by the patch before anything calls
 * them.
 */
public class a {
    /** The folder itself, or a uri that resolves to nothing where none has been chosen. */
    public static Uri a() {
        throw new UnsupportedOperationException("Stub");
    }

    /** Whether a folder has been chosen and can still be read and written. */
    public static boolean c() {
        throw new UnsupportedOperationException("Stub");
    }
}
