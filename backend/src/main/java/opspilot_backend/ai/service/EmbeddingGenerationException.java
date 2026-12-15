package opspilot_backend.ai.service;

public class EmbeddingGenerationException extends RuntimeException {
    private final boolean dependencyFailure;

    public EmbeddingGenerationException(String message) {
        super(message);
        this.dependencyFailure = false;
    }

    public EmbeddingGenerationException(String message, Throwable cause) {
        super(message, cause);
        this.dependencyFailure = AiDependencyFailure.causedByDependencyFailure(cause);
    }

    public boolean isDependencyFailure() {
        return dependencyFailure;
    }
}
