import { getAuthToken } from "./authStorage";

const API_BASE_URL = `${import.meta.env.VITE_API_BASE_URL || ""}/api/knowledge`;

function getAuthHeaders(): HeadersInit {
  const token = getAuthToken();

  if (!token) {
    throw new Error("Please log in to use the AI Assistant.");
  }

  return {
    Authorization: `Bearer ${token}`,
  };
}

async function readJsonResponse<T>(
  response: Response,
  fallbackMessage: string,
): Promise<T> {
  const body = await response.text();

  let data: unknown = null;
  if (body) {
    try {
      data = JSON.parse(body);
    } catch {
      if (!response.ok) {
        throw new Error(body || `${fallbackMessage} (HTTP ${response.status}).`);
      }
      throw new Error(`The server returned an invalid response (HTTP ${response.status}).`);
    }
  }

  if (!response.ok) {
    const errorMessage =
      typeof data === "object" && data !== null && "error" in data &&
      typeof data.error === "string"
        ? data.error
        : body || `${fallbackMessage} (HTTP ${response.status}).`;
    throw new Error(errorMessage);
  }

  if (data === null) {
    throw new Error(`The server returned an empty response (HTTP ${response.status}).`);
  }

  return data as T;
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

export async function askKnowledgeQuestion(
  question: string
): Promise<KnowledgeAnswer> {
  const response = await fetch(`${API_BASE_URL}/ask`, {
    method: "POST",
    headers: {
      ...getAuthHeaders(),
      "Content-Type": "application/json",
    },
    body: JSON.stringify({ question }),
  });

  return readJsonResponse<KnowledgeAnswer>(
    response,
    "Unable to get an AI answer.",
  );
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

  const data = await readJsonResponse<{ results: KnowledgeSearchResult[] }>(
    response,
    "Knowledge search failed.",
  );

  return data.results;
}

export async function uploadKnowledgeDocument(
  file: File
): Promise<{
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

  return readJsonResponse<{
    documentId: number;
    title: string;
    status: string;
    message: string;
  }>(response, "Document upload failed.");
}
