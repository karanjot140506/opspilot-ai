package opspilot_backend.ai.service;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import org.springframework.ai.retry.TransientAiException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;

/** Identifies transport failures and upstream server errors without masking application bugs. */
public final class AiDependencyFailure {
    private AiDependencyFailure() {
    }

    public static boolean causedByDependencyFailure(Throwable failure) {
        Set<Throwable> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        Throwable current = failure;
        while (current != null && visited.add(current)) {
            if (current instanceof ResourceAccessException
                    || current instanceof TransientAiException) {
                return true;
            }
            if (current instanceof RestClientResponseException responseException
                    && responseException.getStatusCode().is5xxServerError()) {
                return true;
            }
            current = current.getCause();
        }
        return false;
    }
}
