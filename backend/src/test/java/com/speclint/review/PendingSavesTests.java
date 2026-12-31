package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.speclint.config.SchedulingConfig;
import com.speclint.review.ReviewDraft.Versions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.test.util.ReflectionTestUtils;

class PendingSavesTests {

	private static final Instant NOON = Instant.parse("2027-01-05T12:00:00Z");

	private static final Instant EXPIRY = NOON.plus(Duration.ofMinutes(30));

	private final Clock clock = mock(Clock.class);

	private final PendingSaves pending = new PendingSaves(this.clock);

	@BeforeEach
	void startAtNoon() {
		when(this.clock.instant()).thenReturn(NOON);
	}

	@Test
	void aResultIsUsableForLessThan30Minutes() {
		ReviewDraft draft = add("anna");

		when(this.clock.instant()).thenReturn(EXPIRY.minusMillis(1));
		assertThat(this.pending.find("anna", draft.reviewId())).contains(draft);

		when(this.clock.instant()).thenReturn(EXPIRY);
		assertThat(this.pending.find("anna", draft.reviewId())).isEmpty();
	}

	@Test
	void theCleanUpRemovesOnlyExpiredResultsFromMemory() {
		add("anna");
		when(this.clock.instant()).thenReturn(NOON.plusSeconds(1));
		add("ben");

		when(this.clock.instant()).thenReturn(EXPIRY.minusMillis(1));
		this.pending.removeExpired();
		assertThat(users()).containsExactly("anna", "ben");

		when(this.clock.instant()).thenReturn(EXPIRY);
		this.pending.removeExpired();
		assertThat(users()).containsExactly("ben");
	}

	@Test
	void theTwentyFirstResultRemovesTheOldest() {
		for (int i = 1; i <= 20; i++) {
			add("user-" + i);
		}
		assertThat(users()).hasSize(20).contains("user-1");

		add("user-21");

		assertThat(users()).hasSize(20).doesNotContain("user-1").contains("user-2", "user-21");
	}

	@Test
	void aNewerResultReplacesTheUsersOwnAndNobodyElses() {
		for (int i = 1; i <= 20; i++) {
			add("user-" + i);
		}
		ReviewDraft newer = add("user-5");

		assertThat(users()).hasSize(20).contains("user-1");
		assertThat(this.pending.find("user-5", newer.reviewId())).contains(newer);
	}

	@Test
	void findsAndRemovesOnlyTheExactResultOfTheUser() {
		ReviewDraft draft = add("anna");

		assertThat(this.pending.find("ben", draft.reviewId())).isEmpty();
		assertThat(this.pending.find("anna", UUID.randomUUID())).isEmpty();
		this.pending.remove("ben", draft.reviewId());
		this.pending.remove("anna", UUID.randomUUID());
		assertThat(users()).containsExactly("anna");

		this.pending.remove("anna", draft.reviewId());
		assertThat(users()).isEmpty();
	}

	/** Without this, expired results would stay in memory, because nothing else calls the clean-up. */
	@Test
	void theCleanUpIsScheduledUnlessItIsSwitchedOff() {
		ApplicationContextRunner app = new ApplicationContextRunner().withUserConfiguration(SchedulingConfig.class)
			.withBean(Clock.class, Clock::systemUTC)
			.withBean(PendingSaves.class);

		app.run(context -> assertThat(
				context.getBean(ScheduledAnnotationBeanPostProcessor.class).getScheduledTasks())
			.singleElement()
			.satisfies(task -> assertThat(task.toString()).contains("PendingSaves.removeExpired")));
		app.withPropertyValues("speclint.scheduling.enabled=false")
			.run(context -> assertThat(context).doesNotHaveBean(ScheduledAnnotationBeanPostProcessor.class));
	}

	private ReviewDraft add(String user) {
		ReviewDraft draft = new ReviewDraft(UUID.randomUUID(), 1, NOON, new ScoredReview(100, 0, 10, List.of()),
				new Versions("test-model", "1", "1", "1"));
		this.pending.add(user, draft);
		return draft;
	}

	private Iterable<String> users() {
		Map<String, ?> results = (Map<String, ?>) ReflectionTestUtils.getField(this.pending, "results");
		return List.copyOf(results.keySet());
	}

}
