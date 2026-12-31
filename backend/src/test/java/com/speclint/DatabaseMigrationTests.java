package com.speclint;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import javax.sql.DataSource;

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

	@Autowired
	private DataSource dataSource;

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

	/** Uses its own schema, because the application's schema is already at the latest version. */
	@Test
	void savedReviewMigrationKeepsAccountsAndUsage() {
		jdbc.sql("DROP SCHEMA IF EXISTS upgrade_v4 CASCADE").update();
		migrateUpgradeSchemaTo("3");
		jdbc.sql("INSERT INTO upgrade_v4.app_user (google_subject) VALUES ('anna')").update();
		jdbc.sql("""
				INSERT INTO upgrade_v4.analysis_usage (user_id, started_at, finished_at)
				SELECT id, now(), now() FROM upgrade_v4.app_user
				""").update();
		List<String> accounts = rows("app_user");
		List<String> usage = rows("analysis_usage");

		migrateUpgradeSchemaTo("4");

		assertThat(rows("review")).isEmpty();
		assertThat(rows("app_user")).hasSize(1).isEqualTo(accounts);
		assertThat(rows("analysis_usage")).hasSize(1).isEqualTo(usage);
	}

	private void migrateUpgradeSchemaTo(String version) {
		Flyway.configure().dataSource(dataSource).schemas("upgrade_v4").target(version).load().migrate();
	}

	private List<String> rows(String table) {
		return jdbc.sql("SELECT entry::text FROM upgrade_v4." + table + " entry").query(String.class).list();
	}

}
