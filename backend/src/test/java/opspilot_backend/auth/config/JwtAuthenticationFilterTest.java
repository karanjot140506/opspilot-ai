package opspilot_backend.auth.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import opspilot_backend.auth.service.CustomUserDetailsService;
import opspilot_backend.auth.service.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void rejectsValidTokenForDisabledUser() throws Exception {
        TestableJwtAuthenticationFilter filter = new TestableJwtAuthenticationFilter(
                jwtService, userDetailsService);
        UserDetails disabledUser = User.withUsername("disabled@example.test")
                .password("irrelevant")
                .authorities("ROLE_ENGINEER")
                .disabled(true)
                .build();
        when(jwtService.extractEmail("token")).thenReturn("disabled@example.test");
        when(userDetailsService.loadUserByUsername("disabled@example.test"))
                .thenReturn(disabledUser);

        TestFilterChain chain = new TestFilterChain();
        filter.run(requestWithToken(), new MockHttpServletResponse(), chain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertTrue(chain.called);
        verify(jwtService, never()).isTokenValid("token", "disabled@example.test");
    }

    @Test
    void authenticatedAuthoritiesContinueToComeFromCurrentUserDetails() throws Exception {
        TestableJwtAuthenticationFilter filter = new TestableJwtAuthenticationFilter(
                jwtService, userDetailsService);
        UserDetails manager = User.withUsername("manager@example.test")
                .password("irrelevant")
                .authorities("ROLE_MANAGER")
                .build();
        when(jwtService.extractEmail("token")).thenReturn("manager@example.test");
        when(userDetailsService.loadUserByUsername("manager@example.test"))
                .thenReturn(manager);
        when(jwtService.isTokenValid("token", "manager@example.test"))
                .thenReturn(true);

        filter.run(requestWithToken(), new MockHttpServletResponse(), new TestFilterChain());

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(authentication);
        assertTrue(authentication.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_MANAGER")));
    }

    private MockHttpServletRequest requestWithToken() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader("Authorization", "Bearer token");
        return request;
    }

    private static class TestableJwtAuthenticationFilter extends JwtAuthenticationFilter {
        TestableJwtAuthenticationFilter(
                JwtService jwtService,
                CustomUserDetailsService userDetailsService) {
            super(jwtService, userDetailsService);
        }

        void run(MockHttpServletRequest request,
                 MockHttpServletResponse response,
                 FilterChain chain) throws ServletException, IOException {
            doFilterInternal(request, response, chain);
        }
    }

    private static class TestFilterChain implements FilterChain {
        private boolean called;

        @Override
        public void doFilter(jakarta.servlet.ServletRequest request,
                             jakarta.servlet.ServletResponse response) {
            called = true;
        }
    }
}
