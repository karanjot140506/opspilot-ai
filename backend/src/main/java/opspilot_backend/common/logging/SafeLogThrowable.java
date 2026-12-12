package opspilot_backend.common.logging;

import java.util.IdentityHashMap;
import java.util.Map;

/** Creates a throwable suitable for logging stack frames without exception messages. */
public final class SafeLogThrowable {
    private SafeLogThrowable() {}

    public static Throwable from(Throwable source) {
        if (source == null) {
            throw new IllegalArgumentException("source cannot be null");
        }
        return copyStackTrace(source, new IdentityHashMap<>());
    }

    private static Throwable copyStackTrace(
            Throwable source,
            Map<Throwable, Throwable> sanitized) {

        Throwable existing = sanitized.get(source);
        if (existing != null) {
            return existing;
        }

        Throwable safe = new Throwable(source.getClass().getName());
        sanitized.put(source, safe);
        safe.setStackTrace(source.getStackTrace());

        Throwable cause = source.getCause();
        if (cause != null && cause != source) {
            safe.initCause(copyStackTrace(cause, sanitized));
        }
        for (Throwable suppressed : source.getSuppressed()) {
            safe.addSuppressed(copyStackTrace(suppressed, sanitized));
        }
        return safe;
    }
}
