package app.morphe.extension.syncforreddit.settings;

public final class S3RestoreTargetTest {
    public static void main(String[] args) {
        Object accountStore = new Object();
        Object sharedStore = new Object();
        S3RestoreTarget<Object> selected = new S3RestoreTarget<>("reader-one", accountStore);
        check(selected.account().equals("reader-one"), "picker owner stays fixed");
        check(selected.storeIfCurrent("reader-one", accountStore) == accountStore, "original file can be restored");
        check(selected.storeIfCurrent("reader-two", new Object()) == null, "different account cannot receive restore");
        check(selected.storeIfCurrent("reader-one", sharedStore) == null, "same account with a different active file stops");
        check(selected.storeIfCurrent("signed-out", sharedStore) == null, "sign-out stops an in-progress restore");

        S3RestoreTarget<Object> shared = new S3RestoreTarget<>("reader-one", sharedStore);
        check(shared.storeIfCurrent("reader-two", sharedStore) == null, "a shared file must still match the chosen account");
        check(shared.storeIfCurrent("reader-one", sharedStore) == sharedStore, "original shared file remains in use");
        System.out.println("S3 restore: original account and file, account switch, shared file and sign-out checks passed.");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
