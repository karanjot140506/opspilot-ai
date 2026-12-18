package opspilot_backend.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.web.client.ResourceAccessException;

import opspilot_backend.ai.repository.KnowledgeSearchRepository.KnowledgeSearchResult;

class KnowledgeAnswerServiceTest {
    private final KnowledgeSearchService searchService = mock(KnowledgeSearchService.class);
    private final ChatClient.Builder builder = mock(ChatClient.Builder.class);
    private final ChatClient chatClient = mock(ChatClient.class);
    private final ChatClient.ChatClientRequestSpec request = mock(ChatClient.ChatClientRequestSpec.class);
    private final ChatClient.CallResponseSpec response = mock(ChatClient.CallResponseSpec.class);
    private KnowledgeAnswerService service;

    @BeforeEach
    void prepareChatClient() {
        when(builder.build()).thenReturn(chatClient);
        when(chatClient.prompt()).thenReturn(request);
        when(request.system(anyString())).thenReturn(request);
        when(request.user(anyString())).thenReturn(request);
        when(request.call()).thenReturn(response);
        when(response.content()).thenReturn("The documented recovery is to restart the service.");
        service = new KnowledgeAnswerService(builder, searchService);
    }

    @Test
    void passesRetrievedSourceAndChunkContentToAnswerGeneration() {
        when(searchService.search("How to restore database connection", 5)).thenReturn(List.of(
                result(1, 4, "Database recovery", 2, "Restart the database service.")));

        String answer = service.askQuestion("How to restore database connection");

        assertTrue(answer.endsWith("Answer based on your OpsPilot knowledge base."));
        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(request).user(prompt.capture());
        assertTrue(prompt.getValue().contains("Source: Database recovery"));
        assertTrue(prompt.getValue().contains("Chunk: 2"));
        assertTrue(prompt.getValue().contains("Restart the database service."));
        assertTrue(prompt.getValue().contains("How to restore database connection"));
        verify(request).call();
    }

    @Test
    void labelsGeneralFallbackAsNotVerifiedAgainstInternalDocumentation() {
        when(searchService.search("Unsupported question", 5)).thenReturn(List.of());

        String answer = service.askQuestion("Unsupported question");

        assertTrue(answer.contains("The documented recovery is to restart the service."));
        assertTrue(answer.endsWith(
                "General AI guidance — not verified against your internal documentation."));
        ArgumentCaptor<String> systemPrompt = ArgumentCaptor.forClass(String.class);
        verify(request).system(systemPrompt.capture());
        assertTrue(systemPrompt.getValue().contains("no matching OpsPilot documentation"));
        verify(request).call();
    }

    @Test
    void includesMultipleRetrievedDocumentsInGenerationContext() {
        when(searchService.search("How does failover work", 5)).thenReturn(List.of(
                result(1, 10, "Primary Database Runbook", 0, "Promote the standby database."),
                result(2, 11, "Service Recovery Guide", 3, "Verify application health checks.")));

        service.askQuestion("How does failover work");

        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(request).user(prompt.capture());
        assertTrue(prompt.getValue().contains("Source: Primary Database Runbook"));
        assertTrue(prompt.getValue().contains("Promote the standby database."));
        assertTrue(prompt.getValue().contains("Source: Service Recovery Guide"));
        assertTrue(prompt.getValue().contains("Verify application health checks."));
    }

    @Test
    void propagatesChatModelFailures() {
        when(searchService.search("Database failure", 5)).thenReturn(List.of(
                result(1, 1, "Database Runbook", 0, "Check database health.")));
        RuntimeException failure = new ResourceAccessException("chat provider unavailable");
        when(response.content()).thenThrow(failure);

        assertSame(failure, assertThrows(RuntimeException.class,
                () -> service.askQuestion("Database failure")));
        verify(request, times(1)).call();
    }

    private static KnowledgeSearchResult result(long chunkId, long documentId, String title,
            int chunkIndex, String content) {
        return new KnowledgeSearchResult(chunkId, documentId, title, chunkIndex, content, 0.9);
    }
}
