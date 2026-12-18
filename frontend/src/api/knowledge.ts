import { getAuthToken } from "./authStorage";

const API_ORIGIN = import.meta.env.VITE_API_BASE_URL || "";
const API_BASE_URL = `${API_ORIGIN}/api/knowledge`;

function getAuthHeaders(): HeadersInit {
  const token = getAuthToken();

  if (!token) {
    throw new Error("Please log in to use the AI Assistant.");
  }

  return { Authorization: `Bearer ${token}` };
}

async function readJsonResponse<T>(response: Response, fallbackMessage: string): Promise<T> {
  const body = await response.text();

  if (!response.ok) {
    let message = body || `${fallbackMessage} (HTTP ${response.status})`;
    if (body) {
      try {
        const parsed = JSON.parse(body) as { error?: string; message?: string };
        message = parsed.error || parsed.message || body;
      } catch {
        // The server may return plain text or an HTML error page.
      }
    }
    throw new Error(message);
  }

  if (!body.trim()) {
    throw new Error("The AI service returned an empty response. Please try again. If this continues, check the backend AI service logs.");
  }

  try {
    return JSON.parse(body) as T;
  } catch {
    throw new Error("The AI service returned an invalid response instead of JSON. Please retry; if it continues, check the backend AI service logs.");
  }
}

export interface KnowledgeAnswer {
  question: string;
  answer: string;
}

export interface KnowledgeSearchResult {
  chunkId: number;
  documentId: number;
  documentTitle: string;
  chunkIndex: number;
  content: string;
  similarity: number;
}

export async function askKnowledgeQuestion(question: string): Promise<KnowledgeAnswer> {
  const response = await fetch(`${API_BASE_URL}/ask`, {
    method: "POST",
    headers: {
      ...getAuthHeaders(),
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ question }),
  });

  return readJsonResponse<KnowledgeAnswer>(response, "Unable to get an AI answer.");
}

export async function searchKnowledge(
  question: string,
  limit = 5
): Promise<KnowledgeSearchResult[]> {
  const response = await fetch(`${API_BASE_URL}/search`, {
    method: "POST",
    headers: {
      ...getAuthHeaders(),
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ question, limit }),
  });

  const data = await readJsonResponse<{ results?: KnowledgeSearchResult[] }>(
    response,
    "Knowledge search failed."
  );

  return Array.isArray(data.results) ? data.results : [];
}

export async function uploadKnowledgeDocument(file: File): Promise<{
  documentId: number;
  title: string;
  status: string;
  message: string;
}> {
  const formData = new FormData();
  formData.append("file", file);

  const response = await fetch(`${API_BASE_URL}/documents`, {
    method: "POST",
    headers: getAuthHeaders(),
    body: formData,
  });

  return readJsonResponse(response, "Document upload failed.");
}
