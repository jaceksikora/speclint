package com.speclint;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.simple.JdbcClient;

/** Starts the full application against a real PostgreSQL container. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DatabaseMigrationTests {

	@Autowired
	private Flyway flyway;

	@Autowired
	private JdbcClient jdbc;

	@Test
	void runsOnTheSupportedPostgresVersion() {
		assertThat(jdbc.sql("SHOW server_version").query(String.class).single()).startsWith("18");
	}

	@Test
	void appliesAllMigrations() {
		assertThat(flyway.info().applied()).isNotEmpty();
		assertThat(flyway.info().pending()).isEmpty();
		assertThat(jdbc.sql("SELECT count(*) FROM flyway_schema_history WHERE version = '1' AND success")
			.query(Long.class).single()).isEqualTo(1);
	}

	@Test
	void baselineMigrationTakesEffect() {
		assertThat(jdbc.sql("SELECT obj_description('public'::regnamespace, 'pg_namespace')")
			.query(String.class).single()).isEqualTo("SpecLint application schema");
	}

}
