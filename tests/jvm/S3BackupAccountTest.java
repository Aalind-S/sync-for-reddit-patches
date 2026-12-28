package app.morphe.extension.syncforreddit.settings;

public final class S3BackupAccountTest {
    public static void main(String[] args) {
        Object accountStore = new Object();
        Object sharedStore = new Object();
        S3BackupAccount<Object> selected = new S3BackupAccount<>("reader-one", accountStore);
        check(selected.account().equals("reader-one"), "picker owner stays fixed");
        check(selected.storeIfCurrent("reader-one", accountStore) == accountStore, "original file can be restored");
        check(selected.storeIfCurrent("reader-two", new Object()) == null, "different account cannot receive restore");
        check(selected.storeIfCurrent("reader-one", sharedStore) == null, "same account with a different active file stops");
        check(selected.storeIfCurrent("signed-out", sharedStore) == null, "sign-out stops an in-progress restore");

        S3BackupAccount<Object> shared = new S3BackupAccount<>("reader-one", sharedStore);
        check(shared.storeIfCurrent("reader-two", sharedStore) == null, "a shared file must still match the chosen account");
        check(shared.storeIfCurrent("reader-one", sharedStore) == sharedStore, "original shared file remains in use");

        String uploadPrefix = selected.prefix("sync-up");
        check(uploadPrefix.equals("sync-up/reader-one/"), "upload uses the owner of the serialized settings");
        check(selected.storeIfCurrent("reader-two", sharedStore) == null, "account change before upload cancels it");
        check(selected.prefix("sync-up").equals(uploadPrefix), "retention stays with the upload owner");
        S3BackupAccount<Object> signedOut = new S3BackupAccount<>("signed-out", sharedStore);
        check(signedOut.prefix("sync-up").equals("sync-up/signed-out/"), "signed-out backup uses its own folder");
        System.out.println("S3 backup and restore: account ownership, shared files, upload and retention folders passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
