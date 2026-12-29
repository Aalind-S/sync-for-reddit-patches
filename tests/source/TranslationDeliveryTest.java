import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

class TranslationDeliveryTest {
    static String provider = "google";
    static String target = "fr";
    static Runnable onReply;
    static String written;
    static boolean cached;
    static final MainThread onTheMainThread = new MainThread();

    static class MainThread extends LinkedBlockingQueue<Runnable> {
        void post(Runnable task) { add(task); }
    }

    static class Context {}
    static class CursorLoader {}
    static class Utils { static Context getContext() { return new Context(); } }
    static class Logger { static void printInfo(java.util.function.Supplier<String> message) {} }
    static class TranslationSettings {
        static String service(Context context) { return provider; }
        static String language(Context context) { return target; }
// include translate/TranslationSettings.java|static void requireCurrent(|    public static boolean bool
    }
    static class Originals {
        static class Written { String title, body; }
        static Written written(String id) { return null; }
        static void forget(String id) {}
        static void remember(String id, String title, String body, String translatedTitle,
                             String translatedBody, String from) {}
    }
    static class Stored {
        static final int A_COMMENT = 11;
        static void write(Context context, String id, boolean comment, String title, String body) {
            assert "original-id".equals(id);
            written = body;
        }
    }
    static class xa {
        static class d {
            String U() { return "original-id"; }
            int Y0() { return Stored.A_COMMENT; }
            String o() { return "Original text"; }
            String P0() { return o(); }
            String b1() { return null; }
        }
    }
    static class da {
        static class d {
            String shown, error;
            static void x4(d sheet, String from, String text) { sheet.shown = text; }
            static void v4(d sheet, String error) { sheet.error = error; }
        }
    }
    static class Markdown { static boolean worthTranslating(String text) { return text != null; } }
    static class OnDeviceTranslator {
        static final String UNKNOWN = "und";
        static String languageOf(String text) { return "en"; }
        static boolean isTheSameLanguage(String from, String into) { return from.equals(into); }
        static String because(Exception error) { return error.toString(); }
    }
    static class WhatItIsAbout { static String forThis(Context context, xa.d content, CursorLoader reader) { return null; } }
    static class TranslationCache {
        record Translated(String text, String from) {}
        static Translated remembered(Context context, String text, String service, String into) {
            if (cached) {
                assert "google".equals(service) && "fr".equals(into);
                return new Translated("Cached translation", "en");
            }
            return null;
        }
        static void remember(Context context, String text, String service, String into, Translated translated) {}
    }
    static class TranslateNow {
        static String idOf(da.d sheet) { return "original-id"; }
        static String asWritten(da.d sheet) { return "Original text"; }
        static String by(String service, String text, String from, String into, boolean markdown, String about) {
            onReply.run();
            return "Translated text";
        }
// include translate/TranslateNow.java|public static void instead(|    /** @return What the sheet is about
// include translate/TranslateNow.java|private static void answer(|
    }

    static String justWords(String text) { return text; }
    static String already(String into) { return into; }
    static void say(String text) {}
// include translate/WithoutTheSheet.java|enum Came {|    /**
// include translate/WithoutTheSheet.java|static Came of(|    private static String justWords

    static void reset() {
        provider = "google";
        target = "fr";
        written = null;
        cached = false;
        onReply = () -> {};
    }

    static da.d openSheet() throws Exception {
        da.d sheet = new da.d();
        TranslateNow.instead(sheet, "Original text", "en");
        Runnable delivery = onTheMainThread.poll(5, TimeUnit.SECONDS);
        if (delivery == null) throw new AssertionError("missing sheet response");
        delivery.run();
        return sheet;
    }

    public static void main(String[] args) throws Exception {
        reset();
        onReply = () -> target = "de";
        try {
            of(new xa.d(), "en", false, null);
        } catch (IllegalStateException expected) {
            assert expected.getMessage().contains("settings changed");
        }
        assert written == null : "stale translation was written after changing target language";

        reset();
        assert of(new xa.d(), "en", false, null) == Came.TRANSLATED;
        assert "Translated text".equals(written);

        reset();
        cached = true;
        da.d staleSheet = new da.d();
        TranslateNow.instead(staleSheet, "Original text", "en");
        Runnable delivery = onTheMainThread.poll(5, TimeUnit.SECONDS);
        if (delivery == null) throw new AssertionError("missing cached sheet response");
        provider = "deepl";
        delivery.run();
        assert staleSheet.shown == null && staleSheet.error != null : "stale cached result reached the sheet";

        reset();
        cached = true;
        assert "Cached translation".equals(openSheet().shown);
        System.out.println("Translation delivery uses the selected target and provider");
    }
}
