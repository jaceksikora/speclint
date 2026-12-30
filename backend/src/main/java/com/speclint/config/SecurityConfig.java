package com.speclint.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.CsrfConfigurer;
import org.springframework.security.config.annotation.web.configurers.RequestCacheConfigurer;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.logout.HttpStatusReturningLogoutSuccessHandler;

/**
 * The React shell is public; every API endpoint requires a Google sign-in and a server-side session.
 * All sign-in addresses live under /api/auth, so the React routes and the development proxy need no
 * special cases.
 */
@Configuration(proxyBeanMethods = false)
class SecurityConfig {

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http,
			OAuth2UserService<OidcUserRequest, OidcUser> googleUserService) throws Exception {
		return http
			.authorizeHttpRequests(authorize -> authorize
				.requestMatchers("/api/**").authenticated()
				.anyRequest().permitAll())
			.exceptionHandling(exceptions -> exceptions
				.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
			// The React app decides where to go after sign-in, so rejected API calls are not remembered.
			.requestCache(RequestCacheConfigurer::disable)
			.csrf(CsrfConfigurer::spa)
			.oauth2Login(login -> login
				.loginPage("/sign-in")
				.authorizationEndpoint(endpoint -> endpoint.baseUri("/api/auth/login"))
				.redirectionEndpoint(endpoint -> endpoint.baseUri("/api/auth/callback/*"))
				.userInfoEndpoint(endpoint -> endpoint.oidcUserService(googleUserService))
				.defaultSuccessUrl("/", true)
				.failureUrl("/sign-in?error"))
			.logout(logout -> logout
				.logoutUrl("/api/auth/logout")
				.logoutSuccessHandler(new HttpStatusReturningLogoutSuccessHandler(HttpStatus.NO_CONTENT)))
			.build();
	}

}
