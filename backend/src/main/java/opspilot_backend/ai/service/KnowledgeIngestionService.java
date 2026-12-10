
package opspilot_backend.ai.service;

import opspilot_backend.ai.entity.KnowledgeDocument;
import opspilot_backend.ai.repository.KnowledgeDocumentRepository;
import opspilot_backend.ai.repository.KnowledgeChunkRepository;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

@Service
public class KnowledgeIngestionService {

    private final DocumentExtractionService extractionService;
    private final TextChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final KnowledgeDocumentRepository documentRepository;
    private final KnowledgeChunkRepository chunkRepository;

    public KnowledgeIngestionService(
            DocumentExtractionService extractionService,
            TextChunkingService chunkingService,
            EmbeddingService embeddingService,
            KnowledgeDocumentRepository documentRepository,
            KnowledgeChunkRepository chunkRepository) {

        this.extractionService = extractionService;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.documentRepository = documentRepository;
        this.chunkRepository = chunkRepository;
    }

    @Transactional
    public KnowledgeDocument ingestDocument(
            MultipartFile file,
            Long uploadedBy) throws IOException {

        String extractedText = extractionService.extractText(file);

        List<String> chunks =
                chunkingService.splitIntoChunks(extractedText);

        KnowledgeDocument document = new KnowledgeDocument();

        document.setTitle(file.getOriginalFilename());
        document.setFileName(file.getOriginalFilename());
        document.setContentType(file.getContentType());
        document.setSourceType("DOCUMENT");
        document.setStatus("PROCESSING");
        document.setUploadedBy(uploadedBy);

        document = documentRepository.save(document);

        for (int i = 0; i < chunks.size(); i++) {

            float[] embedding =
                    embeddingService.generateEmbedding(chunks.get(i));

            chunkRepository.saveChunk(
                    document.getId(),
                    i,
                    chunks.get(i),
                    embedding
            );
        }

        document.setStatus("COMPLETED");

        return documentRepository.save(document);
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
