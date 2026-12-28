package app.morphe.extension.syncforreddit.settings;

/** The account and preferences used for one S3 backup or restore. */
final class S3BackupAccount<T> {
    private final String account;
    private final T store;

    S3BackupAccount(String account, T store) {
        this.account = account;
        this.store = store;
    }

    String account() {
        return account;
    }

    String prefix(String folder) {
        return folder + "/" + account + "/";
    }

    /** Returns the captured store only while both the account and the file still match. */
    T storeIfCurrent(String activeAccount, T activeStore) {
        return account.equals(activeAccount) && store == activeStore ? store : null;
    }
}
