
package opspilot_backend.ai.service;

import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.stereotype.Service;

@Service
public class EmbeddingService {
    public static final int REQUIRED_DIMENSIONS = 768;

    private final EmbeddingModel embeddingModel;

    public EmbeddingService(EmbeddingModel embeddingModel) {
        this.embeddingModel = embeddingModel;
    }

    public float[] generateEmbedding(String text) {
        final float[] embedding;
        try {
            embedding = embeddingModel.embed(text);
        } catch (RuntimeException exception) {
            if (AiDependencyFailure.causedByDependencyFailure(exception)) {
                throw new EmbeddingGenerationException(
                        "Unable to generate an embedding from the configured model.", exception);
            }
            throw exception;
        }

        if (embedding == null || embedding.length == 0) {
            throw new EmbeddingGenerationException("The embedding model returned an empty vector.");
        }
        if (embedding.length != REQUIRED_DIMENSIONS) {
            throw new EmbeddingGenerationException(
                    "The embedding model returned " + embedding.length + " values; exactly " + REQUIRED_DIMENSIONS + " are required.");
        }
        for (int index = 0; index < embedding.length; index++) {
            if (!Float.isFinite(embedding[index])) {
                throw new EmbeddingGenerationException("The embedding model returned a non-finite value at index " + index + ".");
            }
        }
        return embedding;
    }

    public int getEmbeddingDimension() {
        return embeddingModel.dimensions();
    }
}
