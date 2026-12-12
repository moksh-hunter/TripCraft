package com.tripcraft.account;

import jakarta.servlet.DispatcherType;
import java.time.Clock;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.WebAuthenticationDetails;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration(proxyBeanMethods = false)
@Profile({"mysql", "mysql-test"})
class AccountSecurity {
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    UserDetailsService accountDetails(UserAccountRepository users) {
        return email -> {
            try {
                return users.findByNormalizedEmail(UserAccount.normalizeEmail(email))
                        .filter(user -> user.passwordHash().matches("\\$2[aby]\\$(1[0-4])\\$[./A-Za-z0-9]{53}"))
                        .map(AccountPrincipal::new)
                        .orElseThrow(() -> new UsernameNotFoundException("Sign-in unavailable"));
            } catch (IllegalArgumentException error) {
                throw new UsernameNotFoundException("Sign-in unavailable");
            }
        };
    }

    @Bean
    AuthenticationManager authenticationManager(UserDetailsService accounts, PasswordEncoder encoder) {
        var dao = new DaoAuthenticationProvider(accounts);
        dao.setPasswordEncoder(encoder);
        var throttle = new LoginThrottle(Clock.systemUTC());
        return new ProviderManager(new AuthenticationProvider() {
            @Override
            public Authentication authenticate(Authentication request) {
                String identifier;
                try {
                    identifier = UserAccount.normalizeEmail(request.getName());
                } catch (IllegalArgumentException error) {
                    identifier = "";
                }
                String source = request.getDetails() instanceof WebAuthenticationDetails details
                        ? details.getRemoteAddress() : "unknown";
                throttle.attempt(source, identifier);
                if (!(request.getCredentials() instanceof String password) || !PasswordRules.fitsBcrypt(password)) {
                    throw new BadCredentialsException("Sign-in unavailable");
                }
                Authentication result = dao.authenticate(request);
                throttle.authenticated(identifier);
                return result;
            }

            @Override
            public boolean supports(Class<?> type) {
                return UsernamePasswordAuthenticationToken.class.isAssignableFrom(type);
            }
        });
    }

    @Bean
    SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    HttpSessionEventPublisher sessionEvents() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain accountChain(HttpSecurity http, AuthenticationManager manager, SessionRegistry sessions)
            throws Exception {
        return http.authenticationManager(manager)
                .headers(BrowserHeaders::configure)
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(DispatcherType.ERROR).permitAll()
                        .requestMatchers("/trips", "/trips/**", "/account", "/account/**",
                                "/group-invitations", "/group-invitations/**", "/notifications", "/notifications/**").authenticated()
                        .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/liveness",
                                "/actuator/health/readiness").permitAll()
                        .requestMatchers("/", "/sample-itinerary", "/login", "/register", "/error",
                                "/offline.html", "/manifest.webmanifest", "/tripcraft-sw.js",
                                "/css/**", "/js/**", "/images/**", "/fonts/**", "/licenses/**").permitAll()
                        .anyRequest().denyAll())
                .requestCache(AbstractHttpConfigurer::disable)
                .formLogin(form -> form.loginPage("/login").usernameParameter("email")
                        .defaultSuccessUrl("/trips", true).failureUrl("/login?error"))
                .logout(logout -> logout.logoutSuccessUrl("/login?logout").deleteCookies("JSESSIONID")
                        .addLogoutHandler((request, response, authentication) ->
                                response.setHeader("Clear-Site-Data", "\"storage\"")))
                .sessionManagement(session -> {
                    session.sessionFixation().changeSessionId();
                    session.maximumSessions(8).expiredUrl("/login?expired").sessionRegistry(sessions);
                })
                .build();
    }
}
