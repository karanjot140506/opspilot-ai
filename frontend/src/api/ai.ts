import { getAuthToken } from "./authStorage";

const API_BASE_URL = `${import.meta.env.VITE_API_BASE_URL || ""}/api/ai`;

export async function resolveIncident(
  incidentId: number
): Promise<string> {
  const token = getAuthToken();

  if (!token) {
    throw new Error("Please log in to use AI Incident Resolution.");
  }

  const response = await fetch(
    `${API_BASE_URL}/resolve/${incidentId}`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${token}`,
      },
    }
  );

  const report = await response.text();

  if (!response.ok) {
    throw new Error(report || `Unable to generate incident resolution (HTTP ${response.status}).`);
  }

  return report;
}
