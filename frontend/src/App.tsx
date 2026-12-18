import { useEffect, useMemo, useState } from "react";
import {
  getIncidents,
  createIncident,
  updateIncidentStatus,
  getIncidentActivities,
  getIncidentComments,
  addIncidentComment,
  getTeamMembers,
  assignIncident,
  recommendIncidentAssignee,
  getNotifications,
  getUnreadNotificationCount,
  markNotificationAsRead,
  markAllNotificationsAsRead,
  type Incident,
  type TeamMember,
  type CreateIncidentRequest,
  type IncidentActivity,
  type IncidentComment,
  type Notification,
} from "./api/incidents";
import { resolveIncident } from "./api/ai";
import Login from "./components/Login";
import Register from "./components/Register";
import ReactMarkdown from "react-markdown";
import AdminUsers from "./components/AdminUsers";
import AIAssistant from "./components/AIAssistant";
import LandingPage from "./components/LandingPage";
import {
  getAuthToken,
  getCurrentUser,
  clearAuthSession,
} from "./api/authStorage";

const emptyForm: CreateIncidentRequest = {
  title: "",
  description: "",
  severity: "MEDIUM",
  serviceName: "",
  priority: "MEDIUM",
};

function Dashboard({
  onLogout,
  onOpenAdminUsers,
  onOpenAIAssistant,
  userRole,
  userName,
  theme,
  onToggleTheme,
}: {
  onLogout: () => void;
  onOpenAdminUsers: () => void;
  onOpenAIAssistant: () => void;
  userRole: string;
  userName: string;
  theme: "light" | "dark";
  onToggleTheme: () => void;
}) {
  const [incidents, setIncidents] = useState<Incident[]>([]);
  const [activities, setActivities] = useState<IncidentActivity[]>([]);
  const [recentActivities, setRecentActivities] = useState<IncidentActivity[]>([]);
  const [recentActivityLoading, setRecentActivityLoading] = useState(false);
  const [comments, setComments] = useState<IncidentComment[]>([]);
  const [commentText, setCommentText] = useState("");
  const [commentLoading, setCommentLoading] = useState(false);
  const [commentSubmitting, setCommentSubmitting] = useState(false);
  const [commentError, setCommentError] = useState("");
  const [selectedIncidentId, setSelectedIncidentId] = useState<number | null>(
    null,
  );
  const [resolutionLoading, setResolutionLoading] = useState(false);
  const [resolutionIncidentId, setResolutionIncidentId] = useState<
    number | null
  >(null);
  const [resolutionReport, setResolutionReport] = useState("");
  const [activityLoading, setActivityLoading] = useState(false);
  const [form, setForm] = useState<CreateIncidentRequest>(emptyForm);
  const [search, setSearch] = useState("");
  const [severityFilter, setSeverityFilter] = useState("ALL");
  const [statusFilter, setStatusFilter] = useState("ALL");
  const [priorityFilter, setPriorityFilter] = useState("ALL");
  const [slaFilter, setSlaFilter] = useState("ALL");
  const [incidentSort, setIncidentSort] = useState("priority");
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState("");
  const [success, setSuccess] = useState("");
  const [teamMembers, setTeamMembers] = useState<TeamMember[]>([]);
  const [notifications, setNotifications] = useState<Notification[]>([]);
  const [unreadNotificationCount, setUnreadNotificationCount] = useState(0);
  const [notificationPanelOpen, setNotificationPanelOpen] = useState(false);
  const [notificationLoading, setNotificationLoading] = useState(false);
  const [notificationError, setNotificationError] = useState("");
  const [dashboardSeverityFilter, setDashboardSeverityFilter] = useState("ALL");

  const [dashboardStatusFilter, setDashboardStatusFilter] = useState("ALL");

  const [dashboardAssigneeFilter, setDashboardAssigneeFilter] = useState("ALL");
  const workloadData = useMemo(() => {
    return teamMembers.map((member) => {
      const assignedIncidents = incidents.filter(
        (incident) => incident.assignedToId === member.id,
      );

      return {
        id: member.id,
        name: member.name,
        total: assignedIncidents.length,
        inProgress: assignedIncidents.filter(
          (incident) => incident.status === "IN_PROGRESS",
        ).length,
      };
    });
  }, [teamMembers, incidents]);

  const unassignedIncidents = incidents.filter(
    (incident) => incident.assignedToId == null,
  );
  const filteredDashboardIncidents = useMemo(() => {
    return incidents.filter((incident) => {
      const matchesSeverity =
        dashboardSeverityFilter === "ALL" ||
        incident.severity === dashboardSeverityFilter;

      const matchesStatus =
        dashboardStatusFilter === "ALL" ||
        incident.status === dashboardStatusFilter;

      const matchesAssignee =
        dashboardAssigneeFilter === "ALL" ||
        (dashboardAssigneeFilter === "UNASSIGNED"
          ? incident.assignedToId == null
          : incident.assignedToId === Number(dashboardAssigneeFilter));

      return matchesSeverity && matchesStatus && matchesAssignee;
    });
  }, [
    incidents,
    dashboardSeverityFilter,
    dashboardStatusFilter,
    dashboardAssigneeFilter,
  ]);

  const dashboardStats = useMemo(() => {
    return {
      total: filteredDashboardIncidents.length,

      open: filteredDashboardIncidents.filter(
        (incident) => incident.status === "OPEN",
      ).length,

      inProgress: filteredDashboardIncidents.filter(
        (incident) => incident.status === "IN_PROGRESS",
      ).length,

      resolved: filteredDashboardIncidents.filter(
        (incident) => incident.status === "RESOLVED",
      ).length,

      breached: filteredDashboardIncidents.filter(
        (incident) => incident.slaStatus === "BREACHED",
      ).length,

      atRisk: filteredDashboardIncidents.filter(
        (incident) => incident.slaStatus === "AT_RISK",
      ).length,

      onTrack: filteredDashboardIncidents.filter(
        (incident) => incident.slaStatus === "ON_TRACK",
      ).length,

      completed: filteredDashboardIncidents.filter(
        (incident) => incident.slaStatus === "COMPLETED",
      ).length,

      slaCompliance: (() => {
        const tracked = filteredDashboardIncidents.filter((incident) =>
          ["ON_TRACK", "AT_RISK", "BREACHED", "COMPLETED"].includes(incident.slaStatus),
        );
        if (tracked.length === 0) return null;
        const compliant = tracked.filter((incident) =>
          ["ON_TRACK", "COMPLETED"].includes(incident.slaStatus),
        ).length;
        return Math.round((compliant / tracked.length) * 100);
      })(),

      averageResolutionMinutes: (() => {
        const resolvedIncidents = filteredDashboardIncidents.filter(
          (incident) =>
            incident.status === "RESOLVED" &&
            incident.createdAt &&
            incident.resolvedAt,
        );

        if (resolvedIncidents.length === 0) {
          return null;
        }

        const totalMinutes = resolvedIncidents.reduce((total, incident) => {
          const created = new Date(incident.createdAt).getTime();
          const resolved = new Date(incident.resolvedAt!).getTime();

          return total + (resolved - created) / 60000;
        }, 0);

        return Math.round(totalMinutes / resolvedIncidents.length);
      })(),

      critical: filteredDashboardIncidents.filter(
        (incident) => incident.severity === "CRITICAL",
      ).length,

      high: filteredDashboardIncidents.filter(
        (incident) => incident.severity === "HIGH",
      ).length,

      medium: filteredDashboardIncidents.filter(
        (incident) => incident.severity === "MEDIUM",
      ).length,

      low: filteredDashboardIncidents.filter(
        (incident) => incident.severity === "LOW",
      ).length,

      criticalPriority: filteredDashboardIncidents.filter(
        (incident) => incident.priority === "CRITICAL",
      ).length,

      highPriority: filteredDashboardIncidents.filter(
        (incident) => incident.priority === "HIGH",
      ).length,

      mediumPriority: filteredDashboardIncidents.filter(
        (incident) => incident.priority === "MEDIUM",
      ).length,

      lowPriority: filteredDashboardIncidents.filter(
        (incident) => incident.priority === "LOW",
      ).length,
    };
  }, [filteredDashboardIncidents]);
  const severityData = [
    { label: "Critical", value: dashboardStats.critical },
    { label: "High", value: dashboardStats.high },
    { label: "Medium", value: dashboardStats.medium },
    { label: "Low", value: dashboardStats.low },
  ];

  const maxSeverityCount = Math.max(
    ...severityData.map((item) => item.value),
    1,
  );

  const incidentTrendData = useMemo(() => {
    const days = Array.from({ length: 7 }, (_, index) => {
      const date = new Date();
      date.setHours(0, 0, 0, 0);
      date.setDate(date.getDate() - (6 - index));

      const key = [
        date.getFullYear(),
        String(date.getMonth() + 1).padStart(2, "0"),
        String(date.getDate()).padStart(2, "0"),
      ].join("-");

      return {
        key,
        label: date.toLocaleDateString("en-US", {
          weekday: "short",
        }),
        count: 0,
      };
    });

    filteredDashboardIncidents.forEach((incident) => {
      const date = new Date(incident.createdAt);

      if (Number.isNaN(date.getTime())) return;

      const key = [
        date.getFullYear(),
        String(date.getMonth() + 1).padStart(2, "0"),
        String(date.getDate()).padStart(2, "0"),
      ].join("-");

      const day = days.find((item) => item.key === key);

      if (day) day.count++;
    });

    return days;
  }, [filteredDashboardIncidents]);
  const [recommendation, setRecommendation] = useState("");
  const [recommendationIncidentId, setRecommendationIncidentId] = useState<
    number | null
  >(null);
  const [recommendationLoading, setRecommendationLoading] = useState(false);

  async function loadIncidents() {
    setError("");
    try {
      const data = await getIncidents();
      setIncidents(data);
    } catch (err: unknown) {
      setError(err instanceof Error ? err.message : "Failed to load incidents");
    } finally {
      setLoading(false);
    }
  }
  const loadNotifications = async () => {
    setNotificationLoading(true);
    setNotificationError("");

    try {
      const [notificationData, unreadCount] = await Promise.all([
        getNotifications(),
        getUnreadNotificationCount(),
      ]);

      setNotifications(notificationData);
      setUnreadNotificationCount(unreadCount);
    } catch (err) {
      setNotificationError("Unable to load notifications.");
      console.error(err);
    } finally {
      setNotificationLoading(false);
    }
  };
  const handleMarkNotificationAsRead = async (notificationId: number) => {
    try {
      await markNotificationAsRead(notificationId);
      await loadNotifications();
    } catch (err) {
      setNotificationError("Unable to update notification.");
      console.error(err);
    }
  };

  const handleMarkAllNotificationsAsRead = async () => {
    try {
      await markAllNotificationsAsRead();
      await loadNotifications();
    } catch (err) {
      setNotificationError("Unable to update notifications.");
      console.error(err);
    }
  };
  useEffect(() => {
    void loadIncidents();
  }, []);
  useEffect(() => {
    let cancelled = false;
    const recentIncidentIds = [...incidents]
      .sort((a, b) => new Date(b.updatedAt).getTime() - new Date(a.updatedAt).getTime())
      .slice(0, 5)
      .map((incident) => incident.id);

    if (recentIncidentIds.length === 0) {
      setRecentActivities([]);
      setRecentActivityLoading(false);
      return;
    }

    setRecentActivityLoading(true);
    void Promise.allSettled(recentIncidentIds.map((incidentId) => getIncidentActivities(incidentId)))
      .then((results) => {
        if (cancelled) return;
        const activityData = results.flatMap((result) => result.status === "fulfilled" ? result.value : []);
        setRecentActivities(activityData.sort((a, b) => new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime()).slice(0, 5));
      })
      .finally(() => {
        if (!cancelled) setRecentActivityLoading(false);
      });

    return () => { cancelled = true; };
  }, [incidents]);
  useEffect(() => {
    loadNotifications();

    const notificationInterval = setInterval(() => {
      loadNotifications();
    }, 30000);

    return () => clearInterval(notificationInterval);
  }, []);

  useEffect(() => {
    async function loadTeamMembers() {
      try {
        const data = await getTeamMembers();
        setTeamMembers(data);
      } catch (error) {
        console.error("Failed to load team members:", error);
      }
    }

    loadTeamMembers();
  }, []);

  const filteredIncidents = incidents.filter((incident) => {
    const query = search.toLowerCase().trim();

    const matchesSearch =
      incident.title.toLowerCase().includes(query) ||
      incident.description.toLowerCase().includes(query);

    const matchesSeverity =
      severityFilter === "ALL" || incident.severity === severityFilter;

    const matchesStatus =
      statusFilter === "ALL" || incident.status === statusFilter;

    const matchesPriority =
      priorityFilter === "ALL" || incident.priority === priorityFilter;

    const matchesSla = slaFilter === "ALL" || incident.slaStatus === slaFilter;

    return (
      matchesSearch &&
      matchesSeverity &&
      matchesStatus &&
      matchesPriority &&
      matchesSla
    );
  });

  const priorityOrder: Record<string, number> = {
    CRITICAL: 1,
    HIGH: 2,
    MEDIUM: 3,
    LOW: 4,
  };

  const sortedIncidents = [...filteredIncidents].sort((a, b) => {
    if (incidentSort === "newest") {
      return new Date(b.createdAt).getTime() - new Date(a.createdAt).getTime();
    }
    if (incidentSort === "oldest") {
      return new Date(a.createdAt).getTime() - new Date(b.createdAt).getTime();
    }
    return (priorityOrder[a.priority] ?? 99) - (priorityOrder[b.priority] ?? 99);
  });

  function updateForm(field: keyof CreateIncidentRequest, value: string) {
    setForm((current) => ({ ...current, [field]: value }));
  }

  async function handleSubmit(event: React.FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setSubmitting(true);
    setError("");
    setSuccess("");

    try {
      await createIncident(form);
      setForm(emptyForm);
      setSuccess("Incident created successfully.");
      await loadIncidents();
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Failed to create incident",
      );
    } finally {
      setSubmitting(false);
    }
  }

  async function handleStatusChange(incidentId: number, newStatus: string) {
    setError("");
    setSuccess("");

    try {
      await updateIncidentStatus(incidentId, newStatus);
      setSuccess("Incident status updated successfully.");
      await loadIncidents();
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Failed to update incident status",
      );
    }
  }
  async function handleViewActivity(incidentId: number) {
    if (selectedIncidentId === incidentId) {
      setSelectedIncidentId(null);
      setActivities([]);
      setComments([]);
      setCommentText("");
      setCommentError("");
      return;
    }

    setSelectedIncidentId(incidentId);
    setActivities([]);
    setComments([]);
    setCommentText("");
    setCommentError("");
    setActivityLoading(true);
    setCommentLoading(true);
    setError("");

    try {
      const [activityData, commentData] = await Promise.all([
        getIncidentActivities(incidentId),
        getIncidentComments(incidentId),
      ]);
      setActivities(activityData);
      setComments(commentData);
    } catch (err: unknown) {
      setError(
        err instanceof Error
          ? err.message
          : "Failed to load incident activity and comments",
      );
    } finally {
      setActivityLoading(false);
      setCommentLoading(false);
    }
  }

  async function handleAddComment(incidentId: number) {
    const content = commentText.trim();

    if (!content) {
      setCommentError("Please enter a comment.");
      return;
    }

    if (content.length > 5000) {
      setCommentError("Comment cannot exceed 5000 characters.");
      return;
    }

    setCommentSubmitting(true);
    setCommentError("");

    try {
      const savedComment = await addIncidentComment(incidentId, content);
      setComments((current) => [...current, savedComment]);
      setCommentText("");
    } catch (err: unknown) {
      setCommentError(
        err instanceof Error ? err.message : "Failed to add comment.",
      );
    } finally {
      setCommentSubmitting(false);
    }
  }

  async function handleAssignIncident(
    incidentId: number,
    teamMemberId: number,
  ) {
    try {
      await assignIncident(incidentId, teamMemberId);

      const updatedIncidents = await getIncidents();
      setIncidents(updatedIncidents);

      if (selectedIncidentId === incidentId) {
        const updatedActivities = await getIncidentActivities(incidentId);
        setActivities(updatedActivities);
      }
    } catch (error) {
      console.error("Failed to assign incident:", error);
      alert("Failed to assign incident. Please try again.");
    }
  }

  async function handleRecommendAssignee(incident: Incident) {
    setRecommendationLoading(true);
    setRecommendation("");
    setRecommendationIncidentId(incident.id);
    setError("");

    try {
      const result = await recommendIncidentAssignee(incident);
      setRecommendation(result);
    } catch (err: unknown) {
      setError(
        err instanceof Error ? err.message : "Failed to get AI recommendation",
      );
      setRecommendationIncidentId(null);
    } finally {
      setRecommendationLoading(false);
    }
  }

  async function handleResolveIncident(incidentId: number) {
    setResolutionLoading(true);
    setResolutionIncidentId(incidentId);
    setResolutionReport("");
    setError("");

    try {
      const report = await resolveIncident(incidentId);
      setResolutionReport(report);
    } catch (err: unknown) {
      setResolutionReport(
        err instanceof Error
          ? err.message
          : "Unable to generate AI resolution report.",
      );
    } finally {
      setResolutionLoading(false);
    }
  }

  async function handleAcceptRecommendation(incidentId: number) {
    const match = recommendation.match(/Recommended team member ID:\s*(\d+)/i);

    if (!match) {
      setError(
        "Could not identify a valid team member ID in the AI recommendation.",
      );
      return;
    }

    const teamMemberId = Number(match[1]);

    const memberExists = teamMembers.some(
      (member) => member.id === teamMemberId,
    );

    if (!memberExists) {
      setError("The recommended team member does not exist.");
      return;
    }

    await handleAssignIncident(incidentId, teamMemberId);
    setSuccess("AI-recommended team member assigned successfully.");
  }

  const handleExportDashboard = () => {
    const headers = [
      "ID",
      "Title",
      "Severity",
      "Priority",
      "Status",
      "Service",
      "Assigned To",
      "SLA Status",
      "Created At",
    ];

    const rows = filteredDashboardIncidents.map((incident) => {
      const assignedMember = teamMembers.find(
        (member) => member.id === incident.assignedToId,
      );

      return [
        incident.id,
        incident.title,
        incident.severity,
        incident.priority,
        incident.status,
        incident.serviceName,
        assignedMember?.name || "Unassigned",
        incident.slaStatus,
        incident.createdAt,
      ];
    });

    const escapeCsv = (value: unknown) => {
      const text = String(value ?? "");
      return `"${text.replace(/"/g, '""')}"`;
    };

    const csvContent = [
      headers.map(escapeCsv).join(","),
      ...rows.map((row) => row.map(escapeCsv).join(",")),
    ].join("\n");

    const blob = new Blob([csvContent], {
      type: "text/csv;charset=utf-8;",
    });

    const url = URL.createObjectURL(blob);
    const link = document.createElement("a");

    link.href = url;
    link.download = "opspilot-dashboard-report.csv";
    link.click();

    URL.revokeObjectURL(url);
  };

  return (
    <div className="dashboard-shell">
      <aside className="dashboard-sidebar">
        <div className="sidebar-brand">
          <div className="sidebar-brand-icon">O</div>
          <div>
            <h2>OpsPilot</h2>
            <span>SERVICE OPERATIONS</span>
          </div>
        </div>

        <p className="sidebar-label">WORKSPACE</p>

        <nav className="sidebar-nav">
          <button
            type="button"
            className="active"
            onClick={() => window.scrollTo({ top: 0, behavior: "smooth" })}
          >
            <span>▦</span> Dashboard
          </button>
          <button
            type="button"
            onClick={() =>
              document
                .querySelector(".analytics-section")
                ?.scrollIntoView({ behavior: "smooth" })
            }
          >
            <span>◫</span> Analytics
          </button>
          <button
            type="button"
            onClick={() =>
              document
                .querySelector(".incident-form")
                ?.scrollIntoView({ behavior: "smooth" })
            }
          >
            <span>＋</span> Create Incident
          </button>
          <button
            type="button"
            onClick={() =>
              document
                .querySelector(".incident-list")
                ?.scrollIntoView({ behavior: "smooth" })
            }
          >
            <span>☷</span> Incidents
          </button>
        </nav>

        <p className="sidebar-label">INTELLIGENCE</p>

        <nav className="sidebar-nav">
          <button type="button" onClick={onOpenAIAssistant}>
            <span>✦</span> AI Assistant
          </button>

          {userRole === "ADMIN" && (
            <button type="button" onClick={onOpenAdminUsers}>
              <span>♙</span> Manage Users
            </button>
          )}
        </nav>

        <div className="sidebar-footer">
          <div className="sidebar-user">
            <strong>{userName || "Workspace member"}</strong>
            {userRole} ACCOUNT
          </div>
          <button type="button" className="sidebar-logout" onClick={onLogout}>
            ↪ Logout
          </button>
        </div>
      </aside>

      <main className="dashboard dashboard-main">
        <header className="dashboard-header">
          <div>
            <p className="eyebrow">SERVICE OPERATIONS / OVERVIEW</p>
            <h1>Operations center</h1>
            <p className="subtitle">
              Live incident health, service risk, and team workload
            </p>
          </div>

          <div className="header-actions">
            <button
              type="button"
              className="theme-toggle"
              onClick={onToggleTheme}
              aria-label={`Switch to ${theme === "light" ? "dark" : "light"} mode`}
              title={`Switch to ${theme === "light" ? "dark" : "light"} mode`}
            >
              {theme === "light" ? "Dark theme" : "Light theme"}
            </button>

            <button type="button" onClick={onOpenAIAssistant}>
              ✦ AI Assistant
            </button>
            {userRole === "ADMIN" && (
              <button type="button" onClick={onOpenAdminUsers}>
                Manage Users
              </button>
            )}

            <button
              className="notification-bell"
              type="button"
              onClick={() => setNotificationPanelOpen(!notificationPanelOpen)}
              aria-label="Toggle notifications"
              aria-expanded={notificationPanelOpen}
            >
              Notifications
              {unreadNotificationCount > 0 && (
                <span className="notification-badge">
                  {unreadNotificationCount}
                </span>
              )}
            </button>

            <button type="button" className="logout-button" onClick={onLogout}>
              Logout
            </button>
          </div>
        </header>

        <section className="dashboard-filters">
          <h3>Filter Dashboard</h3>

          <div className="filter-controls">
            <select
              value={dashboardSeverityFilter}
              onChange={(e) => setDashboardSeverityFilter(e.target.value)}
            >
              <option value="ALL">All Severities</option>
              <option value="CRITICAL">Critical</option>
              <option value="HIGH">High</option>
              <option value="MEDIUM">Medium</option>
              <option value="LOW">Low</option>
            </select>

            <select
              value={dashboardStatusFilter}
              onChange={(e) => setDashboardStatusFilter(e.target.value)}
            >
              <option value="ALL">All Statuses</option>
              <option value="OPEN">Open</option>
              <option value="IN_PROGRESS">In Progress</option>
              <option value="RESOLVED">Resolved</option>
            </select>

            <select
              value={dashboardAssigneeFilter}
              onChange={(e) => setDashboardAssigneeFilter(e.target.value)}
            >
              <option value="ALL">All Team Members</option>
              <option value="UNASSIGNED">Unassigned</option>
              {teamMembers.map((member) => (
                <option key={member.id} value={String(member.id)}>
                  {member.name}
                </option>
              ))}
            </select>

            <button
              type="button"
              onClick={() => {
                setDashboardSeverityFilter("ALL");
                setDashboardStatusFilter("ALL");
                setDashboardAssigneeFilter("ALL");
              }}
            >
              Reset Filters
            </button>

            <button type="button" onClick={handleExportDashboard}>
              Export Dashboard CSV
            </button>
          </div>
        </section>

        <section className="critical-alerts" aria-labelledby="critical-alerts-title">
          <div className="critical-alerts-heading">
            <div>
              <p className="section-kicker">PRIORITY RESPONSE</p>
              <h2 id="critical-alerts-title">Critical incident alerts</h2>
            </div>
            <span>{loading ? "Loading" : `${incidents.filter((incident) => incident.severity === "CRITICAL" && incident.status !== "RESOLVED").length} active`}</span>
          </div>
          {loading ? <p className="critical-empty">Checking for active critical incidents…</p> : incidents.filter((incident) => incident.severity === "CRITICAL" && incident.status !== "RESOLVED").length === 0 ? (
            <p className="critical-empty">No active critical incidents. Critical incidents will appear here when reported.</p>
          ) : (
            <div className="critical-alert-list">
              {incidents.filter((incident) => incident.severity === "CRITICAL" && incident.status !== "RESOLVED").slice(0, 3).map((incident) => (
                <button key={incident.id} type="button" className="critical-alert" onClick={() => { setSearch(incident.title); setSeverityFilter("ALL"); setPriorityFilter("ALL"); setStatusFilter("ALL"); document.querySelector(".incident-list")?.scrollIntoView({ behavior: "smooth" }); }}>
                  <span className="critical-alert-mark">!</span>
                  <span><strong>INC-{incident.id} · {incident.title}</strong><small>{incident.serviceName} · {incident.status.replace(/_/g, " ")} · {incident.slaStatus.replace(/_/g, " ")}</small></span>
                  <span className="alert-arrow" aria-hidden="true">↗</span>
                </button>
              ))}
            </div>
          )}
        </section>

        <section className="analytics-section">
          <div className="section-heading">
            <div><p className="section-kicker">LIVE SERVICE HEALTH</p><h2>Incident overview</h2></div>
            <span className="live-indicator">{loading ? "Loading incident data…" : "Updated from live incident records"}</span>
          </div>

          <div className="dashboard-grid">
            <div
              className="stat-card stat-card-action"
              role="button"
              tabIndex={0}
              onClick={() => {
                setSearch("");
                setSeverityFilter("ALL");
                setStatusFilter("ALL");
                setPriorityFilter("ALL");
                document.querySelector(".incident-list")?.scrollIntoView({
                  behavior: "smooth",
                });
              }}
              onKeyDown={(event) => {
                if (event.key === "Enter" || event.key === " ") {
                  event.preventDefault();
                  setSearch("");
                  setSeverityFilter("ALL");
                  setStatusFilter("ALL");
                  setPriorityFilter("ALL");
                  document.querySelector(".incident-list")?.scrollIntoView({
                    behavior: "smooth",
                  });
                }
              }}
            >
              <h3>Total Incidents</h3>
              <p>{dashboardStats.total}</p>
              <span className="stat-card-hint">View all incidents →</span>
            </div>

            <div
              className="stat-card stat-card-action"
              role="button"
              tabIndex={0}
              onClick={() => {
                setSearch("");
                setSeverityFilter("ALL");
                setPriorityFilter("ALL");
                setStatusFilter("OPEN");
                document.querySelector(".incident-list")?.scrollIntoView({
                  behavior: "smooth",
                });
              }}
            >
              <h3>Open Incidents</h3>
              <p>{dashboardStats.open}</p>
              <span className="stat-card-hint">View open incidents →</span>
            </div>

            <div
              className="stat-card stat-card-action"
              role="button"
              tabIndex={0}
              onClick={() => {
                setSearch("");
                setSeverityFilter("ALL");
                setPriorityFilter("ALL");
                setStatusFilter("IN_PROGRESS");
                document.querySelector(".incident-list")?.scrollIntoView({
                  behavior: "smooth",
                });
              }}
              onKeyDown={(event) => {
                if (event.key === "Enter" || event.key === " ") {
                  event.preventDefault();
                  setSearch("");
                  setSeverityFilter("ALL");
                  setPriorityFilter("ALL");
                  setStatusFilter("IN_PROGRESS");
                  document.querySelector(".incident-list")?.scrollIntoView({
                    behavior: "smooth",
                  });
                }
              }}
            >
              <h3>In Progress</h3>
              <p>{dashboardStats.inProgress}</p>
              <span className="stat-card-hint">View active incidents →</span>
            </div>

            <div
              className="stat-card stat-card-action"
              role="button"
              tabIndex={0}
              onClick={() => {
                setSearch("");
                setSeverityFilter("ALL");
                setPriorityFilter("ALL");
                setStatusFilter("RESOLVED");
                document.querySelector(".incident-list")?.scrollIntoView({
                  behavior: "smooth",
                });
              }}
              onKeyDown={(event) => {
                if (event.key === "Enter" || event.key === " ") {
                  event.preventDefault();
                  setSearch("");
                  setSeverityFilter("ALL");
                  setPriorityFilter("ALL");
                  setStatusFilter("RESOLVED");
                  document.querySelector(".incident-list")?.scrollIntoView({
                    behavior: "smooth",
                  });
                }
              }}
            >
              <h3>Resolved</h3>
              <p>{dashboardStats.resolved}</p>
              <span className="stat-card-hint">View resolved incidents →</span>
            </div>

            <div
              className="stat-card stat-card-action"
              role="button"
              tabIndex={0}
              onClick={() => {
                setSearch("");
                setSeverityFilter("ALL");
                setPriorityFilter("ALL");
                setStatusFilter("ALL");
                setSlaFilter("BREACHED");
                document.querySelector(".incident-list")?.scrollIntoView({
                  behavior: "smooth",
                });
              }}
              onKeyDown={(event) => {
                if (event.key === "Enter" || event.key === " ") {
                  event.preventDefault();
                  setSearch("");
                  setSeverityFilter("ALL");
                  setPriorityFilter("ALL");
                  setStatusFilter("ALL");
                  setSlaFilter("BREACHED");
                  document.querySelector(".incident-list")?.scrollIntoView({
                    behavior: "smooth",
                  });
                }
              }}
            >
              <h3>SLA Breached</h3>
              <p>{dashboardStats.breached}</p>
              <span className="stat-card-hint">Review SLA incidents →</span>
            </div>

            <div className="stat-card stat-card-critical">
              <h3>Critical incidents</h3>
              <p>{dashboardStats.critical}</p>
              <span className="stat-card-hint">By reported severity</span>
            </div>

            <div className="stat-card stat-card-compliance">
              <h3>SLA compliance</h3>
              <p>{dashboardStats.slaCompliance === null ? "—" : `${dashboardStats.slaCompliance}%`}</p>
              <span className="stat-card-hint">On track or completed</span>
            </div>

            <div className="stat-card">
              <h3>Avg. Resolution Time</h3>
              <p>{dashboardStats.averageResolutionMinutes === null ? "—" : `${dashboardStats.averageResolutionMinutes} min`}</p>
            </div>
          </div>
          <div className="sla-overview-section">
            <h3>SLA Health Overview</h3>

            <div className="sla-grid">
              <div className="sla-card on-track">
                <span>On Track</span>
                <strong>{dashboardStats.onTrack}</strong>
              </div>

              <div className="sla-card at-risk">
                <span>At Risk</span>
                <strong>{dashboardStats.atRisk}</strong>
              </div>

              <div className="sla-card breached">
                <span>Breached</span>
                <strong>{dashboardStats.breached}</strong>
              </div>

              <div className="sla-card completed">
                <span>Completed</span>
                <strong>{dashboardStats.completed}</strong>
              </div>
            </div>
          </div>
          <div className="analytics-panels">
          <div className="severity-section">
            <h3>Incidents by Severity</h3>
            <div className="severity-chart">
              {severityData.map((item) => (
                <div className="chart-row" key={item.label}>
                  <span className="chart-label">{item.label}</span>

                  <div className="chart-track">
                    <div
                      className={`chart-bar ${item.label.toLowerCase()}`}
                      style={{
                        width: `${(item.value / maxSeverityCount) * 100}%`,
                      }}
                    />
                  </div>

                  <strong>{item.value}</strong>
                </div>
              ))}
            </div>
            <div className="severity-grid">
              <div className="severity-card critical">
                <span>Critical</span>
                <strong>{dashboardStats.critical}</strong>
              </div>

              <div className="severity-card high">
                <span>High</span>
                <strong>{dashboardStats.high}</strong>
              </div>

              <div className="severity-card medium">
                <span>Medium</span>
                <strong>{dashboardStats.medium}</strong>
              </div>

              <div className="severity-card low">
                <span>Low</span>
                <strong>{dashboardStats.low}</strong>
              </div>
            </div>
          </div>
          <div className="priority-section">
            <h3>Incidents by Priority</h3>

            <div className="priority-grid">
              <div className="priority-card critical">
                <span>Critical</span>
                <strong>{dashboardStats.criticalPriority}</strong>
              </div>

              <div className="priority-card high">
                <span>High</span>
                <strong>{dashboardStats.highPriority}</strong>
              </div>

              <div className="priority-card medium">
                <span>Medium</span>
                <strong>{dashboardStats.mediumPriority}</strong>
              </div>

              <div className="priority-card low">
                <span>Low</span>
                <strong>{dashboardStats.lowPriority}</strong>
              </div>
            </div>
          </div>
          <div className="workload-section">
            <h3>Team Workload Analytics</h3>

            <div className="workload-summary">
              <div className="workload-card">
                <span>Unassigned Incidents</span>
                <strong>{unassignedIncidents.length}</strong>
              </div>

              <div className="workload-card">
                <span>Team Members</span>
                <strong>{teamMembers.length}</strong>
              </div>
            </div>

            <div className="workload-list">
              {workloadData.map((member) => (
                <div className="workload-item" key={member.id}>
                  <div className="workload-info">
                    <strong>{member.name}</strong>
                    <span>
                      {member.total} assigned · {member.inProgress} in progress
                    </span>
                  </div>

                  <div className="workload-track">
                    <div
                      className="workload-bar"
                      style={{
                        width: `${
                          (member.total /
                            Math.max(
                              ...workloadData.map((item) => item.total),
                              1,
                            )) *
                          100
                        }%`,
                      }}
                    />
                  </div>
                </div>
              ))}
            </div>
          </div>
          <div className="trend-section">
            <h3>Incident Trends (Last 7 Days)</h3>

            <div className="trend-chart">
              {incidentTrendData.map((day) => (
                <div className="trend-column" key={day.key}>
                  <strong>{day.count}</strong>

                  <div className="trend-bar-container">
                    <div
                      className="trend-bar"
                      style={{
                        height: `${
                          (day.count /
                            Math.max(
                              ...incidentTrendData.map((item) => item.count),
                              1,
                            )) *
                          100
                        }%`,
                      }}
                    />
                  </div>

                  <span>{day.label}</span>
                </div>
              ))}
            </div>
          </div>
          </div>
          <div className="recent-activity-section">
            <div className="recent-activity-heading"><div><p className="section-kicker">LATEST UPDATES</p><h3>Recent incident activity</h3></div><span>Most recently updated incidents</span></div>
            {recentActivityLoading ? <p className="activity-empty" role="status">Loading recent activity…</p> : recentActivities.length === 0 ? <p className="activity-empty">No recent activity is available.</p> : (
              <ol className="recent-activity-list">
                {recentActivities.map((activity) => (
                  <li key={activity.id}>
                    <span className="activity-marker" />
                    <button type="button" onClick={() => { void handleViewActivity(activity.incidentId); document.querySelector(".incident-list")?.scrollIntoView({ behavior: "smooth" }); }}>
                      <strong>{activity.action.replace(/_/g, " ")} · INC-{activity.incidentId}</strong>
                      <span>{activity.description}</span>
                      <small>{new Date(activity.createdAt).toLocaleString()}</small>
                    </button>
                  </li>
                ))}
              </ol>
            )}
          </div>
        </section>
        <section className="incident-section">
          <h2>Create Incident</h2>

          <form className="incident-form" onSubmit={handleSubmit}>
            <label>
              Incident title
              <input
                value={form.title}
                onChange={(event) => updateForm("title", event.target.value)}
                maxLength={200}
                placeholder="e.g. Payment service returning HTTP 500"
                required
              />
            </label>

            <label>
              Description
              <textarea
                value={form.description}
                onChange={(event) =>
                  updateForm("description", event.target.value)
                }
                placeholder="Describe the issue and its impact"
                rows={4}
                required
              />
            </label>

            <div className="form-row">
              <label>
                Severity
                <select
                  value={form.severity}
                  onChange={(event) =>
                    updateForm("severity", event.target.value)
                  }
                >
                  <option value="LOW">Low</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HIGH">High</option>
                  <option value="CRITICAL">Critical</option>
                </select>
              </label>

              <label>
                Priority
                <select
                  value={form.priority}
                  onChange={(event) =>
                    updateForm("priority", event.target.value)
                  }
                  required
                >
                  <option value="LOW">Low</option>
                  <option value="MEDIUM">Medium</option>
                  <option value="HIGH">High</option>
                  <option value="CRITICAL">Critical</option>
                </select>
              </label>

              <label>
                Affected service
                <input
                  value={form.serviceName}
                  onChange={(event) =>
                    updateForm("serviceName", event.target.value)
                  }
                  maxLength={100}
                  placeholder="e.g. payment-service"
                  required
                />
              </label>
            </div>

            <button type="submit" disabled={submitting}>
              {submitting ? "Creating..." : "Create Incident"}
            </button>
          </form>

          {success && <p className="success">{success}</p>}
          {error && <p className="error">{error}</p>}
        </section>

        <section className="incident-section">
          <h2>Incidents</h2>
          <div className="incident-filters">
            <input
              type="search"
              placeholder="Search title or description..."
              value={search}
              onChange={(event) => setSearch(event.target.value)}
            />

            <select
              value={severityFilter}
              onChange={(event) => setSeverityFilter(event.target.value)}
            >
              <option value="ALL">All severities</option>
              <option value="LOW">Low</option>
              <option value="MEDIUM">Medium</option>
              <option value="HIGH">High</option>
              <option value="CRITICAL">Critical</option>
            </select>

            <select
              value={statusFilter}
              onChange={(event) => setStatusFilter(event.target.value)}
            >
              <option value="ALL">All statuses</option>
              <option value="OPEN">Open</option>
              <option value="IN_PROGRESS">In progress</option>
              <option value="RESOLVED">Resolved</option>
            </select>

            <select
              value={priorityFilter}
              onChange={(event) => setPriorityFilter(event.target.value)}
            >
              <option value="ALL">All Priorities</option>
              <option value="CRITICAL">Critical</option>
              <option value="HIGH">High</option>
              <option value="MEDIUM">Medium</option>
              <option value="LOW">Low</option>
            </select>
            <select aria-label="Sort incidents" value={incidentSort} onChange={(event) => setIncidentSort(event.target.value)}>
              <option value="priority">Sort: priority</option>
              <option value="newest">Sort: newest</option>
              <option value="oldest">Sort: oldest</option>
            </select>
          </div>

          <p className="filter-count">
            Showing {filteredIncidents.length} of {incidents.length} incidents
          </p>

          {loading && <p role="status">Loading incidents…</p>}

          {!loading && !error && incidents.length === 0 && (
            <p>No incidents yet. Create your first incident above.</p>
          )}

          {!loading && incidents.length > 0 && filteredIncidents.length === 0 && (
            <div className="empty-state">
              <strong>No incidents match these filters.</strong>
              <button type="button" onClick={() => { setSearch(""); setSeverityFilter("ALL"); setStatusFilter("ALL"); setPriorityFilter("ALL"); setSlaFilter("ALL"); }}>Clear filters</button>
            </div>
          )}

          <div className="incident-list">
            {sortedIncidents.map((incident) => (
              <article className="incident-card" key={incident.id}>
                <div className="incident-card-heading">
                  <h3><span className="incident-id">INC-{incident.id}</span>{incident.title}</h3>

                  <div className="incident-badges">
                    <span
                      className={`severity ${incident.severity.toLowerCase()}`}
                    >
                      {incident.severity}
                    </span>

                    <span
                      className={`priority ${incident.priority.toLowerCase()}`}
                    >
                      {incident.priority}
                    </span>
                  </div>
                </div>

                <p>{incident.description}</p>

                <div className="sla-section">
                  <strong>SLA Status:</strong>
                  <span
                    className={`sla-badge ${incident.slaStatus?.toLowerCase()}`}
                  >
                    {incident.slaStatus?.replace(/_/g, " ") ?? "UNKNOWN"}
                  </span>
                </div>

                <div className="escalation-section">
                  <strong>Escalation Level:</strong>
                  <span
                    className={`escalation-badge level-${incident.escalationLevel}`}
                  >
                    Level {incident.escalationLevel}
                  </span>
                </div>

                <div className="incident-meta">
                  <span>Service: {incident.serviceName}</span>

                  <label className="status-control">
                    Status:
                  <select
                      value={incident.status}
                      onChange={(event) =>
                        void handleStatusChange(incident.id, event.target.value)
                      }
                    >
                      <option value={incident.status}>{incident.status.replace(/_/g, " ")}</option>
                      {((incident.status === "OPEN" && ["IN_PROGRESS", "RESOLVED"]) || (incident.status === "IN_PROGRESS" && ["OPEN", "RESOLVED"]) || (incident.status === "RESOLVED" && ["OPEN"]) as string[]).map((status) => (
                        <option key={status} value={status}>{status.replace(/_/g, " ")}</option>
                      ))}
                    </select>
                  </label>

                  <span>
                    Created: {new Date(incident.createdAt).toLocaleString()}
                  </span>
                </div>

                {userRole === "ADMIN" || userRole === "MANAGER" ? <div className="assignment-section">
                  <label htmlFor={`assignee-${incident.id}`}>Assigned To</label>

                  <select
                    id={`assignee-${incident.id}`}
                    value={incident.assignedToId ?? ""}
                    disabled={incident.status === "RESOLVED"}
                    onChange={(e) =>
                      handleAssignIncident(incident.id, Number(e.target.value))
                    }
                  >
                    <option value="">Unassigned</option>

                    {teamMembers.map((member) => (
                      <option key={member.id} value={member.id}>
                        {member.name} ({member.role})
                      </option>
                    ))}
                  </select>
                </div> : <div className="assignment-readonly"><span>Assigned to</span><strong>{incident.assignedToId == null ? "Unassigned" : teamMembers.find((member) => member.id === incident.assignedToId)?.name ?? `Team member #${incident.assignedToId}`}</strong></div>}

                {(userRole === "ADMIN" || userRole === "MANAGER") && <button
                  type="button"
                  onClick={() => void handleRecommendAssignee(incident)}
                  disabled={recommendationLoading}
                >
                  {recommendationLoading &&
                  recommendationIncidentId === incident.id
                    ? "Analyzing..."
                    : "Recommend Assignee (AI)"}
                </button>}

                {recommendationIncidentId === incident.id && (
                  <div className="ai-recommendation">
                    <h4>AI Assignment Recommendation</h4>

                    {recommendationLoading ? (
                      <p>AI is analyzing the incident and team skills...</p>
                    ) : (
                      <p className="recommendation-text">{recommendation}</p>
                    )}
                  </div>
                )}

                <button
                  type="button"
                  onClick={() => void handleResolveIncident(incident.id)}
                  disabled={resolutionLoading}
                >
                  {resolutionLoading && resolutionIncidentId === incident.id
                    ? "Generating Resolution..."
                    : "Generate AI guidance"}
                </button>

                {resolutionIncidentId === incident.id && (
                  <div className="ai-recommendation">
                    <h4>AI-generated resolution guidance</h4>
                    <p className="ai-guidance-note">Recommendations are advisory and require operator review. No changes are applied automatically.</p>

                    {resolutionLoading ? (
                      <p>
                        OpsPilot AI is analyzing the incident and searching the
                        knowledge base...
                      </p>
                    ) : (
                      <div className="recommendation-text ai-resolution-markdown">
                        <ReactMarkdown>{resolutionReport}</ReactMarkdown>
                      </div>
                    )}
                  </div>
                )}

                {recommendationIncidentId === incident.id && recommendation && <button
                  type="button"
                  onClick={() => void handleAcceptRecommendation(incident.id)}
                >
                  Accept Recommendation
                </button>}

                <button
                  type="button"
                  onClick={() => void handleViewActivity(incident.id)}
                >
                  {selectedIncidentId === incident.id
                    ? "Hide Activity"
                    : "View Activity"}
                </button>

                {selectedIncidentId === incident.id && (
                  <>
                    <div className="activity-timeline">
                      <h4>Activity Timeline</h4>

                      {activityLoading ? (
                        <p>Loading activity...</p>
                      ) : activities.length === 0 ? (
                        <p>No activity recorded yet.</p>
                      ) : (
                        <ol>
                          {activities.map((activity) => (
                            <li key={activity.id}>
                              <strong>
                                {activity.action.replace(/_/g, " ")}
                              </strong>
                              <p>{activity.description}</p>
                              <small>
                                {new Date(activity.createdAt).toLocaleString()}
                              </small>
                            </li>
                          ))}
                        </ol>
                      )}
                    </div>

                    <div className="activity-timeline incident-comments">
                      <h4>Comments</h4>

                      {commentLoading ? (
                        <p>Loading comments...</p>
                      ) : comments.length === 0 ? (
                        <p>No comments yet. Start the discussion.</p>
                      ) : (
                        <ol className="comment-list">
                          {comments.map((comment) => (
                            <li key={comment.id}>
                              <strong>{comment.authorName}</strong>
                              <p>{comment.content}</p>
                              <small>
                                {new Date(comment.createdAt).toLocaleString()}
                              </small>
                            </li>
                          ))}
                        </ol>
                      )}

                      <form
                        className="incident-comment-form"
                        onSubmit={(event) => {
                          event.preventDefault();
                          void handleAddComment(incident.id);
                        }}
                      >
                        <label htmlFor={`comment-${incident.id}`}>
                          Add a comment
                        </label>
                        <textarea
                          id={`comment-${incident.id}`}
                          value={commentText}
                          onChange={(event) =>
                            setCommentText(event.target.value)
                          }
                          placeholder="Share an update or investigation note..."
                          maxLength={5000}
                          rows={3}
                          required
                        />
                        <small>{commentText.length}/5000 characters</small>
                        {commentError && (
                          <p className="error">{commentError}</p>
                        )}
                        <button
                          type="submit"
                          disabled={commentSubmitting || !commentText.trim()}
                        >
                          {commentSubmitting ? "Posting..." : "Post Comment"}
                        </button>
                      </form>
                    </div>
                  </>
                )}
              </article>
            ))}
          </div>
        </section>
        {notificationPanelOpen && (
          <section className="notification-panel">
            <div className="notification-panel-header">
              <h2>Notifications</h2>

              {unreadNotificationCount > 0 && (
                <button
                  onClick={handleMarkAllNotificationsAsRead}
                  className="mark-all-read-button"
                >
                  Mark all as read
                </button>
              )}
            </div>

            {notificationError && (
              <p className="notification-error">{notificationError}</p>
            )}

            {notificationLoading && <p>Loading notifications...</p>}

            {!notificationLoading && notifications.length === 0 && (
              <p className="empty-notifications">No notifications yet.</p>
            )}

            {!notificationLoading &&
              notifications.map((notification) => (
                <div
                  key={notification.id}
                  className={`notification-item ${
                    notification.read ? "read" : "unread"
                  }`}
                >
                  <div>
                    <strong>{notification.title}</strong>
                    <p>{notification.message}</p>
                    <small>
                      {new Date(notification.createdAt).toLocaleString()}
                    </small>
                  </div>

                  {!notification.read && (
                    <button
                      onClick={() =>
                        handleMarkNotificationAsRead(notification.id)
                      }
                      className="mark-read-button"
                    >
                      Mark read
                    </button>
                  )}
                </div>
              ))}
          </section>
        )}
      </main>
    </div>
  );
}

function App() {
  const [theme, setTheme] = useState<"light" | "dark">(() => {
    const savedTheme = localStorage.getItem("opspilot-theme");
    return savedTheme === "dark" ? "dark" : "light";
  });

  useEffect(() => {
    const apiBaseUrl = import.meta.env.VITE_API_BASE_URL;
    if (!apiBaseUrl) return;

    // Wake the Render backend while the landing page is loading, before the user submits login.
    const controller = new AbortController();
    fetch(`${apiBaseUrl}/actuator/health/liveness`, {
      method: "GET",
      cache: "no-store",
      signal: controller.signal,
    }).catch(() => {
      // The login request will show a useful error if the backend is unavailable.
    });

    return () => controller.abort();
  }, []);

  useEffect(() => {
    document.documentElement.setAttribute("data-theme", theme);
    localStorage.setItem("opspilot-theme", theme);
  }, [theme]);

  function handleToggleTheme() {
    setTheme((current) => (current === "light" ? "dark" : "light"));
  }
  const [isAuthenticated, setIsAuthenticated] = useState(() =>
    Boolean(getAuthToken()),
  );
  const [authPage, setAuthPage] = useState<"landing" | "login" | "register">("landing");
  const [showAdminUsers, setShowAdminUsers] = useState(false);
  const [showAIAssistant, setShowAIAssistant] = useState(false);
  const currentUser = getCurrentUser();

  function handleLogout() {
    clearAuthSession();
    setIsAuthenticated(false);
    setAuthPage("landing");
    setShowAdminUsers(false);
  }

  if (!isAuthenticated) {
    if (authPage === "landing") {
      return (
        <LandingPage
          theme={theme}
          onToggleTheme={handleToggleTheme}
          onSignIn={() => setAuthPage("login")}
        />
      );
    }

    if (authPage === "register") {
      return (
        <Register
          onRegisterSuccess={() => setIsAuthenticated(true)}
          onSwitchToLogin={() => setAuthPage("login")}
        />
      );
    }

    return (
      <Login
        onLoginSuccess={() => setIsAuthenticated(true)}
        onSwitchToRegister={() => setAuthPage("register")}
        onBackToLanding={() => setAuthPage("landing")}
      />
    );
  }

  if (showAdminUsers && currentUser?.role === "ADMIN") {
    return (
      <AdminUsers
        onBack={() => setShowAdminUsers(false)}
        onLogout={handleLogout}
      />
    );
  }

  if (showAIAssistant) {
  return (
    <AIAssistant
      theme={theme}
      userRole={currentUser?.role ?? ""}
      onToggleTheme={handleToggleTheme}
      onBack={() => setShowAIAssistant(false)}
    />
  );
}
  return (
    <Dashboard
      onLogout={handleLogout}
      userRole={currentUser?.role ?? ""}
      onOpenAdminUsers={() => setShowAdminUsers(true)}
      onOpenAIAssistant={() => setShowAIAssistant(true)}
      userName={currentUser?.fullName ?? ""}
      theme={theme}
      onToggleTheme={handleToggleTheme}
    />
  );
}

export default App;
