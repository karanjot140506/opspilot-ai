import { getAuthToken } from "./authStorage";

const API_ORIGIN = import.meta.env.VITE_API_BASE_URL || "";
const API_BASE_URL = `${API_ORIGIN}/api/ai`;

export async function resolveIncident(incidentId: number): Promise<string> {
  const token = getAuthToken();

  if (!token) {
    throw new Error("Please log in to use AI Incident Resolution.");
  }

  const response = await fetch(`${API_BASE_URL}/resolve/${incidentId}`, {
    method: "POST",
    headers: {
      Authorization: `Bearer ${token}`,
    },
  });

  const report = await response.text();

  if (!response.ok) {
    throw new Error(report || `AI incident resolution failed (HTTP ${response.status}).`);
  }

  if (!report.trim()) {
    throw new Error("The AI service returned an empty resolution. Please try again; if this continues, check the backend AI service logs.");
  }

  return report;
}
