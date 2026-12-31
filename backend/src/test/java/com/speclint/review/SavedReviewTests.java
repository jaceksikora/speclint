package com.speclint.review;

import static com.speclint.review.ReviewTests.user;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.speclint.TestcontainersConfiguration;
import com.speclint.account.AccountService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Listing, opening, changing and deleting saved reviews, always with a second user who must not see them. */
@Import(TestcontainersConfiguration.class)
@AutoConfigureMockMvc
@SpringBootTest
class SavedReviewTests {

	private static final Instant NOON = Instant.parse("2027-01-05T12:00:00Z");

	private static final String UNKNOWN_ID = "7f3a2c1b-0000-4000-8000-000000000000";

	private static final JsonMapper JSON = new JsonMapper();

	@Autowired
	private MockMvc mvc;

	@Autowired
	private JdbcClient jdbc;

	@Autowired
	private AccountService accounts;

	/** The same replacements as in ReviewTests, so both classes share one application. */
	@MockitoBean
	private StoryAnalyzer analyzer;

	@MockitoBean
	private Clock clock;

	@BeforeEach
	@AfterEach
	void reset() {
		for (String table : List.of("finding", "rule_result", "review_version", "review", "analysis_usage")) {
			this.jdbc.sql("DELETE FROM " + table).update();
		}
		when(this.clock.instant()).thenReturn(NOON);
		when(this.analyzer.isAvailable()).thenReturn(true);
		when(this.analyzer.analyze(anyString())).thenReturn(ReviewTests.analysis());
	}

	@Test
	void listsOnlyTheUsersOwnReviewsNewestFirst() throws Exception {
		String first = review("anna");
		when(this.clock.instant()).thenReturn(NOON.plusSeconds(60));
		String bens = review("ben");
		when(this.clock.instant()).thenReturn(NOON.plusSeconds(120));
		String second = review("anna");

		as("anna", get("/api/reviews")).andExpect(status().isOk())
			.andExpect(jsonPath("$.length()").value(2))
			.andExpect(jsonPath("$[0].id").value(second))
			.andExpect(jsonPath("$[0].identifier").value("Review " + second.substring(0, 8).toUpperCase()))
			.andExpect(jsonPath("$[0].createdAt").value("2027-01-05T12:02:00Z"))
			.andExpect(jsonPath("$[0].score").value(65))
			.andExpect(jsonPath("$[0].status").value("NEW"))
			.andExpect(jsonPath("$[1].id").value(first));
		as("ben", get("/api/reviews")).andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].id").value(bens));
	}

	@Test
	void aNewUserHasAnEmptyList() throws Exception {
		review("anna");

		assertThat(body(as("new-user", get("/api/reviews")).andExpect(status().isOk()))).isEqualTo("[]");
	}

	@Test
	void ordersReviewsFromTheSameMomentById() throws Exception {
		List<String> ids = Stream.of(review("anna"), review("anna"), review("anna"), review("anna"))
			.sorted(Comparator.reverseOrder())
			.toList();

		JsonNode list = JSON.readTree(body(as("anna", get("/api/reviews"))));

		assertThat(list.values()).extracting(review -> review.path("id").stringValue()).containsExactlyElementsOf(ids);
	}

	@Test
	void anOpenedReviewMatchesTheOriginalResult() throws Exception {
		ObjectNode original = submit("anna");
		String id = original.remove("save").path("reviewId").stringValue();

		String opened = body(as("anna", get("/api/reviews/{id}", id)).andExpect(status().isOk())
			.andExpect(jsonPath("$.id").value(id))
			.andExpect(jsonPath("$.identifier").value("Review " + id.substring(0, 8).toUpperCase()))
			.andExpect(jsonPath("$.createdAt").value("2027-01-05T12:00:00Z"))
			.andExpect(jsonPath("$.score").value(65))
			.andExpect(jsonPath("$.status").value("NEW")));

		assertThat(original.path("findings").size()).isEqualTo(5);
		assertThat(JSON.readTree(opened).path("result")).isEqualTo(original);
	}

	@Test
	void sortsAndShowsFindingsByTheirStoredSeverity() throws Exception {
		String id = review("anna");
		this.jdbc.sql("UPDATE rule_result SET severity = 'HIGH', penalty = 15 WHERE rule_id = 'SPEC-001'").update();

		as("anna", get("/api/reviews/{id}", id)).andExpect(jsonPath("$.result.findings[0].ruleId").value("SPEC-001"))
			.andExpect(jsonPath("$.result.findings[0].severity").value("HIGH"))
			.andExpect(jsonPath("$.result.rules[0].penalty").value(15));
	}

	@ParameterizedTest
	@EnumSource
	void changesOnlyTheStatus(ReviewStatus status) throws Exception {
		String id = review("anna");
		String other = review("anna");
		this.jdbc.sql("UPDATE review SET status = :status")
			.param("status", status == ReviewStatus.NEW ? "COMPLETED" : "NEW")
			.update();
		List<String> stored = storedResults();
		JsonNode result = open("anna", id).path("result");
		JsonNode untouched = open("anna", other);

		changeStatus("anna", id, "{\"status\": \"" + status + "\"}").andExpect(status().isOk())
			.andExpect(jsonPath("$.status").value(status.name()));

		assertThat(storedResults()).hasSize(32).isEqualTo(stored);
		assertThat(open("anna", id).path("result")).isEqualTo(result);
		assertThat(open("anna", id).path("status").stringValue()).isEqualTo(status.name());
		assertThat(open("anna", other)).isEqualTo(untouched);
	}

	@ParameterizedTest
	@ValueSource(strings = { "{\"status\": \"RESOLVED\"}", "{\"status\": \"completed\"}", "{\"status\": \"\"}",
			"{\"status\": null}", "{\"status\": 2}", "{\"status\": {}}", "{}", "null", "", "{\"status\": " })
	void refusesAnUnknownOrMissingStatus(String body) throws Exception {
		String id = review("anna");
		changeStatus("anna", id, "{\"status\": \"IN_PROGRESS\"}").andExpect(status().isOk());

		changeStatus("anna", id, body).andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

		assertThat(open("anna", id).path("status").stringValue()).isEqualTo("IN_PROGRESS");
	}

	@Test
	void anotherUsersReviewLooksLikeAnUnknownOne() throws Exception {
		String id = review("anna");
		JsonNode before = open("anna", id);
		String completed = "{\"status\": \"COMPLETED\"}";

		String unknown = body(as("ben", get("/api/reviews/{id}", UNKNOWN_ID)).andExpect(status().isNotFound())
			.andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND")));
		for (String unavailable : List.of(id, UNKNOWN_ID, "not-an-id")) {
			assertThat(body(as("ben", get("/api/reviews/{id}", unavailable)).andExpect(status().isNotFound())))
				.isEqualTo(unknown);
			assertThat(body(changeStatus("ben", unavailable, completed).andExpect(status().isNotFound())))
				.isEqualTo(unknown);
			assertThat(body(as("ben", delete("/api/reviews/{id}", unavailable)).andExpect(status().isNotFound())))
				.isEqualTo(unknown);
		}

		assertThat(open("anna", id)).isEqualTo(before);
	}

	@Test
	void deletesOnlyTheChosenReview() throws Exception {
		String other = review("anna");
		review("ben");
		List<String> others = storedRows();
		String id = review("anna");
		assertThat(storedRows()).hasSize(51);

		assertThat(body(as("anna", delete("/api/reviews/{id}", id)).andExpect(status().isNoContent()))).isEmpty();

		assertThat(storedRows()).hasSize(34).isEqualTo(others);
		as("anna", get("/api/reviews")).andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].id").value(other));
		for (MockHttpServletRequestBuilder operation : List.of(get("/api/reviews/{id}", id),
				patch("/api/reviews/{id}", id).contentType(MediaType.APPLICATION_JSON)
					.content("{\"status\": \"COMPLETED\"}"),
				delete("/api/reviews/{id}", id))) {
			as("anna", operation).andExpect(status().isNotFound())
				.andExpect(jsonPath("$.code").value("REVIEW_NOT_FOUND"));
		}
		assertThat(storedRows()).isEqualTo(others);
	}

	@Test
	void refusesEveryOperationFromAPageThatDisplaysAnotherAccount() throws Exception {
		String id = review("anna");
		review("ben");
		JsonNode before = open("anna", id);

		for (String displayed : List.of(accountId("ben"), "", "not-a-number")) {
			for (MockHttpServletRequestBuilder operation : operations(id)) {
				expectAccountChanged(operation.header("X-Displayed-Account", displayed));
			}
		}
		for (MockHttpServletRequestBuilder operation : operations(id)) {
			expectAccountChanged(operation);
		}

		assertThat(open("anna", id)).isEqualTo(before);
	}

	@Test
	void everyOperationNeedsSignInAndEveryChangeNeedsACsrfToken() throws Exception {
		String id = review("anna");
		JsonNode before = open("anna", id);

		for (MockHttpServletRequestBuilder operation : operations(id)) {
			this.mvc.perform(operation.with(csrf()).header("X-Displayed-Account", accountId("anna")))
				.andExpect(status().isUnauthorized());
		}
		for (MockHttpServletRequestBuilder change : operations(id).subList(2, 5)) {
			this.mvc.perform(change.with(user("anna")).header("X-Displayed-Account", accountId("anna")))
				.andExpect(status().isForbidden());
		}

		assertThat(open("anna", id)).isEqualTo(before);
	}

	@Test
	void aSavedReviewIsStillThereAfterSigningInAgain() throws Exception {
		MockHttpSession session = new MockHttpSession();
		String id = review("anna");
		as("anna", get("/api/reviews").session(session)).andExpect(jsonPath("$[0].id").value(id));

		as("anna", post("/api/auth/logout").session(session)).andExpect(status().isNoContent());
		assertThat(session.isInvalid()).isTrue();

		as("anna", get("/api/reviews").session(new MockHttpSession())).andExpect(jsonPath("$.length()").value(1))
			.andExpect(jsonPath("$[0].id").value(id));
		assertThat(open("anna", id).path("score").intValue()).isEqualTo(65);
	}

	/** Every saved review operation. The last three change data. */
	private static List<MockHttpServletRequestBuilder> operations(String id) {
		return List.of(get("/api/reviews"), get("/api/reviews/{id}", id),
				patch("/api/reviews/{id}", id).contentType(MediaType.APPLICATION_JSON)
					.content("{\"status\": \"COMPLETED\"}"),
				post("/api/reviews/{id}/save", id), delete("/api/reviews/{id}", id));
	}

	private void expectAccountChanged(MockHttpServletRequestBuilder operation) throws Exception {
		this.mvc.perform(operation.with(user("anna")).with(csrf()))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.code").value("ACCOUNT_CHANGED"));
	}

	private ResultActions changeStatus(String user, String id, String body) throws Exception {
		return as(user, patch("/api/reviews/{id}", id).contentType(MediaType.APPLICATION_JSON).content(body));
	}

	private JsonNode open(String user, String id) throws Exception {
		return JSON.readTree(body(as(user, get("/api/reviews/{id}", id)).andExpect(status().isOk())));
	}

	/** Sends a request from a page that displays the signed-in user. */
	private ResultActions as(String user, MockHttpServletRequestBuilder request) throws Exception {
		return this.mvc.perform(request.with(user(user)).with(csrf()).header("X-Displayed-Account", accountId(user)));
	}

	private String review(String user) throws Exception {
		return submit(user).path("save").path("reviewId").stringValue();
	}

	private ObjectNode submit(String user) throws Exception {
		String request = JSON.writeValueAsString(Map.of("story", "As a clerk, I want to print an invoice.",
				"expectedAccountId", this.accounts.findOrCreate(user)));
		return (ObjectNode) JSON.readTree(body(
				as(user, post("/api/analyses").contentType(MediaType.APPLICATION_JSON).content(request))
					.andExpect(jsonPath("$.save.state").value("SAVED"))));
	}

	private List<String> storedResults() {
		return this.jdbc.sql("""
				SELECT entry::text FROM review_version entry
				UNION ALL SELECT entry::text FROM rule_result entry
				UNION ALL SELECT entry::text FROM finding entry
				ORDER BY 1
				""").query(String.class).list();
	}

	/** The results together with their reviews: 17 rows for each review. */
	private List<String> storedRows() {
		return Stream
			.concat(this.jdbc.sql("SELECT entry::text FROM review entry ORDER BY 1").query(String.class).list().stream(),
					storedResults().stream())
			.toList();
	}

	private String accountId(String user) {
		return Long.toString(this.accounts.findOrCreate(user));
	}

	private static String body(ResultActions actions) throws Exception {
		return actions.andReturn().getResponse().getContentAsString();
	}

}
