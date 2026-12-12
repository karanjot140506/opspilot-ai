
import { useState } from "react";
import { loginUser } from "../api/auth";
import { saveAuthSession } from "../api/authStorage";

interface LoginProps {
  onLoginSuccess: () => void;
  onSwitchToRegister: () => void;
  onBackToLanding: () => void;
}

export default function Login({
  onLoginSuccess,
  onSwitchToRegister,
  onBackToLanding,
}: LoginProps) {
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [loading, setLoading] = useState(false);

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setError("");
    setLoading(true);

    try {
      const auth = await loginUser({ email, password });
      saveAuthSession(auth);
      onLoginSuccess();
    } catch (err) {
      setError(err instanceof Error ? err.message : "Login failed");
    } finally {
      setLoading(false);
    }
  }

  return (
    <div className="auth-container">
      <form className="auth-card" onSubmit={handleSubmit}>
        <button className="auth-back" type="button" onClick={onBackToLanding}>
          ← Back to OpsPilot
        </button>
        <h1>OpsPilot AI</h1>
        <h2>Welcome Back</h2>
        <p>Sign in to manage your incidents.</p>

        {error && <div className="auth-error">{error}</div>}

        <label htmlFor="email">Email</label>
        <input
          id="email"
          type="email"
          value={email}
          onChange={(event) => setEmail(event.target.value)}
          placeholder="Enter your email"
          required
        />

        <label htmlFor="password">Password</label>
        <input
          id="password"
          type="password"
          value={password}
          onChange={(event) => setPassword(event.target.value)}
          placeholder="Enter your password"
          required
        />

        <button type="submit" disabled={loading}>
          {loading ? "Signing in..." : "Login"}
        </button>

        <p className="auth-switch">
          Don't have an account?{" "}
          <button type="button" onClick={onSwitchToRegister}>
            Register
          </button>
        </p>
      </form>
    </div>
  );
}
