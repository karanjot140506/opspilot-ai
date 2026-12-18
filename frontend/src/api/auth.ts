const API_ORIGIN = import.meta.env.VITE_API_BASE_URL || "";
const API_BASE_URL = `${API_ORIGIN}/api/auth`;

let backendWarmup: Promise<void> | null = null;

/**
 * Start the Render service while the user is viewing the app.
 * Free instances may sleep after inactivity; this lets startup happen
 * before the user submits the login form.
 */
export function warmUpBackend(): Promise<void> {
  if (!backendWarmup) {
    backendWarmup = fetch(`${API_ORIGIN}/actuator/health/liveness`, {
      method: "GET",
      cache: "no-store",
      signal: AbortSignal.timeout(90000),
    })
      .then(() => undefined)
      .catch(() => {
        // Do not block authentication if the health endpoint is unavailable.
      })
      .finally(() => {
        // Keep only an in-flight request; a later login must be able to wake
        // the backend again if the service has gone idle in the meantime.
        backendWarmup = null;
      });
  }

  return backendWarmup;
}

export interface AuthResponse {
  token: string;
  tokenType: string;
  userId: number;
  fullName: string;
  email: string;
  role: string;
}

export interface RegisterRequest {
  fullName: string;
  email: string;
  password: string;
}

export interface LoginRequest {
  email: string;
  password: string;
}

export async function registerUser(
  data: RegisterRequest
): Promise<AuthResponse> {
  const response = await fetch(`${API_BASE_URL}/register`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(data),
  });

  if (!response.ok) {
    const message = await response.text();
    throw new Error(message || "Registration failed");
  }

  return response.json();
}

export async function loginUser(
  data: LoginRequest
): Promise<AuthResponse> {
  // The health request is normally already running since the app first opened.
  await warmUpBackend();

  const response = await fetch(`${API_BASE_URL}/login`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(data),
  });

  if (!response.ok) {
    const message = await response.text();
    throw new Error(message || "Login failed");
  }

  return response.json();
}
