
package opspilot_backend.ai.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;

@Repository
public class KnowledgeSearchRepository {

    private final JdbcTemplate jdbcTemplate;

    public KnowledgeSearchRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public List<KnowledgeSearchResult> search(
            float[] embedding,
            int limit) {

        String vector = Arrays.toString(embedding);

        String sql = """
                SELECT
                    kc.id AS chunk_id,
                    kc.document_id,
                    kd.title AS document_title,
                    kc.chunk_index,
                    kc.content,
                    1 - (kc.embedding <=> ?::vector) AS similarity
                FROM knowledge_chunks kc
                JOIN knowledge_documents kd
                    ON kd.id = kc.document_id
                WHERE kd.status = 'COMPLETED'
                ORDER BY kc.embedding <=> ?::vector
                LIMIT ?
                """;

        return jdbcTemplate.query(
                sql,
                (rs, rowNum) -> new KnowledgeSearchResult(
                        rs.getLong("chunk_id"),
                        rs.getLong("document_id"),
                        rs.getString("document_title"),
                        rs.getInt("chunk_index"),
                        rs.getString("content"),
                        rs.getDouble("similarity")
                ),
                vector,
                vector,
                limit
        );
    }

    public record KnowledgeSearchResult(
            Long chunkId,
            Long documentId,
            String documentTitle,
            Integer chunkIndex,
            String content,
            Double similarity
    ) {}
}
