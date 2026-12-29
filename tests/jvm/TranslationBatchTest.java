package app.morphe.extension.syncforreddit.translate;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class TranslationBatchTest {
    private static final String ORIGINAL = "Bonjour.\n\nMerci.";

    private static String translate(Object... reply) throws Exception {
        List<String> runs = new ArrayList<>();
        Markdown.translated(ORIGINAL, run -> {
            runs.add(run);
            return run;
        });
        Map<String, String> answers = new HashMap<>();
        TranslationBatch.collect("Mock provider", runs, reply.length, index -> reply[index], answers);
        return Markdown.translated(ORIGINAL, answers::get);
    }

    private static void rejects(Object... reply) throws Exception {
        try {
            String text = translate(reply);
            throw new AssertionError("Incomplete response was accepted: " + text);
        } catch (IllegalStateException expected) {
            if (!expected.getMessage().startsWith("Mock provider")) throw expected;
        }
    }

    public static void main(String[] args) throws Exception {
        rejects("Hello.");
        rejects("Hello.", null);
        rejects("Hello.", "  ");
        rejects("Hello.", 42);
        String retried = translate("Hello.", "Thank you.");
        if (!"Hello.\n\nThank you.".equals(retried)) {
            throw new AssertionError("Complete retry returned: " + retried);
        }
        System.out.println("Translation batches reject incomplete replies and preserve complete Markdown");
    }
}
