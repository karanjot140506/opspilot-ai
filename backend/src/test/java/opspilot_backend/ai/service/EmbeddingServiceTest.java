package opspilot_backend.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import org.junit.jupiter.api.Test;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.web.client.ResourceAccessException;

class EmbeddingServiceTest {
    private final EmbeddingModel model = mock(EmbeddingModel.class);
    private final EmbeddingService service = new EmbeddingService(model);

    @Test void acceptsExactly768FiniteValues() {
        float[] expected = new float[768];
        when(model.embed("text")).thenReturn(expected);
        assertSame(expected, service.generateEmbedding("text"));
    }

    @Test void rejectsNullAndEmptyVectors() {
        when(model.embed("null")).thenReturn(null);
        when(model.embed("empty")).thenReturn(new float[0]);
        assertThrows(EmbeddingGenerationException.class, () -> service.generateEmbedding("null"));
        assertThrows(EmbeddingGenerationException.class, () -> service.generateEmbedding("empty"));
    }

    @Test void rejectsWrongDimensionsWithoutPaddingOrTruncation() {
        when(model.embed("short")).thenReturn(new float[767]);
        assertTrue(assertThrows(EmbeddingGenerationException.class, () -> service.generateEmbedding("short"))
                .getMessage().contains("exactly 768"));
    }

    @Test void rejectsNanAndPositiveOrNegativeInfinity() {
        for (float invalid : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            float[] values = new float[768];
            values[31] = invalid;
            when(model.embed("invalid")).thenReturn(values);
            assertTrue(assertThrows(EmbeddingGenerationException.class, () -> service.generateEmbedding("invalid"))
                    .getMessage().contains("non-finite"));
        }
    }

    @Test void convertsModelFailuresToClearApplicationException() {
        when(model.embed("down")).thenThrow(new ResourceAccessException("transport failed"));
        var failure = assertThrows(EmbeddingGenerationException.class, () -> service.generateEmbedding("down"));
        assertEquals("Unable to generate an embedding from the configured model.", failure.getMessage());
        assertTrue(failure.isDependencyFailure());
    }

    @Test
    void doesNotClassifyProgrammingFailuresAsDependencyFailures() {
        when(model.embed("bug")).thenThrow(new IllegalStateException("unexpected programming error"));
        assertThrows(IllegalStateException.class, () -> service.generateEmbedding("bug"));
    }
}
