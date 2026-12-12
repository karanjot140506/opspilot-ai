package opspilot_backend.ai.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.ai.repository.KnowledgeChunkRepository;
import opspilot_backend.ai.repository.KnowledgeDocumentRepository;

@Service
public class KnowledgeDocumentPersistenceService {
    private final KnowledgeDocumentRepository documentRepository;
    private final KnowledgeChunkRepository chunkRepository;

    public KnowledgeDocumentPersistenceService(
            KnowledgeDocumentRepository documentRepository,
            KnowledgeChunkRepository chunkRepository) {
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
    }

    @Transactional
    public KnowledgeDocument persistCompletedDocument(
            String fileName,
            String contentType,
            Long uploadedBy,
            List<String> chunks,
            List<float[]> embeddings) {
        if (chunks.size() != embeddings.size()) {
            throw new IllegalArgumentException("Each document chunk must have exactly one embedding");
        }

        KnowledgeDocument document = new KnowledgeDocument();
        document.setTitle(fileName);
        document.setFileName(fileName);
        document.setContentType(contentType);
        document.setSourceType("DOCUMENT");
        document.setStatus("COMPLETED");
        document.setUploadedBy(uploadedBy);
        document = documentRepository.saveAndFlush(document);

        for (int index = 0; index < chunks.size(); index++) {
            chunkRepository.saveChunk(document.getId(), index, chunks.get(index), embeddings.get(index));
        }
        return document;
    }
}
