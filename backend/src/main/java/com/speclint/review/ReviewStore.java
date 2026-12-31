package com.speclint.review;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.speclint.review.AnalysisOutcome.Finding;
import com.speclint.review.SavedReview.SavedRuleResult;
import com.speclint.review.ScoredReview.RuleResult;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

/** Saves reviews, and reads, updates and deletes them for their owner. Each of these filters by account. */
@Component
class ReviewStore {

	/** With the wait for a connection, a save ends well before the user may start another analysis. */
	static final int SAVE_TIMEOUT_SECONDS = 5;

	private final JdbcClient jdbc;

	ReviewStore(JdbcClient jdbc) {
		this.jdbc = jdbc;
	}

	/** Saves the whole review or nothing. A review ID that is already saved stays as it is. */
	@Transactional(timeout = SAVE_TIMEOUT_SECONDS)
	void save(ReviewDraft draft) {
		OffsetDateTime createdAt = draft.createdAt().atOffset(ZoneOffset.UTC);
		// A parallel save of the same ID waits here until the first one ends.
		int added = this.jdbc.sql("""
				INSERT INTO review (id, user_id, created_at) VALUES (:id, :user, :createdAt)
				ON CONFLICT (id) DO NOTHING
				""")
			.param("id", draft.reviewId())
			.param("user", draft.accountId())
			.param("createdAt", createdAt)
			.update();
		if (added == 0) {
			return;
		}
		long versionId = this.jdbc.sql("""
				INSERT INTO review_version (review_id, version_number, score, model, prompt_version, rule_set_version,
				                            scoring_version, created_at)
				VALUES (:review, 1, :score, :model, :prompt, :ruleSet, :scoring, :createdAt)
				RETURNING id
				""")
			.param("review", draft.reviewId())
			.param("score", draft.review().score())
			.param("model", draft.versions().model())
			.param("prompt", draft.versions().prompt())
			.param("ruleSet", draft.versions().ruleSet())
			.param("scoring", draft.versions().scoring())
			.param("createdAt", createdAt)
			.query(Long.class)
			.single();
		for (RuleResult result : draft.review().rules()) {
			saveRule(versionId, result);
		}
	}

	private void saveRule(long versionId, RuleResult result) {
		this.jdbc.sql("""
				INSERT INTO rule_result (version_id, rule_id, severity, status, penalty)
				VALUES (:version, :rule, :severity, :status, :penalty)
				""")
			.param("version", versionId)
			.param("rule", result.rule().id())
			.param("severity", result.rule().severity().name())
			.param("status", result.status().name())
			.param("penalty", result.penalty())
			.update();
		int position = 0;
		for (Finding finding : result.findings()) {
			position++;
			this.jdbc.sql("""
					INSERT INTO finding (version_id, rule_id, position, explanation, recommendation)
					VALUES (:version, :rule, :position, :explanation, :recommendation)
					""")
				.param("version", versionId)
				.param("rule", result.rule().id())
				.param("position", position)
				.param("explanation", finding.explanation())
				.param("recommendation", finding.recommendation())
				.update();
		}
	}

	/**
	 * Empty if the review doesn't exist or belongs to someone else, so callers can't tell the two apart. The
	 * transaction lets both queries share one connection and see the same moment, even during a deletion.
	 */
	@Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
	Optional<SavedReview> find(long accountId, UUID reviewId) {
		return this.jdbc.sql("""
				SELECT review.id, review.status, review.created_at, version.score, version.model,
				       version.prompt_version, version.rule_set_version, version.scoring_version
				FROM review
				JOIN review_version version ON version.review_id = review.id AND version.version_number = 1
				WHERE review.id = :review AND review.user_id = :user
				""")
			.param("review", reviewId)
			.param("user", accountId)
			.query((row, number) -> new SavedReview(row.getObject("id", UUID.class),
					ReviewStatus.valueOf(row.getString("status")),
					row.getObject("created_at", OffsetDateTime.class).toInstant(), row.getInt("score"),
					rules(accountId, reviewId),
					new ReviewDraft.Versions(row.getString("model"), row.getString("prompt_version"),
							row.getString("rule_set_version"), row.getString("scoring_version"))))
			.optional();
	}

	/** Newest first. Reviews from the same moment are ordered by ID, so the order never changes. */
	List<ReviewSummary> list(long accountId) {
		return this.jdbc.sql("""
				SELECT review.id, review.created_at, version.score, review.status
				FROM review
				JOIN review_version version ON version.review_id = review.id AND version.version_number = 1
				WHERE review.user_id = :user
				ORDER BY review.created_at DESC, review.id DESC
				""")
			.param("user", accountId)
			.query((row, number) -> new ReviewSummary(row.getObject("id", UUID.class),
					row.getObject("created_at", OffsetDateTime.class).toInstant(), row.getInt("score"),
					ReviewStatus.valueOf(row.getString("status"))))
			.list();
	}

	/** Returns false if the review doesn't exist or belongs to someone else. */
	boolean updateStatus(long accountId, UUID reviewId, ReviewStatus status) {
		return this.jdbc.sql("UPDATE review SET status = :status WHERE id = :review AND user_id = :user")
			.param("status", status.name())
			.param("review", reviewId)
			.param("user", accountId)
			.update() == 1;
	}

	/**
	 * Deletes the review with all its versions, or nothing. Returns false if it doesn't exist or belongs to
	 * someone else.
	 */
	@Transactional(timeout = SAVE_TIMEOUT_SECONDS)
	boolean delete(long accountId, UUID reviewId) {
		// The only owner check. The lock also makes parallel changes wait and keeps new versions out.
		boolean owned = this.jdbc.sql("SELECT id FROM review WHERE id = :review AND user_id = :user FOR UPDATE")
			.param("review", reviewId)
			.param("user", accountId)
			.query(UUID.class)
			.optional()
			.isPresent();
		if (!owned) {
			return false;
		}
		// The foreign keys have no cascade, so the rows that reference others go first.
		for (String statement : List.of(
				"DELETE FROM finding WHERE version_id IN (SELECT id FROM review_version WHERE review_id = :review)",
				"DELETE FROM rule_result WHERE version_id IN (SELECT id FROM review_version WHERE review_id = :review)",
				"DELETE FROM review_version WHERE review_id = :review", "DELETE FROM review WHERE id = :review")) {
			this.jdbc.sql(statement).param("review", reviewId).update();
		}
		return true;
	}

	/** In rule ID order, each with its findings in their original order. */
	private List<SavedRuleResult> rules(long accountId, UUID reviewId) {
		return this.jdbc.sql("""
				SELECT rule.rule_id, rule.severity, rule.status, rule.penalty, finding.explanation,
				       finding.recommendation
				FROM review
				JOIN review_version version ON version.review_id = review.id AND version.version_number = 1
				JOIN rule_result rule ON rule.version_id = version.id
				LEFT JOIN finding ON finding.version_id = rule.version_id AND finding.rule_id = rule.rule_id
				WHERE review.id = :review AND review.user_id = :user
				ORDER BY rule.rule_id, finding.position
				""")
			.param("review", reviewId)
			.param("user", accountId)
			.query(ReviewStore::readRules);
	}

	/** One row per finding, or a single row without a finding for a rule that has none. */
	private static List<SavedRuleResult> readRules(ResultSet row) throws SQLException {
		List<SavedRuleResult> rules = new ArrayList<>();
		while (row.next()) {
			String ruleId = row.getString("rule_id");
			if (rules.isEmpty() || !rules.getLast().ruleId().equals(ruleId)) {
				rules.add(new SavedRuleResult(ruleId, Rule.fromId(ruleId).map(Rule::title).orElse(ruleId),
						Severity.valueOf(row.getString("severity")), RuleStatus.valueOf(row.getString("status")),
						row.getInt("penalty"), new ArrayList<>()));
			}
			String explanation = row.getString("explanation");
			if (explanation != null) {
				rules.getLast().findings().add(new Finding(explanation, row.getString("recommendation")));
			}
		}
		return rules;
	}

}
