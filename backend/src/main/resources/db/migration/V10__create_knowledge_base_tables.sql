
CREATE TABLE knowledge_documents (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(100),
    source_type VARCHAR(50) NOT NULL DEFAULT 'DOCUMENT',
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSING',
    uploaded_by BIGINT REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE knowledge_chunks (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT REFERENCES knowledge_documents(id) ON DELETE CASCADE,
    chunk_index INTEGER NOT NULL,
    content TEXT NOT NULL,
    embedding vector(768) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_document_chunk UNIQUE (document_id, chunk_index)
);

CREATE INDEX idx_knowledge_documents_created_at
ON knowledge_documents(created_at);

CREATE INDEX idx_knowledge_chunks_document_id
ON knowledge_chunks(document_id);
