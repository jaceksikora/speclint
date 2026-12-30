package com.speclint.review;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

import com.speclint.review.ReviewException.Code;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** Counts every analysis before it is sent. A day runs from midnight to midnight UTC. */
@Component
class UsageLimiter {

	static final int DAILY_LIMIT_PER_USER = 20;

	static final int DAILY_LIMIT_FOR_PRODUCT = 100;

	/** Longer than any analysis can run, so a crash doesn't lock a user out for good. */
	static final Duration ABANDONED_AFTER = Duration.ofSeconds(90);

	private static final long LOCK = 7_301_002L;

	private final JdbcClient jdbc;

	private final Clock clock;

	UsageLimiter(JdbcClient jdbc, Clock clock) {
		this.jdbc = jdbc;
		this.clock = clock;
	}

	private record Usage(long running, long byUser, long byEveryone) {
	}

	/** Records the start of an analysis and returns its ID, or refuses it. */
	@Transactional
	long reserve(long userId) {
		// Held until the transaction ends, so parallel submissions are counted one at a time.
		this.jdbc.sql("SELECT pg_advisory_xact_lock(:lock)").param("lock", LOCK).query((row, number) -> true).single();
		Instant now = this.clock.instant();
		Instant today = now.truncatedTo(ChronoUnit.DAYS);
		Usage usage = this.jdbc.sql("""
				SELECT count(*) FILTER (WHERE user_id = :user AND finished_at IS NULL AND started_at > :abandoned)
				           AS running,
				       count(*) FILTER (WHERE user_id = :user AND started_at >= :today) AS by_user,
				       count(*) FILTER (WHERE started_at >= :today) AS by_everyone
				FROM analysis_usage
				WHERE started_at >= LEAST(:today, :abandoned)
				""")
			.param("user", userId)
			.param("abandoned", now.minus(ABANDONED_AFTER).atOffset(ZoneOffset.UTC))
			.param("today", today.atOffset(ZoneOffset.UTC))
			.query(Usage.class)
			.single();
		if (usage.running() > 0) {
			throw new ReviewException(Code.ANALYSIS_RUNNING);
		}
		Instant tomorrow = today.plus(1, ChronoUnit.DAYS);
		if (usage.byUser() >= DAILY_LIMIT_PER_USER) {
			throw new ReviewException(Code.USER_LIMIT, tomorrow);
		}
		if (usage.byEveryone() >= DAILY_LIMIT_FOR_PRODUCT) {
			throw new ReviewException(Code.PRODUCT_LIMIT, tomorrow);
		}
		return this.jdbc.sql("INSERT INTO analysis_usage (user_id, started_at) VALUES (:user, :now) RETURNING id")
			.param("user", userId)
			.param("now", now.atOffset(ZoneOffset.UTC))
			.query(Long.class)
			.single();
	}

	/** Lets the user start another analysis. */
	void finish(long usageId) {
		this.jdbc.sql("UPDATE analysis_usage SET finished_at = :now WHERE id = :id")
			.param("now", this.clock.instant().atOffset(ZoneOffset.UTC))
			.param("id", usageId)
			.update();
	}

}
