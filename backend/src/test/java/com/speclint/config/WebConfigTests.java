package com.speclint.config;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

/** Checks only the shared web rules, so it loads no product controllers. */
@WebMvcTest(controllers = WebConfigTests.NoController.class)
@Import({ SecurityConfig.class, SpaWebConfig.class })
class WebConfigTests {

	static class NoController {
	}

	@Autowired
	private MockMvc mvc;

	@MockitoBean
	private OAuth2UserService<OidcUserRequest, OidcUser> googleUserService;

	@ParameterizedTest
	@ValueSource(strings = { "/index.html", "/reviews", "/reviews/42" })
	void servesTheReactShellToSignedOutVisitors(String path) throws Exception {
		mvc.perform(get(path)).andExpect(status().isOk()).andExpect(content().string(containsString("test-shell")));
	}

	@Test
	void missingAssetsReturnNotFound() throws Exception {
		mvc.perform(get("/assets/missing.js")).andExpect(status().isNotFound());
	}

	@Test
	void apiRejectsSignedOutVisitors() throws Exception {
		mvc.perform(get("/api/anything")).andExpect(status().isUnauthorized());
	}

	@Test
	@WithMockUser
	void unknownApiPathsNeverReturnTheReactShell() throws Exception {
		mvc.perform(get("/api/anything")).andExpect(status().isNotFound());
	}

}
