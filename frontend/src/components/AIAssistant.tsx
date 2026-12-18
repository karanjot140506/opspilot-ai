import { useEffect, useRef, useState } from "react";
import ReactMarkdown from "react-markdown";
import {
  askKnowledgeQuestion,
  uploadKnowledgeDocument,
} from "../api/knowledge";
import {
  getKnowledgeDocuments,
  deleteKnowledgeDocument,
  type KnowledgeDocument,
} from "../api/incidents";

interface Message {
  id: number;
  role: "user" | "assistant";
  content: string;
  sources?: string[];
}

const suggestions = [
  "How can I troubleshoot HTTP 500 errors?",
  "What should I check when a payment fails?",
  "How can I investigate database connection issues?",
];

interface AIAssistantProps {
  theme: "light" | "dark";
  userRole: string;
  onToggleTheme: () => void;
  onBack: () => void;
}

export default function AIAssistant({
  theme,
  userRole,
  onToggleTheme,
  onBack,
}: AIAssistantProps) {
  const [messages, setMessages] = useState<Message[]>([]);
  const [question, setQuestion] = useState("");
  const [loading, setLoading] = useState(false);
  const [uploading, setUploading] = useState(false);
  const [error, setError] = useState("");

  const [documents, setDocuments] = useState<KnowledgeDocument[]>([]);
  const [documentsLoading, setDocumentsLoading] = useState(false);
  const [deletingDocumentId, setDeletingDocumentId] = useState<number | null>(
    null,
  );

  const fileInputRef = useRef<HTMLInputElement>(null);

  async function loadDocuments() {
    setDocumentsLoading(true);

    try {
      const result = await getKnowledgeDocuments();
      setDocuments(result);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to load knowledge documents.",
      );
    } finally {
      setDocumentsLoading(false);
    }
  }

  useEffect(() => {
    void loadDocuments();
  }, []);

  async function handleAsk(value?: string) {
    const currentQuestion = (value ?? question).trim();

    if (!currentQuestion || loading) return;

    const userMessage: Message = {
      id: Date.now(),
      role: "user",
      content: currentQuestion,
    };

    setMessages((previous) => [...previous, userMessage]);
    setQuestion("");
    setError("");
    setLoading(true);

    try {
      const response = await askKnowledgeQuestion(currentQuestion);

      const sources = [
        ...new Set(
          Array.from(
            response.answer.matchAll(
              /(?:Source:\s*|source document[:\s]+)([^,\n.)]+)/gi,
            ),
            (match) => match[1].trim(),
          ),
        ),
      ];

      setMessages((previous) => [
        ...previous,
        {
          id: Date.now() + 1,
          role: "assistant",
          content: response.answer,
          sources,
        },
      ]);
    } catch (err) {
      setError(
        err instanceof Error ? err.message : "Unable to contact OpsPilot AI.",
      );
    } finally {
      setLoading(false);
    }
  }

  async function handleUpload(event: React.ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];

    if (!file) return;

    const extension = file.name.split(".").pop()?.toLowerCase();

    if (!["pdf", "txt"].includes(extension ?? "")) {
      setError("Only PDF and TXT files are supported.");
      event.target.value = "";
      return;
    }

    if (file.size > 10 * 1024 * 1024) {
      setError("File size must be 10 MB or smaller.");
      event.target.value = "";
      return;
    }

    setUploading(true);
    setError("");

    try {
      const result = await uploadKnowledgeDocument(file);

      setMessages((previous) => [
        ...previous,
        {
          id: Date.now(),
          role: "assistant",
          content: `Successfully processed "${result.title}". Document ID: ${result.documentId}. You can now ask questions about its contents.`,
        },
      ]);

      await loadDocuments();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Document upload failed.");
    } finally {
      setUploading(false);
      event.target.value = "";
    }
  }

  async function handleDeleteDocument(document: KnowledgeDocument) {
    const confirmed = window.confirm(
      `Are you sure you want to delete "${document.title}"? Its associated knowledge chunks and embeddings will also be deleted.`,
    );

    if (!confirmed) return;

    setDeletingDocumentId(document.id);
    setError("");

    try {
      await deleteKnowledgeDocument(document.id);

      setDocuments((previous) =>
        previous.filter((item) => item.id !== document.id),
      );

      setMessages((previous) => [
        ...previous,
        {
          id: Date.now(),
          role: "assistant",
          content: `Knowledge document "${document.title}" was deleted successfully.`,
        },
      ]);
    } catch (err) {
      setError(
        err instanceof Error
          ? err.message
          : "Unable to delete knowledge document.",
      );
    } finally {
      setDeletingDocumentId(null);
    }
  }

  return (
    <div className="dashboard-shell">
      <aside className="dashboard-sidebar">
        <div className="sidebar-brand">
          <div className="sidebar-brand-icon">O</div>
          <div>
            <h2>OpsPilot AI</h2>
            <span>OPERATIONS PLATFORM</span>
          </div>
        </div>

        <p className="sidebar-label">WORKSPACE</p>

        <nav className="sidebar-nav">
          <button type="button" onClick={onBack}>
            <span>▦</span> Dashboard
          </button>

          <button type="button" className="active">
            <span>✦</span> AI Assistant
          </button>
        </nav>
        <button
          type="button"
          className="sidebar-theme-toggle"
          onClick={onToggleTheme}
          aria-label={`Switch to ${theme === "light" ? "dark" : "light"} mode`}
        >
          <span className="sidebar-theme-icon" aria-hidden="true">
            {theme === "light" ? "☾" : "☼"}
          </span>
          <span>{theme === "light" ? "Dark theme" : "Light theme"}</span>
        </button>
        <div className="sidebar-footer">
          <div className="sidebar-user">
            <strong>OpsPilot Workspace</strong>
            AI INTELLIGENCE
          </div>

          <button
            type="button"
            className="sidebar-logout"
            onClick={() => window.location.reload()}
          >
            ↩ Back to Dashboard
          </button>
        </div>
      </aside>

      <main className="dashboard dashboard-main">
        <div className="ai-assistant">
          <header className="ai-header">
            <div>
              <span className="ai-eyebrow">OPSPILOT INTELLIGENCE</span>
              <h1>AI Knowledge Assistant</h1>
              <p>
                Ask questions, investigate incidents, and explore your
                operational knowledge.
              </p>
            </div>

            <div className="ai-status">
              <span className="ai-status-dot" />
              AI Assistant
            </div>
          </header>

          <div className="ai-workspace">
            <aside className="ai-sidebar">
              <div className="ai-sidebar-title">KNOWLEDGE BASE</div>

              {(userRole === "ADMIN" || userRole === "MANAGER") && <div className="ai-upload-card">
                <div className="ai-upload-icon">↑</div>
                <h3>Upload knowledge</h3>
                <p>Add troubleshooting documents to your AI knowledge base.</p>

                <button
                  className="ai-upload-button"
                  onClick={() => fileInputRef.current?.click()}
                  disabled={uploading}
                >
                  {uploading ? "Processing..." : "Upload document"}
                </button>

                <input
                  ref={fileInputRef}
                  type="file"
                  accept=".pdf,.txt"
                  hidden
                  onChange={handleUpload}
                />

                <span className="ai-file-hint">PDF or TXT · Maximum 10 MB</span>
              </div>}

              <div className="ai-documents-section">
                <div className="ai-documents-heading">
                  <h3>Uploaded Documents</h3>
                  <button
                    type="button"
                    onClick={() => void loadDocuments()}
                    disabled={documentsLoading}
                    className="ai-refresh-button"
                  >
                    {documentsLoading ? "Loading..." : "Refresh"}
                  </button>
                </div>

                {documentsLoading && documents.length === 0 ? (
                  <p className="ai-documents-empty">Loading documents...</p>
                ) : documents.length === 0 ? (
                  <p className="ai-documents-empty">
                    No documents uploaded yet.
                  </p>
                ) : (
                  <div className="ai-document-list">
                    {documents.map((document) => (
                      <div className="ai-document-item" key={document.id}>
                        <div className="ai-document-info">
                          <span className="ai-document-icon">📄</span>

                          <div className="ai-document-details">
                            <strong title={document.title}>
                              {document.title}
                            </strong>

                            <span className="ai-document-status">
                              {document.status}
                            </span>

                            <span className="ai-document-date">
                              {new Date(
                                document.createdAt,
                              ).toLocaleDateString()}
                            </span>
                          </div>
                        </div>

                        {userRole === "ADMIN" && <button
                          type="button"
                          className="ai-delete-document-button"
                          onClick={() => void handleDeleteDocument(document)}
                          disabled={
                            deletingDocumentId === document.id ||
                            document.status === "PROCESSING"
                          }
                          title="Delete document"
                        >
                          {deletingDocumentId === document.id
                            ? "Deleting..."
                            : "Delete"}
                        </button>}
                      </div>
                    ))}
                  </div>
                )}
              </div>

              <div className="ai-sidebar-note">
                <span>✦</span>
                <p>
                  OpsPilot uses semantic search and AI to find relevant
                  information from your uploaded documents.
                </p>
              </div>
            </aside>

            <section className="ai-chat">
              <div className="ai-chat-heading">
                <div>
                  <h2>OpsPilot AI</h2>
                  <span>Knowledge-grounded responses</span>
                </div>

                <button
                  className="ai-clear-button"
                  onClick={() => {
                    setMessages([]);
                    setError("");
                  }}
                  disabled={loading}
                >
                  New chat
                </button>
              </div>

              <div className="ai-messages">
                {messages.length === 0 ? (
                  <div className="ai-welcome">
                    <div className="ai-welcome-icon">✦</div>
                    <span className="ai-eyebrow">YOUR OPERATIONS COPILOT</span>
                    <h2>What can I help you solve?</h2>
                    <p>Ask about troubleshooting, system failures, and operational procedures using your knowledge base.</p>
                    <div className="ai-advisory-note"><strong>AI-generated guidance</strong><span>Review recommendations against verified company procedures before taking action.</span></div>

                    <div className="ai-suggestions">
                      {suggestions.map((suggestion) => (
                        <button
                          key={suggestion}
                          onClick={() => handleAsk(suggestion)}
                          disabled={loading}
                        >
                          <span>↗</span>
                          {suggestion}
                        </button>
                      ))}
                    </div>
                  </div>
                ) : (
                  messages.map((message) => (
                    <div
                      key={message.id}
                      className={`ai-message ${message.role}`}
                    >
                      <div className="ai-avatar">
                        {message.role === "assistant" ? "✦" : "Y"}
                      </div>

                      <div className="ai-message-content">
                        <span className="ai-message-role">
                          {message.role === "assistant" ? "OPSPILOT AI" : "YOU"}
                        </span>

                        <div className="ai-markdown"><ReactMarkdown>{message.content}</ReactMarkdown></div>

                        {message.sources && message.sources.length > 0 && (
                          <div className="ai-sources">
                            <strong>Referenced sources</strong>
                            {message.sources.map((source) => (
                              <span key={source}>📄 {source}</span>
                            ))}
                          </div>
                        )}
                      </div>
                    </div>
                  ))
                )}

                {loading && (
                  <div className="ai-thinking">
                    <span />
                    <span />
                    <span />
                    <p>Searching knowledge and generating an answer...</p>
                  </div>
                )}
              </div>

              {error && <div className="ai-error">{error}</div>}

              <form
                className="ai-input-area"
                onSubmit={(event) => {
                  event.preventDefault();
                  handleAsk();
                }}
              >
                <textarea
                  value={question}
                  onChange={(event) => setQuestion(event.target.value)}
                  placeholder="Ask OpsPilot anything about your operational knowledge..."
                  rows={2}
                  disabled={loading}
                  onKeyDown={(event) => {
                    if (event.key === "Enter" && !event.shiftKey) {
                      event.preventDefault();
                      handleAsk();
                    }
                  }}
                />

                <div className="ai-input-footer">
                  <span>AI checks your OpsPilot knowledge base first. If no relevant document is found, the answer is labeled as general AI guidance.</span>

                  <button type="submit" disabled={!question.trim() || loading}>
                    {loading ? "Thinking..." : "Ask AI ↗"}
                  </button>
                </div>
              </form>
            </section>
          </div>
        </div>
      </main>
    </div>
  );
}
