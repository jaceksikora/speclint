package com.speclint.account;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import com.speclint.TestcontainersConfiguration;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.SpringBootTest.WebEnvironment;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.core.OAuth2AccessToken;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.test.web.servlet.MockMvc;

/** Uses simulated Google users; nothing here contacts Google. */
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@SpringBootTest(webEnvironment = WebEnvironment.RANDOM_PORT,
		properties = { "spring.security.oauth2.client.registration.google.client-id=test-client",
				"spring.security.oauth2.client.registration.google.client-secret=test-secret" })
class GoogleSignInTests {

	@Autowired
	private MockMvc mvc;

	@Autowired
	private GoogleUserService googleUsers;

	@Autowired
	private AccountService accounts;

	@Autowired
	private ClientRegistrationRepository registrations;

	@Autowired
	private JdbcClient jdbc;

	@LocalServerPort
	private int port;

	@Test
	void currentUserIsRejectedWhenSignedOut() throws Exception {
		mvc.perform(get("/api/me")).andExpect(status().isUnauthorized());
	}

	@Test
	void currentUserReturnsOnlyTheAccountIdAndEmail() throws Exception {
		String subject = newSubject();
		signIn(subject);
		long accountId = accounts.findOrCreate(subject);

		expectCurrentUser(subject, accountId);
		signIn(subject);
		expectCurrentUser(subject, accountId);

		String other = newSubject();
		signIn(other);
		assertThat(accounts.findOrCreate(other)).isNotEqualTo(accountId);
		expectCurrentUser(other, accounts.findOrCreate(other));
	}

	@Test
	void signingOutEndsTheSession() throws Exception {
		MockHttpSession session = new MockHttpSession();
		mvc.perform(get("/api/me").session(session).with(oidcLogin())).andExpect(status().isOk());
		Cookie csrf = mvc.perform(get("/api/me").session(session))
			.andExpect(status().isOk())
			.andReturn()
			.getResponse()
			.getCookie("XSRF-TOKEN");
		assertThat(csrf).isNotNull();

		// The same exchange as in the browser: the cookie value comes back in a header.
		mvc.perform(post("/api/auth/logout").session(session).cookie(csrf).header("X-XSRF-TOKEN", csrf.getValue()))
			.andExpect(status().isNoContent());

		assertThat(session.isInvalid()).isTrue();
	}

	@Test
	void changesWithoutACsrfTokenAreRejected() throws Exception {
		MockHttpSession session = new MockHttpSession();
		mvc.perform(post("/api/auth/logout").session(session).with(oidcLogin())).andExpect(status().isForbidden());
		assertThat(session.isInvalid()).isFalse();
	}

	@Test
	void cancellingAtGoogleReturnsToTheSignInPage() throws Exception {
		mvc.perform(get("/api/auth/callback/google").param("error", "access_denied").param("state", "unknown"))
			.andExpect(redirectedUrl("/sign-in?error"));
	}

	@Test
	void repeatedSignInsReuseOneAccount() {
		String subject = newSubject();

		OidcUser user = signIn(subject);
		signIn(subject);

		assertThat(user.getEmail()).isEqualTo("analyst@example.com");
		assertThat(countAccounts(subject)).isEqualTo(1);
	}

	@Test
	void differentGoogleUsersGetSeparateAccounts() {
		String first = newSubject();
		String second = newSubject();

		signIn(first);
		signIn(second);

		assertThat(accounts.findOrCreate(first)).isNotEqualTo(accounts.findOrCreate(second));
	}

	@Test
	void simultaneousFirstSignInsCreateOneAccount() throws Exception {
		String subject = newSubject();
		List<Callable<Long>> signIns = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			signIns.add(() -> accounts.findOrCreate(subject));
		}

		List<Long> ids = new ArrayList<>();
		try (var executor = Executors.newFixedThreadPool(signIns.size())) {
			for (Future<Long> result : executor.invokeAll(signIns)) {
				ids.add(result.get());
			}
		}

		assertThat(ids).hasSize(8).containsOnly(ids.getFirst());
		assertThat(countAccounts(subject)).isEqualTo(1);
	}

	/** Uses the real server, because the proxy headers and the session cookie depend on it. */
	@Test
	void signInBehindAnHttpsProxyUsesAnHttpsReturnAddressAndASecureCookie() throws Exception {
		HttpRequest request = HttpRequest
			.newBuilder(URI.create("http://localhost:" + port + "/api/auth/login/google"))
			.header("X-Forwarded-Proto", "https")
			.header("X-Forwarded-Host", "speclint.example")
			.build();

		HttpResponse<Void> response;
		try (HttpClient client = HttpClient.newHttpClient()) {
			response = client.send(request, HttpResponse.BodyHandlers.discarding());
		}

		assertThat(response.statusCode()).isBetween(300, 399);
		String location = URLDecoder.decode(response.headers().firstValue("Location").orElseThrow(),
				StandardCharsets.UTF_8);
		assertThat(location).startsWith("https://accounts.google.com/")
			.contains("redirect_uri=https://speclint.example/api/auth/callback/google")
			.contains("scope=openid email profile&");
		assertThat(response.headers().allValues("Set-Cookie")).filteredOn(value -> value.startsWith("JSESSIONID"))
			.singleElement()
			.asString()
			.contains("Secure", "HttpOnly", "SameSite=Lax");
	}

	private void expectCurrentUser(String subject, long accountId) throws Exception {
		mvc.perform(get("/api/me")
			.with(oidcLogin().idToken(token -> token.subject(subject).claim("email", "analyst@example.com"))))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.accountId").value(accountId))
			.andExpect(jsonPath("$.email").value("analyst@example.com"))
			.andExpect(jsonPath("$.length()").value(2));
	}

	private OidcUser signIn(String subject) {
		Instant now = Instant.now();
		OidcIdToken idToken = OidcIdToken.withTokenValue("id-token")
			.subject(subject)
			.claim("email", "analyst@example.com")
			.issuedAt(now)
			.expiresAt(now.plusSeconds(60))
			.build();
		OAuth2AccessToken accessToken = new OAuth2AccessToken(OAuth2AccessToken.TokenType.BEARER, "access-token", now,
				now.plusSeconds(60));
		return googleUsers
			.loadUser(new OidcUserRequest(registrations.findByRegistrationId("google"), accessToken, idToken));
	}

	private long countAccounts(String subject) {
		return jdbc.sql("SELECT count(*) FROM app_user WHERE google_subject = :subject")
			.param("subject", subject)
			.query(Long.class)
			.single();
	}

	private static String newSubject() {
		return "test-" + UUID.randomUUID();
	}

}
