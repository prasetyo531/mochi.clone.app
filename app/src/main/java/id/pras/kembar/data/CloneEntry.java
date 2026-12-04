package id.pras.kembar.data;

/** Satu clone: aplikasi {@code packageName} di user virtual {@code userId}. */
public final class CloneEntry {
    public final String packageName;
    public final int userId;
    public final long createdAt;

    public CloneEntry(String packageName, int userId, long createdAt) {
        this.packageName = packageName;
        this.userId = userId;
        this.createdAt = createdAt;
    }

    /** Nomor clone yang ditampilkan ke pengguna (mulai dari 1). */
    public int number() {
        return userId + 1;
    }
}
