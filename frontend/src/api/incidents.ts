
import { getAuthToken } from "./authStorage";

export interface Incident {
  id: number;
  title: string;
  description: string;
  severity: string;
  status: string;
  priority: string;
  serviceName: string;
  createdAt: string;
  updatedAt: string;
  assignedToId: number | null;
  slaStatus: string;
  escalationLevel: number;
  responseDueAt: string | null;
  resolutionDueAt: string | null;
  firstResponseAt: string | null;
  resolvedAt: string | null;
}

export interface CreateIncidentRequest {
  title: string;
  description: string;
  severity: string;
  serviceName: string;
  priority: string;
}

const API_BASE_URL = "http://localhost:8080/api/incidents";
const BASE_URL = "http://localhost:8080";

function authHeaders(): HeadersInit {
  const token = getAuthToken();

  return {
    "Content-Type": "application/json",
    ...(token ? { Authorization: `Bearer ${token}` } : {}),
  };
}

export async function getIncidents(): Promise<Incident[]> {
  const response = await fetch(API_BASE_URL, {
    headers: authHeaders(),
  });

  if (!response.ok) {
    throw new Error(`Failed to fetch incidents: ${response.status}`);
  }

  return response.json() as Promise<Incident[]>;
}

export async function createIncident(
  incident: CreateIncidentRequest,
): Promise<Incident> {
  const response = await fetch(API_BASE_URL, {
    method: "POST",
    headers: authHeaders(),
    body: JSON.stringify(incident),
  });

  if (!response.ok) {
    const message = await response.text();
    throw new Error(message || `Failed to create incident: ${response.status}`);
  }

  return response.json() as Promise<Incident>;
}

export async function updateIncidentStatus(
  id: number,
  status: string,
): Promise<Incident> {
  const response = await fetch(`${API_BASE_URL}/${id}/status`, {
    method: "PATCH",
    headers: authHeaders(),
    body: JSON.stringify({ status }),
  });

  if (!response.ok) {
    const message = await response.text();
    throw new Error(
      message || `Failed to update incident status: ${response.status}`,
    );
  }

  return response.json() as Promise<Incident>;
}

export interface IncidentActivity {
  id: number;
  incidentId: number;
  action: string;
  description: string;
  oldValue: string | null;
  newValue: string | null;
  assignedToId: number | null;
  createdAt: string;
}

export async function getIncidentActivities(
  incidentId: number,
): Promise<IncidentActivity[]> {
  const response = await fetch(
    `${BASE_URL}/api/incidents/${incidentId}/activities`,
    {
      headers: authHeaders(),
    },
  );

  if (!response.ok) {
    throw new Error("Failed to fetch incident activities");
  }

  return response.json();
}

export interface TeamMember {
  id: number;
  name: string;
  email: string;
  role: string;
  createdAt: string;
}

export async function getTeamMembers(): Promise<TeamMember[]> {
  const response = await fetch(`${BASE_URL}/api/team-members`, {
    headers: authHeaders(),
  });

  if (!response.ok) {
    throw new Error("Failed to fetch team members");
  }

  return response.json();
}

export async function assignIncident(
  incidentId: number,
  teamMemberId: number,
): Promise<Incident> {
  const response = await fetch(
    `${BASE_URL}/api/incidents/${incidentId}/assign`,
    {
      method: "PATCH",
      headers: authHeaders(),
      body: JSON.stringify({ teamMemberId }),
    },
  );

  if (!response.ok) {
    throw new Error("Failed to assign incident");
  }

  return response.json();
}

export interface AssigneeRecommendation {
  recommendation: string;
}

export async function recommendIncidentAssignee(
  incident: Incident,
): Promise<string> {
  const response = await fetch(
    `${BASE_URL}/api/ai/recommend-assignee`,
    {
      method: "POST",
      headers: authHeaders(),
      body: JSON.stringify({
        title: incident.title,
        description: incident.description,
        severity: incident.severity,
        serviceName: incident.serviceName,
      }),
    },
  );

  if (!response.ok) {
    const message = await response.text();
    throw new Error(message || "Failed to get AI recommendation");
  }

  return response.text();
}

export interface Notification {
  id: number;
  incidentId: number | null;
  incidentTitle: string | null;
  recipientTeamMemberId: number | null;
  type: string;
  title: string;
  message: string;
  read: boolean;
  createdAt: string;
}

const NOTIFICATIONS_API_URL = `${BASE_URL}/api/notifications`;

export async function getNotifications(
  recipientId: number,
): Promise<Notification[]> {
  const response = await fetch(
    `${NOTIFICATIONS_API_URL}?recipientId=${recipientId}`,
    {
      headers: authHeaders(),
    },
  );

  if (!response.ok) {
    throw new Error("Failed to fetch notifications");
  }

  return response.json();
}

export async function getUnreadNotificationCount(
  recipientId: number,
): Promise<number> {
  const response = await fetch(
    `${NOTIFICATIONS_API_URL}/unread/count?recipientId=${recipientId}`,
    {
      headers: authHeaders(),
    },
  );

  if (!response.ok) {
    throw new Error("Failed to fetch unread notification count");
  }

  return response.json();
}

export async function markNotificationAsRead(
  notificationId: number,
): Promise<void> {
  const response = await fetch(
    `${NOTIFICATIONS_API_URL}/${notificationId}/read`,
    {
      method: "PATCH",
      headers: authHeaders(),
    },
  );

  if (!response.ok) {
    throw new Error("Failed to mark notification as read");
  }
}

export async function markAllNotificationsAsRead(
  recipientId: number,
): Promise<void> {
  const response = await fetch(
    `${NOTIFICATIONS_API_URL}/read-all?recipientId=${recipientId}`,
    {
      method: "PATCH",
      headers: authHeaders(),
    },
  );

  if (!response.ok) {
    throw new Error("Failed to mark all notifications as read");
  }
}


export interface IncidentComment {
  id: number;
  incidentId: number;
  userId: number;
  authorName: string;
  content: string;
  createdAt: string;
}

const COMMENTS_API_URL = `${BASE_URL}/api/incidents`;

export async function getIncidentComments(
  incidentId: number,
): Promise<IncidentComment[]> {
  const response = await fetch(
    `${COMMENTS_API_URL}/${incidentId}/comments`,
    {
      headers: authHeaders(),
    },
  );

  if (!response.ok) {
    throw new Error("Failed to fetch incident comments");
  }

  return response.json();
}

export async function addIncidentComment(
  incidentId: number,
  content: string,
): Promise<IncidentComment> {
  const response = await fetch(
    `${COMMENTS_API_URL}/${incidentId}/comments`,
    {
      method: "POST",
      headers: authHeaders(),
      body: JSON.stringify({ content }),
    },
  );

  if (!response.ok) {
    const message = await response.text();
    throw new Error(message || "Failed to add incident comment");
  }

  return response.json();
}



// =====================================
// Knowledge Document Management
// =====================================

export interface KnowledgeDocument {
  id: number;
  title: string;
  fileName: string;
  contentType: string | null;
  sourceType: string;
  status: string;
  uploadedBy: number | null;
  createdAt: string;
}

const KNOWLEDGE_API_URL = `${BASE_URL}/api/knowledge/documents`;

export async function getKnowledgeDocuments(): Promise<KnowledgeDocument[]> {
  const response = await fetch(KNOWLEDGE_API_URL, {
    headers: authHeaders(),
  });

  if (!response.ok) {
    throw new Error("Failed to fetch knowledge documents");
  }

  return response.json();
}

export async function deleteKnowledgeDocument(
  documentId: number,
): Promise<void> {
  const response = await fetch(
    `${KNOWLEDGE_API_URL}/${documentId}`,
    {
      method: "DELETE",
      headers: authHeaders(),
    },
  );

  if (!response.ok) {
    const message = await response.text();
    throw new Error(message || "Failed to delete knowledge document");
  }
}

