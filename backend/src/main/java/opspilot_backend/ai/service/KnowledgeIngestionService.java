
package opspilot_backend.ai.service;

import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.ai.repository.KnowledgeDocumentRepository;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
public class KnowledgeIngestionService {

    private final DocumentExtractionService extractionService;
    private final TextChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final KnowledgeDocumentRepository documentRepository;
    private final KnowledgeDocumentPersistenceService persistenceService;

    public KnowledgeIngestionService(
            DocumentExtractionService extractionService,
            TextChunkingService chunkingService,
            EmbeddingService embeddingService,
            KnowledgeDocumentRepository documentRepository,
            KnowledgeDocumentPersistenceService persistenceService) {

        this.extractionService = extractionService;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.documentRepository = documentRepository;
        this.persistenceService = persistenceService;
    }

    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public KnowledgeDocument ingestDocument(
            MultipartFile file,
            Long uploadedBy) throws IOException {

        String extractedText = extractionService.extractText(file);

        List<String> chunks =
                chunkingService.splitIntoChunks(extractedText);

        List<float[]> embeddings = new java.util.ArrayList<>(chunks.size());
        for (int i = 0; i < chunks.size(); i++) {
            embeddings.add(embeddingService.generateEmbedding(chunks.get(i)));
        }

        return persistenceService.persistCompletedDocument(
                file.getOriginalFilename(),
                file.getContentType(),
                uploadedBy,
                chunks,
                embeddings);
    }

    // Get all uploaded documents
    @Transactional(readOnly = true)
    public List<KnowledgeDocument> getAllDocuments() {

        return documentRepository.findAll(
                Sort.by(Sort.Direction.DESC, "createdAt")
        );
    }

    // Delete a document and its associated chunks
    @Transactional
    public void deleteDocument(Long documentId) {

        KnowledgeDocument document = documentRepository
                .findById(documentId)
                .orElseThrow(() ->
                        new IllegalArgumentException(
                                "Knowledge document not found: " + documentId
                        )
                );

        documentRepository.delete(document);
    }
}
