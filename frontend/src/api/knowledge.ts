
import { getAuthToken } from "./authStorage";

const API_BASE_URL = "http://localhost:8080/api/knowledge";

function getAuthHeaders(): HeadersInit {
  const token = getAuthToken();

  if (!token) {
    throw new Error("Please log in to use the AI Assistant.");
  }

  return {
    Authorization: `Bearer ${token}`,
  };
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

  const data = await response.json();

  if (!response.ok) {
    throw new Error(data.error || "Unable to get an AI answer.");
  }

  return data;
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

  const data = await response.json();

  if (!response.ok) {
    throw new Error(data.error || "Knowledge search failed.");
  }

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

  const data = await response.json();

  if (!response.ok) {
    throw new Error(data.error || "Document upload failed.");
  }

  return data;
}
