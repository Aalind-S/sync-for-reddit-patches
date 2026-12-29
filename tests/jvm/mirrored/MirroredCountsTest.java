package app.morphe.extension.syncforreddit.mirrored;

// From the repository root:
// javac -d build/tests/mirrored extensions/syncforreddit/src/main/java/app/morphe/extension/syncforreddit/mirrored/MirroredCounts.java tests/jvm/mirrored/MirroredCountsTest.java
// java -cp build/tests/mirrored app.morphe.extension.syncforreddit.mirrored.MirroredCountsTest
public final class MirroredCountsTest {
    public static void main(String[] args) {
        MirroredCounts.noteReposts("other", 7);
        MirroredCounts.noteReposts("post", 2);
        check("post", 2);
        MirroredCounts.noteReposts("post", 1);
        check("post", 1);
        MirroredCounts.noteReposts("post", 0);
        check("post", 0);
        check("other", 7);
        MirroredCounts.noteReposts("post", 3);
        check("post", 3);
        System.out.println("Mirrored repost refresh and post isolation passed.");
    }

    private static void check(String id, int expected) {
        int actual = MirroredCounts.repostsOf(id);
        if (actual != expected) throw new AssertionError(id + " expected " + expected + " but got " + actual);
    }
}
