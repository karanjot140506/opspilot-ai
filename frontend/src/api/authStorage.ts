
import type { AuthResponse } from "./auth";

const TOKEN_KEY = "opspilot_token";
const USER_KEY = "opspilot_user";

export function saveAuthSession(auth: AuthResponse): void {
  sessionStorage.setItem(TOKEN_KEY, auth.token);

  sessionStorage.setItem(
    USER_KEY,
    JSON.stringify({
      userId: auth.userId,
      fullName: auth.fullName,
      email: auth.email,
      role: auth.role,
    })
  );
}

export function getAuthToken(): string | null {
  return sessionStorage.getItem(TOKEN_KEY);
}

export function getCurrentUser() {
  const user = sessionStorage.getItem(USER_KEY);

  if (!user) {
    return null;
  }

  try {
    return JSON.parse(user) as {
      userId: number;
      fullName: string;
      email: string;
      role: string;
    };
  } catch {
    return null;
  }
}

export function clearAuthSession(): void {
  sessionStorage.removeItem(TOKEN_KEY);
  sessionStorage.removeItem(USER_KEY);
}
