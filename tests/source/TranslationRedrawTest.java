import java.util.HashMap;
import java.util.Map;

class TranslationRedrawTest {
    private static final String ID = "post1";
    private static final String TITLE = "Le titre";
    private static final String BODY = "Le texte original";
    private static final String TRANSLATED_TITLE = "The title";
    private static final String TRANSLATED_BODY = "The original text";
    private static final Map<String, Held> translations = new HashMap<>();
    private static int queuedWrites;

    public static void main(String[] args) {
        String original = asOne(TITLE, BODY);
        String translated = asOne(TRANSLATED_TITLE, TRANSLATED_BODY);
        translations.put(ID, new Held("fr", original.hashCode(), original.length(),
                translated.hashCode(), translated.length(), WITH_BOTH));

        xa.d staleView = new xa.d(TITLE, BODY);
        xa.d currentView = new xa.d(TRANSLATED_TITLE, TRANSLATED_BODY);
        for (int i = 0; i < 3; i++) {
            assert noteFor(staleView) == null;
            assert "translated from French".equals(noteFor(currentView));
        }
        assert queuedWrites == 0 : "a stale view redraw must not queue database writes";

        android.content.ContentValues unchanged = row(TITLE, BODY);
        putTheTranslationBackInto(unchanged);
        assert TRANSLATED_TITLE.equals(Stored.titleIn(unchanged));
        assert TRANSLATED_BODY.equals(Stored.writtenIn(unchanged, false));
        android.content.ContentValues edited = row(TITLE, "Un texte révisé");
        putTheTranslationBackInto(edited);
        assert TITLE.equals(Stored.titleIn(edited));
        assert "Un texte révisé".equals(Stored.writtenIn(edited, false));
        System.out.println("Only the storage hook reapplies unchanged translations");
    }

    static android.content.ContentValues row(String title, String body) {
        android.content.ContentValues row = new android.content.ContentValues();
        row.put(Stored.THE_ID, ID);
        row.put(Stored.THE_KIND, 0);
        Stored.into(row, false, title, body);
        return row;
    }

    static Map<String, Held> held() { return translations; }
    static Written written(String id) {
        return new Written(TITLE, BODY, TRANSLATED_TITLE, TRANSLATED_BODY);
    }

    // Records the old rendering path's attempt to start a background store write.
    static void putItBackAgain(String id, boolean isAComment) { queuedWrites++; }
    static void forgetLater(String id) { translations.remove(id); }
    static String named(String tag) { return "fr".equals(tag) ? "French" : null; }

    static class xa {
        static class d {
            final String title;
            final String body;
            d(String title, String body) { this.title = title; this.body = body; }
            String U() { return ID; }
            int Y0() { return 0; }
            String b1() { return title; }
            String P0() { return body; }
            String o() { return body; }
        }
    }

    static class android {
        static class content {
            static class ContentValues extends HashMap<String, Object> {
                String getAsString(String key) { return (String) get(key); }
                Integer getAsInteger(String key) { return (Integer) get(key); }
            }
        }
    }

    static class Stored {
        static final String THE_ID = "_id";
        static final String THE_KIND = "sync_type";
        static final int A_COMMENT = 11;
        static String titleIn(android.content.ContentValues row) { return row.getAsString("title"); }
        static String writtenIn(android.content.ContentValues row, boolean comment) {
            return row.getAsString("body");
        }
        static void into(android.content.ContentValues row, boolean comment, String title, String body) {
            row.put("title", title);
            row.put("body", body);
        }
    }

    static class Logger {
        static void printInfo(java.util.function.Supplier<String> message) {}
    }

// include translate/Originals.java|    private static final char BETWEEN|    /** What is known about one, beside
// include translate/Originals.java|    private static final class Held|    private Originals()
// include translate/Originals.java|    static final class Written|    /**
// include translate/Originals.java|    static String asOne|    /**
// include translate/Originals.java|    static void putTheTranslationBackInto|    /**
// include translate/Originals.java|    public static String noteFor|    /**
}
