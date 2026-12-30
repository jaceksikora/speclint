package com.speclint.account;

import java.util.List;

import org.springframework.dao.DataAccessException;
import org.springframework.security.oauth2.client.oidc.userinfo.OidcUserRequest;
import org.springframework.security.oauth2.client.userinfo.OAuth2UserService;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.oidc.OidcIdToken;
import org.springframework.security.oauth2.core.oidc.user.DefaultOidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.oidc.user.OidcUserAuthority;
import org.springframework.stereotype.Service;

/**
 * Completes a Google sign-in. The verified ID token already contains the email, so no extra call to
 * Google is needed.
 */
@Service
class GoogleUserService implements OAuth2UserService<OidcUserRequest, OidcUser> {

	private final AccountService accounts;

	GoogleUserService(AccountService accounts) {
		this.accounts = accounts;
	}

	@Override
	public OidcUser loadUser(OidcUserRequest request) {
		OidcIdToken idToken = request.getIdToken();
		try {
			accounts.findOrCreate(idToken.getSubject());
		}
		catch (DataAccessException ex) {
			// Sends the user back to the sign-in page with a message instead of a server error.
			throw new OAuth2AuthenticationException(new OAuth2Error("account_unavailable"), ex);
		}
		return new DefaultOidcUser(List.of(new OidcUserAuthority(idToken)), idToken);
	}

}
