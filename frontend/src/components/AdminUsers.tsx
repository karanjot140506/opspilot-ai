import { useEffect, useState } from "react";
import {
  getAllUsers,
  updateUserRole,
  updateUserStatus,
  deleteUser,
  type AdminUser,
} from "../api/admin";
import { getCurrentUser } from "../api/authStorage";

interface AdminUsersProps {
  onBack: () => void;
  onLogout: () => void;
}

function AdminUsers({ onBack, onLogout }: AdminUsersProps) {
  const [users, setUsers] = useState<AdminUser[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState("");
  const [message, setMessage] = useState("");

  const currentUser = getCurrentUser();

  async function loadUsers() {
    try {
      setLoading(true);
      setError("");
      const data = await getAllUsers();
      setUsers(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to load users");
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    void loadUsers();
  }, []);

  async function handleRoleChange(userId: number, role: string) {
    try {
      setError("");
      setMessage("");

      const updatedUser = await updateUserRole(userId, role);

      setUsers((previous) =>
        previous.map((user) =>
          user.id === userId ? updatedUser : user
        )
      );

      setMessage("User role updated successfully.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to update role");
    }
  }

  async function handleStatusChange(user: AdminUser) {
    try {
      setError("");
      setMessage("");

      const updatedUser = await updateUserStatus(user.id, !user.enabled);

      setUsers((previous) =>
        previous.map((item) =>
          item.id === user.id ? updatedUser : item
        )
      );

      setMessage("User status updated successfully.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to update status");
    }
  }

  async function handleDelete(user: AdminUser) {
    const confirmed = window.confirm(
      `Are you sure you want to delete ${user.fullName}?`
    );

    if (!confirmed) return;

    try {
      setError("");
      setMessage("");

      await deleteUser(user.id);

      setUsers((previous) =>
        previous.filter((item) => item.id !== user.id)
      );

      setMessage("User deleted successfully.");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Failed to delete user");
    }
  }

  return (
    <div className="admin-users-page">
      <header className="admin-users-header">
        <div>
          <h1>OpsPilot AI</h1>
          <p>User Management</p>
        </div>

        <div className="admin-users-header-actions">
          <button onClick={onBack}>Back to Dashboard</button>
          <button onClick={onLogout}>Logout</button>
        </div>
      </header>

      <main className="admin-users-content">
        <div className="admin-users-title">
          <div>
            <h2>Manage Users</h2>
            <p>View users and manage their roles and account status.</p>
          </div>

          <button onClick={() => void loadUsers()}>
            Refresh
          </button>
        </div>

        {error && <div className="admin-message admin-error">{error}</div>}
        {message && (
          <div className="admin-message admin-success">{message}</div>
        )}

        {loading ? (
          <p>Loading users...</p>
        ) : (
          <div className="admin-users-table-wrapper">
            <table className="admin-users-table">
              <thead>
                <tr>
                  <th>ID</th>
                  <th>Name</th>
                  <th>Email</th>
                  <th>Role</th>
                  <th>Status</th>
                  <th>Created</th>
                  <th>Actions</th>
                </tr>
              </thead>

              <tbody>
                {users.map((user) => {
                  const isCurrentUser = user.id === currentUser?.userId;

                  return (
                    <tr key={user.id}>
                      <td>{user.id}</td>
                      <td>
                        {user.fullName}
                        {isCurrentUser && <span> (You)</span>}
                      </td>
                      <td>{user.email}</td>

                      <td>
                        <select
                          value={user.role}
                          disabled={isCurrentUser}
                          onChange={(event) =>
                            void handleRoleChange(user.id, event.target.value)
                          }
                        >
                          <option value="ADMIN">ADMIN</option>
                          <option value="MANAGER">MANAGER</option>
                          <option value="ENGINEER">ENGINEER</option>
                        </select>
                      </td>

                      <td>
                        <span
                          className={
                            user.enabled
                              ? "admin-status-enabled"
                              : "admin-status-disabled"
                          }
                        >
                          {user.enabled ? "Enabled" : "Disabled"}
                        </span>
                      </td>

                      <td>
                        {new Date(user.createdAt).toLocaleDateString()}
                      </td>

                      <td>
                        <div className="admin-user-actions">
                          <button
                            disabled={isCurrentUser}
                            onClick={() => void handleStatusChange(user)}
                          >
                            {user.enabled ? "Disable" : "Enable"}
                          </button>

                          <button
                            className="admin-delete-button"
                            disabled={isCurrentUser}
                            onClick={() => void handleDelete(user)}
                          >
                            Delete
                          </button>
                        </div>
                      </td>
                    </tr>
                  );
                })}

                {users.length === 0 && (
                  <tr>
                    <td colSpan={7}>No users found.</td>
                  </tr>
                )}
              </tbody>
            </table>
          </div>
        )}
      </main>
    </div>
  );
}

export default AdminUsers;