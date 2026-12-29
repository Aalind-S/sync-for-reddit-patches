import java.util.*;
import java.util.regex.*;

class CommentTest {
    @interface Nullable {}
    static class ContentValues extends HashMap<String, Object> {
        String getAsString(String key) { return (String) get(key); }
    }
    static class Logger {
        static void printDebug(java.util.function.Supplier<String> s) {}
        static void printInfo(java.util.function.Supplier<String> s) {}
    }
    static class t7 { static class z {
        static String a() { return "self"; }
        static SharedPreferences g(String key) { return new SharedPreferences(); }
    }}
    static class SharedPreferences {
        Set<String> getStringSet(String key, Set<String> fallback) { return fallback; }
    }
    static class SyncUpSettings {
        static Map<String, String> settings = new HashMap<>();
        static String word(String key, String fallback) { return settings.getOrDefault(key, fallback); }
    }
    static class ContentFilters {
// include ui/filters/ContentFilters.java|public static final int COMMENT_WORDS|static void setLimit
// include ui/filters/ContentFilters.java|private static Integer limit(String|private static final String HELP_ROW
    }
    static ContentValues row(String id, String parent, String author, String text, int score, boolean hidden) {
        ContentValues c = new ContentValues();
        c.put("_id", id);
        c.put("parent_id", parent);
        c.put("author", author);
        c.put("body_raw", text);
        c.put("score", score);
        c.put("score_hidden", hidden);
        ContentFilters.filterComment(c);
        assert id.equals(c.get("_id")) && parent.equals(c.get("parent_id"));
        return c;
    }
    static boolean collapsed(String id, String parent, String text) {
        return row(id, parent, "other", text, 1, false).containsKey("collapsed");
    }
    public static void main(String[] args) {
        SyncUpSettings.settings.put(ContentFilters.MODE_KEY, "leave_out");
        List<String> words = ContentFilters.listFor(5);
        words.add("regex:[");
        words.add("hide");
        assert collapsed("a", "t3_post", "hide");
        assert collapsed("b", "t1_a", "reply");
        assert collapsed("c", "t1_b", "nested");
        assert !collapsed("d", "t3_post", "sibling");
        words.clear();
        assert !collapsed("e", "t1_a", "later reply") : "stale filter";
        words.add("hide");
        assert collapsed("a", "t3_post", "hide");
        assert !collapsed("a", "t3_post", "edited");
        assert !collapsed("b", "t1_a", "reply");
        assert collapsed("a", "t3_post", "hide");
        ContentFilters.forget();
        assert !collapsed("b", "t1_a", "other account");
        SyncUpSettings.settings.put(ContentFilters.LOWEST_KEY, "1");
        SyncUpSettings.settings.put(ContentFilters.HIGHEST_KEY, "5");
        assert !collapsed("a", "t3_post", "at limit");
        assert row("a", "t3_post", "[deleted]", "x", 5, false).size() == 6;
        assert row("a", "t3_post", "other", "x", 6, false).containsKey("collapsed");
        assert row("a", "t3_post", "other", "x", 0, true).size() == 6;
        assert row("a", "t3_post", null, "", 0, false).size() == 6;
        assert row("a", "t3_post", "self", "x", 0, false).size() == 6;
        SyncUpSettings.settings.put(ContentFilters.HIGHEST_KEY, "-3");
        assert !collapsed("a", "t3_post", "inverted bounds");
        SyncUpSettings.settings.put(ContentFilters.MODE_KEY, "stub");
        ContentFilters.listFor(6).add("u/other");
        assert row("a", "t3_post", "other", "x", 1, false).containsKey("comment_filtered");
        assert !collapsed("b", "t1_a", "reply");
        System.out.println("Comment tree and rule checks passed");
    }
}
