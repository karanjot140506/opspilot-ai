
package opspilot_backend.ai.repository;

import opspilot_backend.ai.entity.KnowledgeDocument;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface KnowledgeDocumentRepository
        extends JpaRepository<KnowledgeDocument, Long> {
}
