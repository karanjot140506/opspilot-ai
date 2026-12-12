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

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.ai.repository.KnowledgeDocumentRepository;
import opspilot_backend.ai.repository.KnowledgeChunkRepository;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.dao.DataIntegrityViolationException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest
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
    }

    @Autowired private Flyway flyway;
    @Autowired private DataSource dataSource;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private KnowledgeIngestionService ingestionService;
    @Autowired private KnowledgeDocumentRepository documents;
    @MockitoBean private EmbeddingService embeddingService;
    @MockitoSpyBean private KnowledgeChunkRepository chunkRepository;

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
