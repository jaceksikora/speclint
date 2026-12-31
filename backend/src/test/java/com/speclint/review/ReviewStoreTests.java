package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.speclint.TestcontainersConfiguration;
import com.speclint.account.AccountService;
import com.speclint.review.AnalysisOutcome.Evaluated;
import com.speclint.review.AnalysisOutcome.Evaluation;
import com.speclint.review.AnalysisOutcome.Finding;
import com.speclint.review.ReviewDraft.Versions;
import com.speclint.review.SavedReview.SavedRuleResult;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

/** Saving, reading and deleting with a real database. */
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@SpringBootTest
class ReviewStoreTests {

	private static final Instant NOON = Instant.parse("2027-01-05T12:00:00Z");

	private static final Versions VERSIONS = new Versions("test-model", "prompt-1", "rules-1", "scoring-1");

	private static final List<String> TABLES = List.of("finding", "rule_result", "review_version", "review");

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private AccountService accounts;

	@Autowired
	private ReviewStore store;

	@Autowired
	private HikariDataSource dataSource;

	/** Not used here. The same replacements as in ReviewTests let both classes share one application. */
	@MockitoBean
	private StoryAnalyzer analyzer;

	@MockitoBean
	private Clock clock;

	private long anna;

	@BeforeEach
	@AfterEach
	void reset() {
		this.jdbc.sql("DROP TABLE IF EXISTS review_reference").update();
		TABLES.forEach(table -> this.jdbc.sql("DELETE FROM " + table).update());
		this.anna = this.accounts.findOrCreate("anna");
	}

	@Test
	void readsBackWhatWasSaved() {
		ReviewDraft draft = draft(scored(new Finding("First.", "Fix 1."), new Finding("Second.", "Fix 2.")));

		this.store.save(draft);

		SavedReview saved = this.store.find(this.anna, draft.reviewId()).orElseThrow();
		assertThat(saved.id()).isEqualTo(draft.reviewId());
		assertThat(saved.status()).isEqualTo(ReviewStatus.NEW);
		assertThat(saved.createdAt()).isEqualTo(NOON);
		assertThat(saved.score()).isEqualTo(90);
		assertThat(saved.versions()).isEqualTo(VERSIONS);
		assertThat(saved.rules()).isEqualTo(draft.review()
			.rules()
			.stream()
			.map(result -> new SavedRuleResult(result.rule().id(), result.rule().title(), result.rule().severity(),
					result.status(), result.penalty(), result.findings()))
			.toList());
		assertThat(saved.rules()).hasSize(10);
		assertThat(saved.rules().get(1).findings()).extracting(Finding::explanation).containsExactly("First.", "Second.");
	}

	/** Otherwise several simultaneous reads could use up the pool and wait for each other. */
	@Test
	void readsAReviewWithOneConnection() throws Exception {
		ReviewDraft draft = draft(scored(new Finding("First.", "Fix 1.")));
		this.store.save(draft);
		long timeout = this.dataSource.getConnectionTimeout();
		List<Connection> taken = new ArrayList<>();
		try {
			while (taken.size() < this.dataSource.getMaximumPoolSize() - 1) {
				taken.add(this.dataSource.getConnection());
			}
			this.dataSource.setConnectionTimeout(250);

			assertThat(this.store.find(this.anna, draft.reviewId())).isPresent();
		}
		finally {
			this.dataSource.setConnectionTimeout(timeout);
			for (Connection connection : taken) {
				connection.close();
			}
		}
	}

	@Test
	void aFailureWhileWritingFindingsLeavesNothingBehind() {
		// PostgreSQL refuses the null character in the second finding, after most of the review is written.
		ReviewDraft draft = draft(scored(new Finding("First.", "Fix 1."), new Finding("Second.", "\0")));

		assertThatThrownBy(() -> this.store.save(draft)).isInstanceOf(DataAccessException.class);

		assertThat(TABLES).allSatisfy(table -> assertThat(count(table)).isZero());
	}

	@Test
	void savingTheSameReviewTwiceChangesNothing() {
		ReviewDraft draft = draft(scored(new Finding("First.", "Fix 1.")));
		this.store.save(draft);

		this.store.save(new ReviewDraft(draft.reviewId(), this.anna, NOON.plusSeconds(60),
				scored(new Finding("Changed.", "Changed."), new Finding("Added.", "Added.")), VERSIONS));

		assertThat(count("review")).isEqualTo(1);
		assertThat(count("review_version")).isEqualTo(1);
		assertThat(count("rule_result")).isEqualTo(10);
		assertThat(count("finding")).isEqualTo(1);
		SavedReview saved = this.store.find(this.anna, draft.reviewId()).orElseThrow();
		assertThat(saved.createdAt()).isEqualTo(NOON);
		assertThat(saved.rules().get(1).findings()).containsExactly(new Finding("First.", "Fix 1."));
	}

	@Test
	void anotherAccountFindsNothing() {
		ReviewDraft draft = draft(scored(new Finding("First.", "Fix 1.")));
		this.store.save(draft);

		assertThat(this.store.find(this.accounts.findOrCreate("ben"), draft.reviewId())).isEmpty();
		assertThat(this.store.find(this.anna, UUID.randomUUID())).isEmpty();
		assertThat(this.store.find(this.anna, draft.reviewId())).isPresent();
	}

	@Test
	void deletesEveryVersionOfAReview() {
		ReviewDraft draft = draft(scored(new Finding("First.", "Fix 1.")));
		this.store.save(draft);
		// The application can't add a second version yet.
		this.jdbc.sql("""
				WITH version AS (
				    INSERT INTO review_version (review_id, version_number, score, model, prompt_version,
				                                rule_set_version, scoring_version, created_at)
				    SELECT review_id, 2, score, model, prompt_version, rule_set_version, scoring_version, created_at
				    FROM review_version
				    RETURNING id
				), rule AS (
				    INSERT INTO rule_result (version_id, rule_id, severity, status, penalty)
				    SELECT version.id, rule_id, severity, status, penalty FROM rule_result, version
				)
				INSERT INTO finding (version_id, rule_id, position, explanation, recommendation)
				SELECT version.id, rule_id, position, explanation, recommendation FROM finding, version
				""").update();
		assertThat(TABLES).extracting(this::count).containsExactly(2L, 20L, 2L, 1L);

		assertThat(this.store.delete(this.anna, draft.reviewId())).isTrue();

		assertThat(TABLES).allSatisfy(table -> assertThat(count(table)).isZero());
	}

	@Test
	void aFailureWhileDeletingKeepsTheWholeReview() {
		ReviewDraft draft = draft(scored(new Finding("First.", "Fix 1.")));
		this.store.save(draft);
		SavedReview before = this.store.find(this.anna, draft.reviewId()).orElseThrow();
		// PostgreSQL then refuses the last delete, after everything under the review is gone.
		this.jdbc.sql("CREATE TABLE review_reference (review_id UUID REFERENCES review (id))").update();
		this.jdbc.sql("INSERT INTO review_reference SELECT id FROM review").update();

		assertThatThrownBy(() -> this.store.delete(this.anna, draft.reviewId()))
			.isInstanceOf(DataAccessException.class);

		assertThat(TABLES).extracting(this::count).containsExactly(1L, 10L, 1L, 1L);
		assertThat(this.store.find(this.anna, draft.reviewId())).contains(before);
	}

	@Test
	void keepsTheStoredSeverityAndPenaltyWhenTheRulesChange() {
		ReviewDraft draft = draft(scored(new Finding("First.", "Fix 1.")));
		this.store.save(draft);
		assertThat(Rule.SPEC_002.severity()).isEqualTo(Severity.MEDIUM);
		this.jdbc.sql("UPDATE rule_result SET severity = 'HIGH', penalty = 15 WHERE rule_id = 'SPEC-002'").update();

		SavedRuleResult saved = this.store.find(this.anna, draft.reviewId()).orElseThrow().rules().get(1);

		assertThat(saved.ruleId()).isEqualTo("SPEC-002");
		assertThat(saved.severity()).isEqualTo(Severity.HIGH);
		assertThat(saved.penalty()).isEqualTo(15);
	}

	@Test
	void savesAnAiAnswerWithANullCharacter() {
		String evaluations = Stream.of(Rule.values())
			.map(rule -> "\"" + rule.id() + "\": " + (rule == Rule.SPEC_002
					? "{\"findings\": [{\"explanation\": \"A \\u0000problem.\", \"recommendation\": \"A fix.\\u0000\"}], "
							+ "\"status\": \"FAILED\"}"
					: "{\"findings\": [], \"status\": \"PASSED\"}"))
			.collect(Collectors.joining(", "));
		Evaluated analysis = (Evaluated) AnalysisParser
			.parse("{\"analyzable\": true, \"rejectionReason\": null, \"evaluations\": {" + evaluations + "}}");
		ReviewDraft draft = draft(Scorer.score(analysis));

		this.store.save(draft);

		assertThat(this.store.find(this.anna, draft.reviewId()).orElseThrow().rules().get(1).findings())
			.containsExactly(new Finding("A problem.", "A fix."));
	}

	private long count(String table) {
		return this.jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
	}

	private ReviewDraft draft(ScoredReview review) {
		return new ReviewDraft(UUID.randomUUID(), this.anna, NOON, review, VERSIONS);
	}

	/** Fails only SPEC-002, with the given findings. SPEC-008 doesn't apply. */
	private static ScoredReview scored(Finding... findings) {
		Map<Rule, Evaluation> evaluations = new EnumMap<>(Rule.class);
		for (Rule rule : Rule.values()) {
			evaluations.put(rule, new Evaluation(
					rule == Rule.SPEC_008 ? RuleStatus.NOT_APPLICABLE : RuleStatus.PASSED, List.of()));
		}
		evaluations.put(Rule.SPEC_002, new Evaluation(RuleStatus.FAILED, List.of(findings)));
		return Scorer.score(new Evaluated(evaluations));
	}

}
