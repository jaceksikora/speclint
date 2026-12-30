package com.speclint.review;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.oidcLogin;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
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

	@MockitoBean
	private StoryAnalyzer analyzer;

	@MockitoBean
	private Clock clock;

	@BeforeEach
	void reset() {
		this.jdbc.sql("DELETE FROM analysis_usage").update();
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
			.andExpect(jsonPath("$.message").value("The signed-in account has changed, so the review was not submitted. "
					+ "Reload the page and try again."))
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

		assertThat(output.getAll()).doesNotContain("STORY-MARKER");
		assertThat(Collections.list(session.getAttributeNames())).allSatisfy(
				name -> assertThat(String.valueOf(session.getAttribute(name))).doesNotContain("STORY-MARKER"));
		assertThat(this.jdbc.sql("SELECT analysis_usage::text FROM analysis_usage").query(String.class).list())
			.hasSize(2)
			.allSatisfy(row -> assertThat(row).doesNotContain("STORY-MARKER"));
		assertThat(this.jdbc
			.sql("SELECT column_name FROM information_schema.columns WHERE table_name = 'analysis_usage'")
			.query(String.class)
			.list()).containsExactlyInAnyOrder("id", "user_id", "started_at", "finished_at");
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

	private static RequestPostProcessor user(String subject) {
		return oidcLogin().idToken(token -> token.subject(subject));
	}

	/** The request from a page that displays the given user. */
	private String json(String displayedUser, String story) {
		return new JsonMapper().writeValueAsString(
				Map.of("story", story, "expectedAccountId", this.accounts.findOrCreate(displayedUser)));
	}

	/** Fails SPEC-001 to SPEC-004, with two findings under SPEC-002. SPEC-008 doesn't apply. */
	private static Analysis analysis() {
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
					new Evaluation(status, Collections.nCopies(findings, new Finding("A problem.", "A fix."))));
		}
		return new Analysis(new Evaluated(evaluations), "test-model");
	}

}
