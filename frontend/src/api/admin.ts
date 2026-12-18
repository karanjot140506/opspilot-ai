
const API_BASE_URL = `${import.meta.env.VITE_API_BASE_URL || ""}/api/admin/users`;

export interface AdminUser {
  id: number;
  fullName: string;
  email: string;
  role: string;
  enabled: boolean;
  createdAt: string;
}

function getHeaders(): HeadersInit {
  const token = sessionStorage.getItem("opspilot_token");

  return {
    "Content-Type": "application/json",
    Authorization: `Bearer ${token}`,
  };
}

async function handleResponse<T>(response: Response): Promise<T> {
  if (!response.ok) {
    const message = await response.text();
    throw new Error(message || `Request failed: ${response.status}`);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  return response.json();
}

export async function getAllUsers(): Promise<AdminUser[]> {
  const response = await fetch(API_BASE_URL, {
    method: "GET",
    headers: getHeaders(),
  });

  return handleResponse<AdminUser[]>(response);
}

export async function updateUserRole(
  userId: number,
  role: string
): Promise<AdminUser> {
  const response = await fetch(`${API_BASE_URL}/${userId}/role`, {
    method: "PATCH",
    headers: getHeaders(),
    body: JSON.stringify({ role }),
  });

  return handleResponse<AdminUser>(response);
}

export async function updateUserStatus(
  userId: number,
  enabled: boolean
): Promise<AdminUser> {
  const response = await fetch(`${API_BASE_URL}/${userId}/status`, {
    method: "PATCH",
    headers: getHeaders(),
    body: JSON.stringify({ enabled }),
  });

  return handleResponse<AdminUser>(response);
}

export async function deleteUser(userId: number): Promise<void> {
  const response = await fetch(`${API_BASE_URL}/${userId}`, {
    method: "DELETE",
    headers: getHeaders(),
  });

  await handleResponse<void>(response);
}
