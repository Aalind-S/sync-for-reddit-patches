package app.morphe.extension.syncforreddit.translate;

import java.util.List;
import java.util.Map;

/** Validates that a cloud service answered every run before its translation can be reused. */
final class TranslationBatch {
    private TranslationBatch() {}

    interface Reply {
        Object at(int index) throws Exception;
    }

    static void collect(String service, List<String> sent, int received, Reply reply,
                        Map<String, String> answered) throws Exception {
        if (received != sent.size()) {
            throw new IllegalStateException(service + " returned an incomplete translation");
        }

        for (int index = 0; index < received; index++) {
            Object value = reply.at(index);
            if (!(value instanceof String) || ((String) value).trim().isEmpty()) {
                throw new IllegalStateException(service + " returned an empty or invalid translation");
            }
            answered.put(sent.get(index), (String) value);
        }
    }
}
