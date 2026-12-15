package opspilot_backend.auth.config;

import java.io.IOException;
import java.time.Clock;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.MediaType;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Small, bounded per-process rate limiter for authentication and expensive AI APIs.
 * For multi-instance deployments, replace with a shared store such as Redis.
 */
public final class ApiRateLimitFilter extends OncePerRequestFilter {
    private static final int MAX_TRACKED_KEYS = 10_000;
    private static final long WINDOW_MILLIS = 60_000L;

    private final Clock clock;
    private final Map<String, Window> windows = new LinkedHashMap<>(128, 0.75f, true);

    public ApiRateLimitFilter() {
        this(Clock.systemUTC());
    }

    ApiRateLimitFilter(Clock clock) {
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !"POST".equalsIgnoreCase(request.getMethod())
                || policyFor(request.getRequestURI()) == null;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        Policy policy = policyFor(request.getRequestURI());
        String clientAddress = request.getRemoteAddr();
        String key = policy.name() + ":" + clientAddress;
        long now = clock.millis();

        synchronized (windows) {
            Window window = windows.get(key);
            if (window == null || now - window.startedAt() >= WINDOW_MILLIS || now < window.startedAt()) {
                window = new Window(now, 0);
            }

            if (window.requests() >= policy.limit()) {
                long retryAfterSeconds = Math.max(1,
                        (window.startedAt() + WINDOW_MILLIS - now + 999) / 1000);
                response.setStatus(429);
                response.setHeader("Retry-After", Long.toString(retryAfterSeconds));
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.getWriter().write("{\"error\":\"Too many requests. Please try again later.\"}");
                windows.put(key, window);
                return;
            }

            windows.put(key, new Window(window.startedAt(), window.requests() + 1));
            if (windows.size() > MAX_TRACKED_KEYS) {
                Iterator<String> iterator = windows.keySet().iterator();
                if (iterator.hasNext()) {
                    iterator.next();
                    iterator.remove();
                }
            }
        }

        filterChain.doFilter(request, response);
    }

    private Policy policyFor(String path) {
        if ("/api/auth/login".equals(path)) {
            return new Policy("login", 5);
        }
        if ("/api/auth/register".equals(path)) {
            return new Policy("register", 5);
        }
        if (path.startsWith("/api/ai/resolve/")
                || "/api/ai/diagnose".equals(path)
                || "/api/ai/recommend-assignee".equals(path)
                || "/api/ai/test-embedding".equals(path)
                || "/api/knowledge/ask".equals(path)
                || "/api/knowledge/search".equals(path)
                || "/api/knowledge/documents".equals(path)) {
            return new Policy("ai", 10);
        }
        return null;
    }

    private record Policy(String name, int limit) { }
    private record Window(long startedAt, int requests) { }
}
