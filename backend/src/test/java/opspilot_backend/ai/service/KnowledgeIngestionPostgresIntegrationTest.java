package opspilot_backend.ai.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import javax.sql.DataSource;
import com.zaxxer.hikari.HikariDataSource;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.ai.repository.KnowledgeDocumentRepository;
import opspilot_backend.ai.repository.KnowledgeChunkRepository;
import opspilot_backend.ai.repository.KnowledgeSearchRepository;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
@AutoConfigureMockMvc
class KnowledgeIngestionPostgresIntegrationTest {
    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(
            DockerImageName.parse("pgvector/pgvector:pg17").asCompatibleSubstituteFor("postgres"));

    static {
        POSTGRES.withDatabaseName("opspilot_test");
        POSTGRES.withUsername("opspilot_test");
        POSTGRES.withPassword("opspilot_test");
        POSTGRES.withInitScript("db/test/01-enable-pgvector.sql");
    }

    @DynamicPropertySource
    static void postgresProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("app.jwt.secret", () -> "test-only-signing-key-not-used-for-production");
        registry.add("spring.ai.ollama.base-url", () -> "http://127.0.0.1:1");
    }

    @Autowired private Flyway flyway;
    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private KnowledgeIngestionService ingestionService;
    @Autowired private KnowledgeDocumentRepository documents;
    @MockitoBean private EmbeddingService embeddingService;
    @MockitoSpyBean private KnowledgeChunkRepository chunkRepository;
    @Autowired private KnowledgeSearchRepository searchRepository;
    @Autowired private MockMvc mockMvc;

    private final Set<Long> documentIds = ConcurrentHashMap.newKeySet();

    @AfterEach
    void cleanTestRows() {
        documentIds.forEach(documents::deleteById);
        documentIds.clear();
    }

    @Test
    void freshPostgresRunsAllMigrationsWithVectorEnabledAndHibernateValidation() throws Exception {
        try (var connection = dataSource.getConnection()) {
            assertEquals("PostgreSQL", connection.getMetaData().getDatabaseProductName());
        }
        assertEquals("13", flyway.info().current().getVersion().toString());
        assertEquals(1, jdbc.queryForObject("select count(*) from pg_extension where extname = 'vector'", Integer.class));
        assertEquals("vector(768)", jdbc.queryForObject("""
                select format_type(a.atttypid, a.atttypmod)
                from pg_attribute a
                join pg_class c on c.oid = a.attrelid
                where c.relname = 'knowledge_chunks' and a.attname = 'embedding'
                """, String.class));
        // Context startup also proves ddl-auto=validate accepted the Flyway-created schema.
    }

    @Test
    void hikariConnectionAcquisitionWaitIsExplicitlyBounded() {
        HikariDataSource hikari = assertInstanceOf(HikariDataSource.class, dataSource);
        assertEquals(5_000L, hikari.getConnectionTimeout());
    }

    @Test
    void successfulIngestionStoresOrderedChunksAnd768DimensionalVectors() throws Exception {
        useDeterministicEmbedding();
        KnowledgeDocument document = ingestionService.ingestDocument(textUpload("success-" + UUID.randomUUID() + ".txt", longRunbook()), null);
        documentIds.add(document.getId());

        assertEquals("COMPLETED", document.getStatus());
        List<Integer> indices = jdbc.query("select chunk_index from knowledge_chunks where document_id = ? order by chunk_index",
                (rs, row) -> rs.getInt(1), document.getId());
        assertTrue(indices.size() > 1);
        assertEquals(java.util.stream.IntStream.range(0, indices.size()).boxed().toList(), indices);
        assertEquals(indices.size(), jdbc.queryForObject("select count(*) from knowledge_chunks where document_id = ? and vector_dims(embedding) = 768", Integer.class, document.getId()));
        assertEquals(1, jdbc.queryForObject("select count(*) from knowledge_documents where id = ? and status = 'COMPLETED'", Integer.class, document.getId()));
    }

    @Test
    void postgresConstraintFailureRollsBackDocumentAndEarlierChunkInserts() {
        useDeterministicEmbedding();
        String fileName = "rollback-" + UUID.randomUUID() + ".txt";
        AtomicInteger call = new AtomicInteger();
        doAnswer(invocation -> {
            if (call.incrementAndGet() == 2) {
                Long documentId = invocation.getArgument(0);
                String content = invocation.getArgument(2);
                float[] vector = invocation.getArgument(3);
                jdbc.update("""
                        insert into knowledge_chunks (document_id, chunk_index, content, embedding)
                        values (?, 0, ?, ?::vector)
                        """, documentId, content, Arrays.toString(vector));
                return null;
            }
            return invocation.callRealMethod();
        }).when(chunkRepository).saveChunk(anyLong(), anyInt(), anyString(), any(float[].class));

        assertThrows(DataIntegrityViolationException.class,
                () -> ingestionService.ingestDocument(textUpload(fileName, longRunbook()), null));

        assertEquals(2, call.get());
        assertEquals(0, jdbc.queryForObject("select count(*) from knowledge_documents where file_name = ?", Integer.class, fileName));
        assertEquals(0, jdbc.queryForObject("select count(*) from knowledge_chunks kc join knowledge_documents kd on kd.id = kc.document_id where kd.file_name = ?", Integer.class, fileName));
    }

    @Test
    void deletingDocumentCascadesToPersistedChunks() throws Exception {
        useDeterministicEmbedding();
        KnowledgeDocument document = ingestionService.ingestDocument(textUpload("delete-" + UUID.randomUUID() + ".txt", longRunbook()), null);
        documentIds.add(document.getId());
        assertTrue(jdbc.queryForObject("select count(*) from knowledge_chunks where document_id = ?", Integer.class, document.getId()) > 0);

        ingestionService.deleteDocument(document.getId());
        documentIds.remove(document.getId());

        assertEquals(0, jdbc.queryForObject("select count(*) from knowledge_chunks where document_id = ?", Integer.class, document.getId()));
    }

    @Test
    void searchOrdersByCosineDistanceAndReturnsOneMinusDistanceSimilarity() {
        long documentId = createDocument("COMPLETED", "cosine-order");
        addChunk(documentId, 0, "same direction", vector(1.0f, 0.0f));
        addChunk(documentId, 1, "similar direction", vector(0.8f, 0.6f));
        addChunk(documentId, 2, "opposite direction", vector(-1.0f, 0.0f));

        List<KnowledgeSearchRepository.KnowledgeSearchResult> results =
                searchRepository.search(vector(1.0f, 0.0f), 3);

        List<String> contents = results.stream().filter(result -> result.documentId() == documentId)
                .map(KnowledgeSearchRepository.KnowledgeSearchResult::content).toList();
        assertEquals(List.of("same direction", "similar direction", "opposite direction"), contents);
        var sameDirection = results.stream().filter(result -> result.documentId() == documentId
                && result.content().equals("same direction")).findFirst().orElseThrow();
        var similarDirection = results.stream().filter(result -> result.documentId() == documentId
                && result.content().equals("similar direction")).findFirst().orElseThrow();
        var oppositeDirection = results.stream().filter(result -> result.documentId() == documentId
                && result.content().equals("opposite direction")).findFirst().orElseThrow();
        assertEquals(1.0, sameDirection.similarity(), 1.0e-6);
        assertEquals(0.8, similarDirection.similarity(), 1.0e-6);
        assertEquals(-1.0, oppositeDirection.similarity(), 1.0e-6);
    }

    @Test
    void searchIncludesOnlyCompletedDocuments() {
        long completedId = createDocument("COMPLETED", "completed-search");
        long processingId = createDocument("PROCESSING", "processing-search");
        addChunk(completedId, 0, "completed chunk", vector(1.0f, 0.0f));
        addChunk(processingId, 0, "processing chunk", vector(1.0f, 0.0f));

        List<KnowledgeSearchRepository.KnowledgeSearchResult> results =
                searchRepository.search(vector(1.0f, 0.0f), 10);

        assertTrue(results.stream().anyMatch(result -> result.documentId() == completedId));
        assertFalse(results.stream().anyMatch(result -> result.documentId() == processingId));
    }

    @Test
    void searchLimitAppliesAcrossMultipleChunksFromTheSameDocument() {
        long documentId = createDocument("COMPLETED", "limit-search");
        addChunk(documentId, 0, "best chunk", vector(1.0f, 0.0f));
        addChunk(documentId, 1, "second chunk", vector(0.9f, (float) Math.sqrt(0.19)));
        addChunk(documentId, 2, "third chunk", vector(0.8f, 0.6f));

        List<KnowledgeSearchRepository.KnowledgeSearchResult> results =
                searchRepository.search(vector(1.0f, 0.0f), 2).stream()
                        .filter(result -> result.documentId() == documentId).toList();

        assertEquals(2, results.size());
        assertEquals(List.of("best chunk", "second chunk"),
                results.stream().map(KnowledgeSearchRepository.KnowledgeSearchResult::content).toList());
    }

    @Test
    void equalDistanceResultsAreBothReturnedButTheirRelativeOrderIsUnspecified() {
        long firstId = createDocument("COMPLETED", "tie-search-a");
        long secondId = createDocument("COMPLETED", "tie-search-b");
        addChunk(firstId, 0, "tie first", vector(0.8f, 0.6f));
        addChunk(secondId, 0, "tie second", vector(0.8f, 0.6f));

        List<KnowledgeSearchRepository.KnowledgeSearchResult> results =
                searchRepository.search(vector(1.0f, 0.0f), 100).stream()
                        .filter(result -> result.documentId() == firstId || result.documentId() == secondId)
                        .toList();

        assertEquals(Set.of(firstId, secondId), results.stream()
                .map(KnowledgeSearchRepository.KnowledgeSearchResult::documentId)
                .collect(java.util.stream.Collectors.toSet()));
        assertEquals(results.get(0).similarity(), results.get(1).similarity(), 1.0e-6);
    }

    @Test
    void actuatorHealthIsAuthenticatedAndHealthDetailsAreAdminOnly() throws Exception {
        // Orchestrators must be able to read probe status without credentials.
        // Component details remain hidden from unauthenticated callers.
        mockMvc.perform(get("/actuator/health/liveness"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(header().exists("X-Correlation-ID"));

        mockMvc.perform(get("/actuator/health/liveness")
                        .with(user("engineer@example.test").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist());

        mockMvc.perform(get("/actuator/health/readiness")
                        .with(user("engineer@example.test").roles("ENGINEER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.components").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("11434"))));

        mockMvc.perform(get("/actuator/health/readiness")
                        .with(user("admin@example.test").roles("ADMIN")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.components.ollama").doesNotExist())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("11434"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("llama3.2"))));

        mockMvc.perform(get("/actuator/health/ollama")
                        .with(user("admin@example.test").roles("ADMIN")))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value("DOWN"))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("127.0.0.1"))));
    }

    private long createDocument(String status, String label) {
        String unique = label + "-" + UUID.randomUUID();
        Long id = jdbc.queryForObject("""
                insert into knowledge_documents (title, file_name, content_type, source_type, status)
                values (?, ?, 'text/plain', 'DOCUMENT', ?)
                returning id
                """, Long.class, label, unique + ".txt", status);
        documentIds.add(id);
        return id;
    }

    private void addChunk(long documentId, int index, String content, float[] vector) {
        jdbc.update("""
                insert into knowledge_chunks (document_id, chunk_index, content, embedding)
                values (?, ?, ?, ?::vector)
                """, documentId, index, content, Arrays.toString(vector));
    }

    private static float[] vector(float first, float second) {
        float[] vector = new float[768];
        vector[0] = first;
        vector[1] = second;
        return vector;
    }

    private void useDeterministicEmbedding() {
        float[] vector = new float[768];
        vector[0] = 1.0f;
        doAnswer(invocation -> {
            assertFalse(TransactionSynchronizationManager.isActualTransactionActive(),
                    "embedding calls must run outside a database transaction");
            return vector;
        }).when(embeddingService).generateEmbedding(anyString());
    }

    private static MockMultipartFile textUpload(String name, String content) {
        return new MockMultipartFile("file", name, "text/plain", content.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static String longRunbook() {
        List<String> lines = new ArrayList<>();
        for (int i = 0; i < 120; i++) lines.add("Step " + i + ": restart the service and verify the health check succeeds.");
        return String.join("\n", lines);
    }
}
