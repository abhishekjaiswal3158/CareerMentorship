package com.ats.config;

import com.ats.auth.AuthProperties;
import com.ats.auth.service.ProviderSignInService;
import com.ats.common.exception.ApiException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.ClientRegistrations;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.context.NullSecurityContextRepository;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Sign-in with Keycloak or any other OpenID Connect service, done by Spring Security.
 * Google has its own window, see GoogleSignInService.
 * A new service needs only settings: see app.auth.providers in application.yml.
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class ProviderSignInConfig {

    private static final String BASE = "/api/v1/auth/oauth2";
    private static final String CHALLENGE = "techcounsel.challenge";

    private final AuthProperties properties;
    private final ProviderSignInService signIn;

    /** Reads a service's addresses the first time they are needed, so the site starts even if the service is down. */
    @Bean
    public ClientRegistrationRepository clientRegistrationRepository() {
        Map<String, ClientRegistration> loaded = new ConcurrentHashMap<>();
        return id -> properties.provider(id)
            .map(provider -> loaded.computeIfAbsent(id, key -> register(key, provider)))
            .orElse(null);
    }

    private static ClientRegistration register(String id, AuthProperties.Provider provider) {
        ClientRegistration.Builder builder = ClientRegistrations.fromIssuerLocation(provider.getIssuerUri().trim())
            .registrationId(id)
            .clientId(provider.getClientId().trim())
            .clientName(provider.getName())
            .redirectUri("{baseUrl}" + BASE + "/callback/{registrationId}")
            .scope("openid", "profile", "email");
        if (provider.getClientSecret().isBlank()) {
            builder.clientAuthenticationMethod(ClientAuthenticationMethod.NONE);
        } else {
            builder.clientSecret(provider.getClientSecret().trim());
        }
        return builder.build();
    }

    @Bean
    @Order(1)
    public SecurityFilterChain providerSignInChain(HttpSecurity http, ClientRegistrationRepository services)
            throws Exception {
        return http
            .securityMatcher(BASE + "/**")
            .csrf(csrf -> csrf.disable())
            .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
            .authorizeHttpRequests(auth -> auth.anyRequest().denyAll())
            .addFilterBefore((request, response, chain) -> checkService(request, response, chain, services),
                 OAuth2AuthorizationRequestRedirectFilter.class)
            .oauth2Login(login -> login
                .loginPage(properties.getFrontendUrl() + "/login")
                .clientRegistrationRepository(services)
                .authorizedClientRepository(new ForgetTokens())
                .authorizationEndpoint(start -> start.authorizationRequestResolver(resolver(services)))
                .redirectionEndpoint(back -> back.baseUri(BASE + "/callback/*"))
                .successHandler(this::finish)
                .failureHandler((request, response, ex) -> {
                    log.warn("Sign-in with a provider failed: {}", ex.getMessage());
                    leave(request, response, "error=failed");
                }))
            .build();
    }

    /** Sends people back to the login page, not to an error text, when a service is unknown or cannot be reached. */
    private void checkService(ServletRequest servletRequest, ServletResponse response, FilterChain chain,
                              ClientRegistrationRepository services) throws IOException, ServletException {
        HttpServletRequest request = (HttpServletRequest) servletRequest;
        String path = request.getRequestURI();
        try {
            if (services.findByRegistrationId(path.substring(path.lastIndexOf('/') + 1)) == null) {
                leave(request, (HttpServletResponse) response, "error=failed");
                return;
            }
        } catch (RuntimeException ex) {
            log.error("Could not reach a sign-in service: {}", ex.getMessage());
            leave(request, (HttpServletResponse) response, "error=failed");
            return;
        }
        chain.doFilter(request, response);
    }

    /** Remembers the browser's challenge, so only the browser that started can finish the sign-in. */
    private OAuth2AuthorizationRequestResolver resolver(ClientRegistrationRepository services) {
        DefaultOAuth2AuthorizationRequestResolver standard =
            new DefaultOAuth2AuthorizationRequestResolver(services, BASE + "/start");
        standard.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce()
            // Lets people on a shared computer choose their own account
            .andThen(request -> request.additionalParameters(more -> more.put("prompt", "select_account"))));
        return new OAuth2AuthorizationRequestResolver() {
            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
                return remember(request, standard.resolve(request));
            }

            @Override
            public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String id) {
                return remember(request, standard.resolve(request, id));
            }

            private OAuth2AuthorizationRequest remember(HttpServletRequest request, OAuth2AuthorizationRequest made) {
                String challenge = request.getParameter("challenge");
                if (made == null || challenge == null || !challenge.matches("[A-Za-z0-9_-]{43}")) {
                    return null;
                }
                request.getSession().setAttribute(CHALLENGE, challenge);
                return made;
            }
        };
    }

    private void finish(HttpServletRequest request, HttpServletResponse response, Authentication authentication)
            throws IOException {
        HttpSession session = request.getSession(false);
        Object challenge = session == null ? null : session.getAttribute(CHALLENGE);
        if (challenge == null || !(authentication instanceof OAuth2AuthenticationToken token)
                || !(token.getPrincipal() instanceof OidcUser person)) {
            leave(request, response, "error=failed");
            return;
        }
        try {
            String code = signIn.signIn(token.getAuthorizedClientRegistrationId(), person, challenge.toString());
            leave(request, response, "code=" + code);
        } catch (ApiException ex) {
            leave(request, response, "error=email");
        }
    }

    /** The result goes after the # sign, which browsers never send to servers or write in server logs. */
    private void leave(HttpServletRequest request, HttpServletResponse response, String result) throws IOException {
        HttpSession session = request.getSession(false);
        if (session != null) {
            session.invalidate();
        }
        response.sendRedirect(properties.getFrontendUrl() + "/login#" + result);
    }

    /** We only need to know who the person is, so the service's own tokens are not kept. */
    private static final class ForgetTokens implements OAuth2AuthorizedClientRepository {
        @Override
        public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String id, Authentication principal,
                                                                       HttpServletRequest request) {
            return null;
        }

        @Override
        public void saveAuthorizedClient(OAuth2AuthorizedClient client, Authentication principal,
                                         HttpServletRequest request, HttpServletResponse response) {
        }

        @Override
        public void removeAuthorizedClient(String id, Authentication principal, HttpServletRequest request,
                                           HttpServletResponse response) {
        }
    }
}
