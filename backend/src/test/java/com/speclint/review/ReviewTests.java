package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Connection;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import com.speclint.TestcontainersConfiguration;
import com.speclint.account.AccountService;
import com.speclint.review.AnalysisFailedException.Kind;
import com.speclint.review.AnalysisOutcome.Evaluated;
import com.speclint.review.AnalysisOutcome.Evaluation;
import com.speclint.review.AnalysisOutcome.Finding;
import com.speclint.review.AnalysisOutcome.NotARequirement;
import com.speclint.review.StoryAnalyzer.Analysis;
import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** The endpoint, limits and privacy with a real database. Claude and the clock are replaced. */
@ExtendWith(OutputCaptureExtension.class)
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@SpringBootTest
class ReviewTests {

	private static final Instant NOON = Instant.parse("2027-01-05T12:00:00Z");

	private static final Instant MIDNIGHT = Instant.parse("2027-01-06T00:00:00Z");

	private static final String STORY = "As a clerk, I want to print an invoice.";

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private AccountService accounts;

	@Autowired
	private ReviewService reviews;

	@Autowired
	private ReviewStore store;

	@Autowired
	private PendingSaves pending;

	@Autowired
	private HikariDataSource dataSource;

	@MockitoBean
	private StoryAnalyzer analyzer;

	@MockitoBean
	private Clock clock;

	@BeforeEach
	void reset() {
		repairFindingTable();
		for (String table : List.of("finding", "rule_result", "review_version", "review", "analysis_usage")) {
			this.jdbc.sql("DELETE FROM " + table).update();
		}
		// Every waiting result has expired by then.
		when(this.clock.instant()).thenReturn(NOON.plus(Duration.ofDays(365)));
		this.pending.removeExpired();
		when(this.clock.instant()).thenReturn(NOON);
		when(this.analyzer.isAvailable()).thenReturn(true);
		when(this.analyzer.analyze(anyString())).thenReturn(analysis());
	}

	@Test
	void returnsTheScoredReview() throws Exception {
		submit("anna", STORY).andExpect(status().isOk())
			.andExpect(jsonPath("$.score").value(65))
			.andExpect(jsonPath("$.totalFindings").value(5))
			.andExpect(jsonPath("$.applicableRules").value(9))
			.andExpect(jsonPath("$.findings[*].ruleId",
					contains("SPEC-004", "SPEC-002", "SPEC-002", "SPEC-001", "SPEC-003")))
			.andExpect(jsonPath("$.findings[0].ruleTitle").value("Missing acceptance criteria"))
			.andExpect(jsonPath("$.findings[0].severity").value("HIGH"))
			.andExpect(jsonPath("$.findings[0].explanation").value("A problem."))
			.andExpect(jsonPath("$.findings[0].recommendation").value("A fix."))
			.andExpect(jsonPath("$.rules.length()").value(10))
			.andExpect(jsonPath("$.rules[1].status").value("FAILED"))
			.andExpect(jsonPath("$.rules[1].penalty").value(10))
			.andExpect(jsonPath("$.rules[1].findingCount").value(2))
			.andExpect(jsonPath("$.rules[7].status").value("NOT_APPLICABLE"))
			.andExpect(jsonPath("$.versions.model").value("test-model"))
			.andExpect(jsonPath("$.versions.prompt").value("1"))
			.andExpect(jsonPath("$.versions.ruleSet").value("1-draft"))
			.andExpect(jsonPath("$.versions.scoring").value("1"));
	}

	@Test
	void requiresSignInAndACsrfToken() throws Exception {
		this.mvc.perform(post("/api/analyses").with(csrf()).contentType(MediaType.APPLICATION_JSON).content(json("anna", STORY)))
			.andExpect(status().isUnauthorized());
		this.mvc
			.perform(post("/api/analyses").with(user("anna")).contentType(MediaType.APPLICATION_JSON).content(json("anna", STORY)))
			.andExpect(status().isForbidden());
		verifyNothingUsed();
	}

	/** The account is checked before the story, so even an invalid story gets the same answer. */
	@ParameterizedTest
	@ValueSource(strings = { STORY, "" })
	void refusesAReviewWhenThePageDisplaysAnotherAccount(String story) throws Exception {
		submitBody("anna", json("ben", story)).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACCOUNT_CHANGED"))
			.andExpect(jsonPath("$.message").value("The signed-in account has changed. Reload the page and try again."))
			.andExpect(jsonPath("$.score").doesNotExist());
		verifyNothingUsed();
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"story\": \"A story.\"}", "{\"story\": \"A story.\", \"expectedAccountId\": null}" })
	void refusesAReviewWithoutTheDisplayedAccount(String body) throws Exception {
		submitBody("anna", body).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACCOUNT_CHANGED"));
		verifyNothingUsed();
	}

	@Test
	void aRefusedAccountUsesNoneOfTheDailyLimit() throws Exception {
		addFinishedUsage("anna", 19, NOON);
		addFinishedUsage("ben", 19, NOON);

		submitBody("anna", json("ben", STORY)).andExpect(jsonPath("$.code").value("ACCOUNT_CHANGED"));
		assertThat(countUsage()).isEqualTo(38);

		for (String user : List.of("anna", "ben")) {
			submit(user, STORY).andExpect(status().isOk());
			submit(user, STORY).andExpect(jsonPath("$.code").value("USER_LIMIT"));
		}
	}

	@Test
	void onlyTheSessionDecidesWhoseReviewItIs() throws Exception {
		submitBody("anna", json("ben", STORY)).andExpect(status().isConflict());
		assertThat(accountsCharged()).isEmpty();

		submit("anna", STORY).andExpect(status().isOk());
		assertThat(accountsCharged()).containsExactly(this.accounts.findOrCreate("anna"));
	}

	@ParameterizedTest
	@ValueSource(strings = { "", " \n\t" })
	void rejectsAnEmptyStory(String story) throws Exception {
		submit("anna", story).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("STORY_EMPTY"));
		verifyNothingUsed();
	}

	@Test
	void acceptsUpTo5000Characters() throws Exception {
		submit("anna", "x".repeat(5000)).andExpect(status().isOk());
		verify(this.analyzer).analyze("x".repeat(5000));
	}

	@Test
	void rejects5001Characters() throws Exception {
		submit("anna", "x".repeat(5001)).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("STORY_TOO_LONG"));
		verifyNothingUsed();
	}

	@ParameterizedTest
	@ValueSource(strings = { "", "null", "{\"story\": ", "{\"story\": {}}" })
	void rejectsAnUnreadableRequest(String body) throws Exception {
		submitBody("anna", body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
		verifyNothingUsed();
	}

	/** Each story has exactly 5,000 characters, as Java and the browser count them. */
	@Test
	void theRequestSizeLimitLeavesRoomForEveryValidStory() throws Exception {
		String emoji = "\uD83D\uDE00";
		submit("anna", "\u6F22".repeat(5000)).andExpect(status().isOk());
		submit("anna", emoji.repeat(2500)).andExpect(status().isOk());
		// The largest valid request: every character written as a six-byte JSON escape.
		submitBody("anna", "{\"expectedAccountId\": " + this.accounts.findOrCreate("anna") + ", \"story\": \""
				+ "\\ud83d\\ude00".repeat(2500) + "\"}").andExpect(status().isOk());

		verify(this.analyzer).analyze("\u6F22".repeat(5000));
		verify(this.analyzer, times(2)).analyze(emoji.repeat(2500));
	}

	@Test
	void rejectsOversizedRequestsWhileReadingThem() throws Exception {
		for (String body : List.of(json("anna", "x".repeat(100_000)),
				json("anna", STORY) + " ".repeat(100_000))) {
			submitBody("anna", body).andExpect(status().isBadRequest())
				.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
		}
		verifyNothingUsed();
	}

	@Test
	void sendsNothingWithoutAnApiKey() throws Exception {
		when(this.analyzer.isAvailable()).thenReturn(false);

		submit("anna", STORY).andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.code").value("AI_UNAVAILABLE"));
		verifyNothingUsed();
	}

	@Test
	void explainsWhyATextIsNotARequirement() throws Exception {
		when(this.analyzer.analyze(anyString()))
			.thenReturn(new Analysis(new NotARequirement("This is a recipe."), "test-model"));

		submit("anna", "Boil the eggs.").andExpect(status().isUnprocessableContent())
			.andExpect(jsonPath("$.code").value("NOT_A_REQUIREMENT"))
			.andExpect(jsonPath("$.message").value("This is a recipe."))
			.andExpect(jsonPath("$.score").doesNotExist());
		assertThat(countUsage()).isEqualTo(1);
	}

	@ParameterizedTest
	@CsvSource({ "TIMEOUT, 504, ANALYSIS_TIMEOUT", "INVALID, 502, INVALID_ANALYSIS", "BUSY, 503, AI_BUSY",
			"UNAVAILABLE, 503, AI_UNAVAILABLE" })
	void countsAFailedAnalysisAndLetsTheUserRetry(Kind kind, int status, String code) throws Exception {
		when(this.analyzer.analyze(anyString())).thenThrow(new AnalysisFailedException(kind)).thenReturn(analysis());

		submit("anna", STORY).andExpect(status().is(status))
			.andExpect(jsonPath("$.code").value(code))
			.andExpect(jsonPath("$.message").isNotEmpty())
			.andExpect(jsonPath("$.retryAt").doesNotExist())
			.andExpect(jsonPath("$.score").doesNotExist());
		assertThat(countUsage()).isEqualTo(1);

		submit("anna", STORY).andExpect(status().isOk());
		assertThat(countUsage()).isEqualTo(2);
	}

	@Test
	void passesOnWhenTheAiServiceCanBeTriedAgain() throws Exception {
		when(this.analyzer.analyze(anyString()))
			.thenThrow(new AnalysisFailedException(Kind.BUSY, Duration.ofSeconds(30)));

		submit("anna", STORY).andExpect(jsonPath("$.code").value("AI_BUSY"))
			.andExpect(jsonPath("$.retryAt").value("2027-01-05T12:00:30Z"));
	}

	@Test
	void allowsTwentyAnalysesPerUserEachDay() throws Exception {
		addFinishedUsage("anna", 19, NOON);

		submit("anna", STORY).andExpect(status().isOk());
		submit("anna", STORY).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("USER_LIMIT"))
			.andExpect(jsonPath("$.retryAt").value("2027-01-06T00:00:00Z"));
		submit("ben", STORY).andExpect(status().isOk());
		verify(this.analyzer, times(2)).analyze(anyString());
	}

	@Test
	void allowsOneHundredAnalysesAcrossTheProductEachDay() throws Exception {
		addFinishedUsage("others", 99, NOON);

		submit("anna", STORY).andExpect(status().isOk());
		submit("ben", STORY).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("PRODUCT_LIMIT"))
			.andExpect(jsonPath("$.retryAt").value("2027-01-06T00:00:00Z"));
	}

	@Test
	void startsANewDayAtMidnightUtc() throws Exception {
		addFinishedUsage("anna", 20, MIDNIGHT.minusMillis(1));

		when(this.clock.instant()).thenReturn(MIDNIGHT.minusMillis(1));
		submit("anna", STORY).andExpect(jsonPath("$.code").value("USER_LIMIT"));

		when(this.clock.instant()).thenReturn(MIDNIGHT);
		submit("anna", STORY).andExpect(status().isOk());
	}

	@Test
	void anAbandonedAnalysisStopsBlockingAfter90Seconds() throws Exception {
		this.jdbc.sql("INSERT INTO analysis_usage (user_id, started_at) VALUES (:user, :start)")
			.param("user", this.accounts.findOrCreate("anna"))
			.param("start", NOON.atOffset(ZoneOffset.UTC))
			.update();

		when(this.clock.instant()).thenReturn(NOON.plusMillis(89_999));
		submit("anna", STORY).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ANALYSIS_RUNNING"));

		when(this.clock.instant()).thenReturn(NOON.plusSeconds(90));
		submit("anna", STORY).andExpect(status().isOk());
	}

	@Test
	void parallelSubmissionsByOneUserStartOneAnalysis() throws Exception {
		CountDownLatch release = new CountDownLatch(1);
		when(this.analyzer.analyze(anyString())).thenAnswer(call -> {
			release.await(20, TimeUnit.SECONDS);
			return analysis();
		}).thenReturn(analysis());
		try (var executor = Executors.newFixedThreadPool(8)) {
			List<Future<String>> results = new ArrayList<>();
			for (int i = 0; i < 8; i++) {
				results.add(executor.submit(() -> outcome("anna")));
			}
			// Only the running analysis is still open once the other seven have been refused.
			while (results.stream().filter(Future::isDone).count() < 7) {
				Thread.sleep(20);
			}
			// Another user can finish a review while it is still running.
			assertThat(outcome("ben")).isEqualTo("OK");
			assertThat(results.stream().filter(Future::isDone)).hasSize(7);
			release.countDown();

			assertThat(results).extracting(Future::get)
				.containsExactlyInAnyOrder("OK", "ANALYSIS_RUNNING", "ANALYSIS_RUNNING", "ANALYSIS_RUNNING",
						"ANALYSIS_RUNNING", "ANALYSIS_RUNNING", "ANALYSIS_RUNNING", "ANALYSIS_RUNNING");
		}
		verify(this.analyzer, times(2)).analyze(anyString());
	}

	@Test
	void parallelUsersCannotExceedTheProductLimit() throws Exception {
		addFinishedUsage("others", 98, NOON);
		List<Callable<String>> submissions = new ArrayList<>();
		for (int i = 0; i < 8; i++) {
			String user = "parallel-" + i;
			submissions.add(() -> outcome(user));
		}
		List<String> results = new ArrayList<>();
		try (var executor = Executors.newFixedThreadPool(8)) {
			for (Future<String> result : executor.invokeAll(submissions)) {
				results.add(result.get());
			}
		}

		assertThat(results).filteredOn("OK"::equals).hasSize(2);
		assertThat(results).filteredOn("PRODUCT_LIMIT"::equals).hasSize(6);
		assertThat(countUsage()).isEqualTo(100);
	}

	@Test
	void savesACompletedReviewOnceForTheSignedInUser() throws Exception {
		submit("anna", STORY).andExpect(status().isOk())
			.andExpect(jsonPath("$.save.state").value("SAVED"))
			.andExpect(jsonPath("$.save.reviewId").value(onlyReviewId("anna").toString()))
			.andExpect(jsonPath("$.save.reason").doesNotExist());

		SavedReview saved = this.store.find(this.accounts.findOrCreate("anna"), onlyReviewId("anna")).orElseThrow();
		assertThat(saved.score()).isEqualTo(65);
		assertThat(saved.createdAt()).isEqualTo(NOON);
		assertThat(saved.versions()).isEqualTo(new ReviewDraft.Versions("test-model", "1", "1-draft", "1"));
		assertThat(waitingResults()).isEmpty();
	}

	@ParameterizedTest
	@CsvSource({ "COPIED_TEXT, STORY-MARKER As a clerk; I want to print an invoice.",
			"PERSONAL_DATA, Write to story-marker@example.com." })
	void showsABlockedResultWithoutKeepingIt(String reason, String text, CapturedOutput output) throws Exception {
		when(this.analyzer.analyze(anyString())).thenReturn(analysis(new Finding("A problem.", text)));
		MockHttpSession session = new MockHttpSession();

		String response = respond(session, json("anna", "STORY-MARKER " + STORY)).getContentAsString();

		assertThat(response).contains("\"score\":65", text, "\"save\":{\"state\":\"BLOCKED\",\"reason\":\"" + reason + "\"}");
		assertThat(count("review")).isZero();
		assertThat(count("review_version")).isZero();
		assertThat(count("rule_result")).isZero();
		assertThat(count("finding")).isZero();
		assertThat(waitingResults()).isEmpty();
		assertThat(output.getAll()).doesNotContainIgnoringCase("STORY-MARKER");
		assertThat(attributes(session)).allSatisfy(value -> assertThat(value).doesNotContainIgnoringCase("STORY-MARKER"));
	}

	@Test
	void aFailedSaveStillShowsTheScoreAndLogsNoFindingText(CapturedOutput output) throws Exception {
		breakFindingTable();

		submit("anna", STORY).andExpect(status().isOk())
			.andExpect(jsonPath("$.score").value(65))
			.andExpect(jsonPath("$.save.state").value("FAILED"))
			.andExpect(jsonPath("$.save.reviewId").value(waitingId("anna").toString()))
			.andExpect(jsonPath("$.save.reason").doesNotExist());

		assertThat(count("review")).isZero();
		assertThat(output.getAll())
			.contains("Could not save review " + waitingId("anna")
					+ ": org.springframework.dao.DataIntegrityViolationException")
			.doesNotContain("A problem.", "A fix.");
	}

	@Test
	void aRetrySavesTheOriginalResultWithoutAnotherAnalysis() throws Exception {
		UUID id = failToSave("anna");

		when(this.clock.instant()).thenReturn(NOON.plusSeconds(60));
		retrySave("anna", id).andExpect(status().isNoContent());

		SavedReview saved = this.store.find(this.accounts.findOrCreate("anna"), id).orElseThrow();
		assertThat(saved.score()).isEqualTo(65);
		assertThat(saved.createdAt()).isEqualTo(NOON);
		assertThat(saved.rules().get(1).findings()).hasSize(2).containsOnly(new Finding("A problem.", "A fix."));
		assertThat(waitingResults()).isEmpty();
		verify(this.analyzer, times(1)).analyze(anyString());
		assertThat(countUsage()).isEqualTo(1);
	}

	@Test
	void repeatedAndParallelRetriesLeaveOneReview() throws Exception {
		UUID id = failToSave("anna");
		CountDownLatch start = new CountDownLatch(1);
		List<Future<Integer>> results = new ArrayList<>();
		try (var executor = Executors.newFixedThreadPool(4)) {
			for (int i = 0; i < 4; i++) {
				results.add(executor.submit(() -> {
					start.await(20, TimeUnit.SECONDS);
					return retrySave("anna", id).andReturn().getResponse().getStatus();
				}));
			}
			start.countDown();
			assertThat(results).extracting(Future::get).containsOnly(204);
		}
		retrySave("anna", id).andExpect(status().isNoContent());

		assertThat(onlyReviewId("anna")).isEqualTo(id);
		assertThat(count("review_version")).isEqualTo(1);
		assertThat(count("finding")).isEqualTo(5);
	}

	@Test
	void nobodyElseCanRetryASave() throws Exception {
		UUID id = failToSave("anna");
		failToSave("ben");

		retrySave("ben", id).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("SAVE_NOT_AVAILABLE"));
		retrySave("ben", accountId("anna"), id).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACCOUNT_CHANGED"));
		retrySave("anna", accountId("ben"), id).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACCOUNT_CHANGED"));
		retrySave("anna", null, id).andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACCOUNT_CHANGED"));
		assertThat(count("review")).isZero();

		retrySave("anna", id).andExpect(status().isNoContent());
		retrySave("ben", id).andExpect(status().isNotFound());
	}

	@Test
	void retryingNeedsSignInAndACsrfToken() throws Exception {
		UUID id = failToSave("anna");
		String account = accountId("anna");

		this.mvc.perform(post("/api/reviews/{id}/save", id).with(csrf()).header("X-Displayed-Account", account))
			.andExpect(status().isUnauthorized());
		this.mvc.perform(post("/api/reviews/{id}/save", id).with(user("anna")).header("X-Displayed-Account", account))
			.andExpect(status().isForbidden());
		assertThat(count("review")).isZero();
	}

	@ParameterizedTest
	@ValueSource(strings = { "7f3a2c1b-0000-4000-8000-000000000000", "not-an-id" })
	void anUnknownResultCannotBeSaved(String id) throws Exception {
		failToSave("anna");

		retrySave("anna", id).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("SAVE_NOT_AVAILABLE"));
		assertThat(count("review")).isZero();
	}

	@Test
	void aRetryWorksForLessThan30MinutesEvenIfOneFails() throws Exception {
		UUID anna = failToSave("anna");
		UUID ben = failToSave("ben");

		when(this.clock.instant()).thenReturn(NOON.plus(Duration.ofMinutes(30)).minusMillis(1));
		breakFindingTable();
		retrySave("ben", ben).andExpect(status().isServiceUnavailable());
		repairFindingTable();
		retrySave("anna", anna).andExpect(status().isNoContent());

		when(this.clock.instant()).thenReturn(NOON.plus(Duration.ofMinutes(30)));
		retrySave("ben", ben).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("SAVE_NOT_AVAILABLE"));
	}

	@Test
	void aDeletedReviewCannotBeSavedAgain() throws Exception {
		UUID id = failToSave("anna");
		deleteReview("anna", id).andExpect(status().isNotFound());
		// As if the save had succeeded but its answer had been lost: the result is saved and still waiting.
		this.store.save(this.pending.find("anna", id).orElseThrow());
		assertThat(onlyReviewId("anna")).isEqualTo(id);

		deleteReview("anna", id).andExpect(status().isNoContent());

		retrySave("anna", id).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("SAVE_NOT_AVAILABLE"));
		assertThat(count("review")).isZero();
	}

	@Test
	void deletingAReviewGivesNoAnalysisBack() throws Exception {
		addFinishedUsage("anna", 19, NOON);
		submit("anna", STORY).andExpect(status().isOk());
		List<String> usage = usageRows();

		deleteReview("anna", onlyReviewId("anna")).andExpect(status().isNoContent());

		assertThat(usageRows()).hasSize(20).isEqualTo(usage);
		submit("anna", STORY).andExpect(status().isTooManyRequests())
			.andExpect(jsonPath("$.code").value("USER_LIMIT"));
		verify(this.analyzer, times(1)).analyze(anyString());
	}

	@Test
	void signingOutRemovesOnlyTheUsersOwnWaitingResult() throws Exception {
		UUID anna = failToSave("anna");
		UUID ben = failToSave("ben");

		this.mvc.perform(post("/api/auth/logout").with(user("anna")).with(csrf())).andExpect(status().isNoContent());

		retrySave("anna", anna).andExpect(status().isNotFound());
		retrySave("ben", ben).andExpect(status().isNoContent());
	}

	@Test
	void aFailedRetryKeepsTheResult(CapturedOutput output) throws Exception {
		UUID id = failToSave("anna");
		breakFindingTable();
		retrySave("anna", id).andExpect(status().isServiceUnavailable())
			.andExpect(jsonPath("$.code").value("SAVE_FAILED"));
		repairFindingTable();

		// The account lookup comes first, so it fails before the save starts.
		String account = accountId("anna");
		this.jdbc.sql("ALTER TABLE app_user RENAME TO app_user_missing").update();
		try {
			retrySave("anna", account, id).andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("SAVE_FAILED"));
		}
		finally {
			this.jdbc.sql("ALTER TABLE app_user_missing RENAME TO app_user").update();
		}

		assertThat(output.getAll()).doesNotContain("A problem.", "A fix.");
		retrySave("anna", id).andExpect(status().isNoContent());
	}

	/** An outage starts during the analysis, so even opening a transaction fails. */
	@Test
	void keepsTheResultWhenTheDatabaseIsUnreachable() throws Exception {
		String account = accountId("anna");
		String request = json("anna", STORY);
		long timeout = this.dataSource.getConnectionTimeout();
		List<Connection> taken = new ArrayList<>();
		when(this.analyzer.analyze(anyString())).thenAnswer(call -> {
			takeAllConnections(taken);
			return analysis();
		});
		try {
			submitBody("anna", request).andExpect(status().isOk())
				.andExpect(jsonPath("$.score").value(65))
				.andExpect(jsonPath("$.save.state").value("FAILED"));
			retrySave("anna", account, waitingId("anna")).andExpect(status().isServiceUnavailable())
				.andExpect(jsonPath("$.code").value("SAVE_FAILED"));
		}
		finally {
			this.dataSource.setConnectionTimeout(timeout);
			for (Connection connection : taken) {
				connection.close();
			}
		}

		retrySave("anna", waitingId("anna")).andExpect(status().isNoContent());
		assertThat(count("review")).isEqualTo(1);
	}

	@Test
	void savesNothingWithoutAScore() throws Exception {
		when(this.analyzer.analyze(anyString())).thenThrow(new AnalysisFailedException(Kind.INVALID))
			.thenReturn(new Analysis(new NotARequirement("This is a recipe."), "test-model"));

		submit("anna", STORY).andExpect(jsonPath("$.code").value("INVALID_ANALYSIS"));
		submit("anna", STORY).andExpect(jsonPath("$.code").value("NOT_A_REQUIREMENT"));

		assertThat(count("review")).isZero();
		assertThat(waitingResults()).isEmpty();
	}

	/** Together with the analysis, both limits must stay under the 90 seconds of an abandoned analysis. */
	@Test
	void aSaveGivesUpQuickly() throws Exception {
		assertThat(this.dataSource.getConnectionTimeout()).isEqualTo(5000);
		assertThat(ReviewStore.class.getDeclaredMethod("save", ReviewDraft.class)
			.getAnnotation(Transactional.class)
			.timeout()).isEqualTo(5);
	}

	@Test
	void theStoryLeavesNoTrace(CapturedOutput output) throws Exception {
		MockHttpSession session = new MockHttpSession();
		String story = "STORY-MARKER " + STORY;
		List<String> bodies = List.of(json("anna", story), json("anna", story.repeat(200)), json("ben", story),
				"{\"story\": \"" + story, "STORY-MARKER", "{\"story\": {\"STORY-MARKER\": 1}}");
		for (String body : bodies) {
			assertThat(respond(session, body).getContentAsString()).isNotEmpty().doesNotContain("STORY-MARKER");
		}
		when(this.analyzer.analyze(anyString())).thenThrow(new AnalysisFailedException(Kind.INVALID));
		assertThat(respond(session, json("anna", story)).getContentAsString()).contains("INVALID_ANALYSIS")
			.doesNotContain("STORY-MARKER");
		doReturn(analysis(new Finding(story, story))).when(this.analyzer).analyze(anyString());
		assertThat(respond(session, json("anna", story)).getContentAsString()).contains("BLOCKED", "STORY-MARKER");
		doReturn(analysis()).when(this.analyzer).analyze(anyString());
		breakFindingTable();
		assertThat(respond(session, json("anna", story)).getContentAsString()).contains("FAILED")
			.doesNotContain("STORY-MARKER");

		assertThat(output.getAll()).doesNotContain("STORY-MARKER");
		assertThat(attributes(session)).allSatisfy(value -> assertThat(value).doesNotContain("STORY-MARKER"));
		assertThat(waitingResults()).hasSize(1);
		assertThat(waitingResults().toString()).contains("A problem.").doesNotContain("STORY-MARKER");
		for (String table : List.of("review", "review_version", "rule_result", "finding")) {
			assertThat(this.jdbc.sql("SELECT entry::text FROM " + table + " entry").query(String.class).list())
				.isNotEmpty()
				.allSatisfy(row -> assertThat(row).doesNotContain("STORY-MARKER"));
		}
		assertThat(this.jdbc.sql("SELECT analysis_usage::text FROM analysis_usage").query(String.class).list())
			.hasSize(4)
			.allSatisfy(row -> assertThat(row).doesNotContain("STORY-MARKER"));
		assertThat(this.jdbc
			.sql("SELECT column_name FROM information_schema.columns WHERE table_name = 'analysis_usage'")
			.query(String.class)
			.list()).containsExactlyInAnyOrder("id", "user_id", "started_at", "finished_at");
	}

	/** Returns the ID of a review that is waiting for another attempt. */
	private UUID failToSave(String user) throws Exception {
		breakFindingTable();
		submit(user, STORY).andExpect(jsonPath("$.save.state").value("FAILED"));
		repairFindingTable();
		return waitingId(user);
	}

	/** PostgreSQL then refuses every finding, and its error message contains the row. */
	private void breakFindingTable() {
		this.jdbc.sql("ALTER TABLE finding ADD CONSTRAINT broken CHECK (explanation = '') NOT VALID").update();
	}

	/** Also after each test, because other test classes use the same database. */
	@AfterEach
	void repairFindingTable() {
		this.jdbc.sql("ALTER TABLE finding DROP CONSTRAINT IF EXISTS broken").update();
	}

	private void takeAllConnections(List<Connection> taken) throws SQLException {
		for (int i = 0; i < this.dataSource.getMaximumPoolSize(); i++) {
			taken.add(this.dataSource.getConnection());
		}
		this.dataSource.setConnectionTimeout(250);
	}

	private ResultActions retrySave(String user, Object id) throws Exception {
		return retrySave(user, accountId(user), id);
	}

	private ResultActions retrySave(String user, String displayedAccount, Object id) throws Exception {
		MockHttpServletRequestBuilder request = post("/api/reviews/{id}/save", id).with(user(user)).with(csrf());
		return this.mvc
			.perform(displayedAccount == null ? request : request.header("X-Displayed-Account", displayedAccount));
	}

	private ResultActions deleteReview(String user, UUID id) throws Exception {
		return this.mvc.perform(delete("/api/reviews/{id}", id).with(user(user))
			.with(csrf())
			.header("X-Displayed-Account", accountId(user)));
	}

	private String accountId(String user) {
		return Long.toString(this.accounts.findOrCreate(user));
	}

	private UUID onlyReviewId(String user) {
		return this.jdbc.sql("SELECT id FROM review WHERE user_id = :user")
			.param("user", this.accounts.findOrCreate(user))
			.query(UUID.class)
			.single();
	}

	private Map<String, ?> waitingResults() {
		return (Map<String, ?>) ReflectionTestUtils.getField(this.pending, "results");
	}

	private UUID waitingId(String user) {
		return ((ReviewDraft) ReflectionTestUtils.invokeMethod(waitingResults().get(user), "draft")).reviewId();
	}

	private static List<String> attributes(MockHttpSession session) {
		return Collections.list(session.getAttributeNames())
			.stream()
			.map(name -> String.valueOf(session.getAttribute(name)))
			.toList();
	}

	private long count(String table) {
		return this.jdbc.sql("SELECT count(*) FROM " + table).query(Long.class).single();
	}

	private MockHttpServletResponse respond(MockHttpSession session, String body) throws Exception {
		return this.mvc
			.perform(post("/api/analyses").session(session)
				.with(user("anna"))
				.with(csrf())
				.contentType(MediaType.APPLICATION_JSON)
				.content(body))
			.andReturn()
			.getResponse();
	}

	private ResultActions submit(String user, String story) throws Exception {
		return submitBody(user, json(user, story));
	}

	private ResultActions submitBody(String user, String body) throws Exception {
		return this.mvc.perform(post("/api/analyses").with(user(user))
			.with(csrf())
			.contentType(MediaType.APPLICATION_JSON)
			.content(body));
	}

	private String outcome(String user) {
		try {
			this.reviews.review(user, this.accounts.findOrCreate(user), STORY);
			return "OK";
		}
		catch (ReviewException ex) {
			return ex.code().name();
		}
	}

	private void verifyNothingUsed() {
		verify(this.analyzer, never()).analyze(any());
		assertThat(countUsage()).isZero();
	}

	private List<Long> accountsCharged() {
		return this.jdbc.sql("SELECT user_id FROM analysis_usage").query(Long.class).list();
	}

	private long countUsage() {
		return this.jdbc.sql("SELECT count(*) FROM analysis_usage").query(Long.class).single();
	}

	private List<String> usageRows() {
		return this.jdbc.sql("SELECT entry::text FROM analysis_usage entry ORDER BY id").query(String.class).list();
	}

	private void addFinishedUsage(String user, int count, Instant start) {
		this.jdbc.sql("""
				INSERT INTO analysis_usage (user_id, started_at, finished_at)
				SELECT :user, :start, :start FROM generate_series(1, :count)
				""")
			.param("user", this.accounts.findOrCreate(user))
			.param("start", start.atOffset(ZoneOffset.UTC))
			.param("count", count)
			.update();
	}

	static RequestPostProcessor user(String subject) {
		return oidcLogin().idToken(token -> token.subject(subject));
	}

	/** The request from a page that displays the given user. */
	private String json(String displayedUser, String story) {
		return new JsonMapper().writeValueAsString(
				Map.of("story", story, "expectedAccountId", this.accounts.findOrCreate(displayedUser)));
	}

	/** Fails SPEC-001 to SPEC-004, with two findings under SPEC-002. SPEC-008 doesn't apply. */
	static Analysis analysis() {
		return analysis(new Finding("A problem.", "A fix."));
	}

	private static Analysis analysis(Finding finding) {
		Map<Rule, Evaluation> evaluations = new EnumMap<>(Rule.class);
		for (Rule rule : Rule.values()) {
			int findings = switch (rule) {
				case SPEC_001, SPEC_003, SPEC_004 -> 1;
				case SPEC_002 -> 2;
				default -> 0;
			};
			RuleStatus status = findings > 0 ? RuleStatus.FAILED
					: rule == Rule.SPEC_008 ? RuleStatus.NOT_APPLICABLE : RuleStatus.PASSED;
			evaluations.put(rule,
					new Evaluation(status, Collections.nCopies(findings, finding)));
		}
		return new Analysis(new Evaluated(evaluations), "test-model");
	}

}
