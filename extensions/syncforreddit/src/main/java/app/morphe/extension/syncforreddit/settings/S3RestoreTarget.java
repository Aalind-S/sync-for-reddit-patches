package app.morphe.extension.syncforreddit.settings;

/** The account and preferences selected when the S3 restore picker was opened. */
final class S3RestoreTarget<T> {
    private final String account;
    private final T store;

    S3RestoreTarget(String account, T store) {
        this.account = account;
        this.store = store;
    }

    String account() {
        return account;
    }

    /** Returns the captured store only while both the account and the file still match. */
    T storeIfCurrent(String activeAccount, T activeStore) {
        return account.equals(activeAccount) && store == activeStore ? store : null;
    }
}
