package com.speclint.account;

import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;

/** Owns the application account behind each Google sign-in. */
@Service
public class AccountService {

	private final JdbcClient jdbc;

	AccountService(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/**
	 * Returns the account ID for a Google user, creating the account on first sign-in. A single
	 * statement keeps simultaneous first sign-ins from failing or creating duplicates.
	 */
	public long findOrCreate(String googleSubject) {
		return jdbc.sql("""
				INSERT INTO app_user (google_subject) VALUES (:subject)
				ON CONFLICT (google_subject) DO UPDATE SET google_subject = EXCLUDED.google_subject
				RETURNING id
				""")
			.param("subject", googleSubject)
			.query(Long.class)
			.single();
	}

}
