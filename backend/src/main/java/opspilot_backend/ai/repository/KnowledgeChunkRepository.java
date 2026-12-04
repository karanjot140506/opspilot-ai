
package opspilot_backend.ai.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Arrays;

@Repository
public class KnowledgeChunkRepository {

    private final JdbcTemplate jdbcTemplate;

    public KnowledgeChunkRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void saveChunk(
            Long documentId,
            int chunkIndex,
            String content,
            float[] embedding) {

        String vector = Arrays.toString(embedding);

        String sql = """
                INSERT INTO knowledge_chunks
                (document_id, chunk_index, content, embedding)
                VALUES (?, ?, ?, ?::vector)
                """;

        jdbcTemplate.update(
                sql,
                documentId,
                chunkIndex,
                content,
                vector
        );
    }
}

