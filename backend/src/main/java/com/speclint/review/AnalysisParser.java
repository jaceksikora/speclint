package com.speclint.review;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.speclint.review.AnalysisOutcome.Evaluated;
import com.speclint.review.AnalysisOutcome.Evaluation;
import com.speclint.review.AnalysisOutcome.Finding;
import com.speclint.review.AnalysisOutcome.NotARequirement;
import com.speclint.review.InvalidAnalysisException.Reason;

import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.databind.DatabindException;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Accepts an AI response only if it is complete and consistent. */
final class AnalysisParser {

	/** Ends each finding, so the AI doesn't stop the list early. Its value has no meaning. */
	static final String CLOSING_FIELD = "done";

	private static final JsonMapper JSON = JsonMapper.builder()
		.enable(DeserializationFeature.FAIL_ON_READING_DUP_TREE_KEY)
		.disable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
		.build();

	private AnalysisParser() {
	}

	static AnalysisOutcome parse(String response) {
		JsonNode root = readJson(response);
		requireObject(root, Set.of("analyzable", "rejectionReason", "evaluations"));
		JsonNode analyzable = root.path("analyzable");
		require(analyzable.isBoolean(), Reason.WRONG_STRUCTURE);
		JsonNode evaluations = root.path("evaluations");
		require(!evaluations.isMissingNode(), Reason.MISSING_EVALUATIONS);
		boolean hasEvaluations = !evaluations.isNull();
		if (!analyzable.booleanValue()) {
			require(!hasEvaluations, Reason.UNEXPECTED_EVALUATIONS);
			return new NotARequirement(text(root, "rejectionReason"));
		}
		require(hasEvaluations, Reason.MISSING_EVALUATIONS);
		require(root.path("rejectionReason").isNull(), Reason.INVALID_REJECTION_REASON);
		return new Evaluated(evaluations(evaluations));
	}

	private static JsonNode readJson(String response) {
		if (response == null) {
			throw new InvalidAnalysisException(Reason.MALFORMED_JSON);
		}
		// The parser's own exceptions can quote the response, so they are never passed on.
		try (JsonParser parser = JSON.createParser(response)) {
			JsonNode root = JSON.readTree(parser);
			require(root != null && parser.nextToken() == null, Reason.MALFORMED_JSON);
			return root;
		}
		catch (DatabindException ex) {
			throw new InvalidAnalysisException(Reason.DUPLICATE_FIELD);
		}
		catch (JacksonException ex) {
			throw new InvalidAnalysisException(Reason.MALFORMED_JSON);
		}
	}

	private static Map<Rule, Evaluation> evaluations(JsonNode node) {
		require(node.isObject(), Reason.WRONG_STRUCTURE);
		Map<Rule, Evaluation> evaluations = new EnumMap<>(Rule.class);
		for (String id : node.propertyNames()) {
			Rule rule = Rule.fromId(id).orElseThrow(() -> new InvalidAnalysisException(Reason.UNKNOWN_RULE));
			evaluations.put(rule, evaluation(rule, node.path(id)));
		}
		require(evaluations.size() == Rule.values().length, Reason.MISSING_RULE);
		return evaluations;
	}

	private static Evaluation evaluation(Rule rule, JsonNode node) {
		requireObject(node, Set.of("findings", "status"));
		RuleStatus status = status(node.path("status"));
		require(status != RuleStatus.NOT_APPLICABLE || rule.canBeNotApplicable(), Reason.RULE_ALWAYS_APPLIES);
		List<Finding> findings = findings(node.path("findings"));
		if (status == RuleStatus.FAILED) {
			require(!findings.isEmpty(), Reason.FAILED_WITHOUT_FINDINGS);
		}
		else {
			require(findings.isEmpty(), Reason.UNEXPECTED_FINDINGS);
		}
		return new Evaluation(status, findings);
	}

	private static RuleStatus status(JsonNode node) {
		require(node.isString(), Reason.INVALID_STATUS);
		return switch (node.stringValue().toUpperCase(Locale.ROOT)) {
			case "PASSED" -> RuleStatus.PASSED;
			case "FAILED" -> RuleStatus.FAILED;
			case "NOT_APPLICABLE" -> RuleStatus.NOT_APPLICABLE;
			default -> throw new InvalidAnalysisException(Reason.INVALID_STATUS);
		};
	}

	private static List<Finding> findings(JsonNode node) {
		require(node.isArray(), Reason.WRONG_STRUCTURE);
		List<Finding> findings = new ArrayList<>();
		for (JsonNode finding : node) {
			requireObject(finding, Set.of("explanation", "recommendation", CLOSING_FIELD));
			findings.add(new Finding(text(finding, "explanation"), text(finding, "recommendation")));
		}
		return findings;
	}

	private static String text(JsonNode parent, String field) {
		JsonNode node = parent.path(field);
		require(node.isString(), Reason.BLANK_TEXT);
		// PostgreSQL can't store the null character.
		String text = node.stringValue().replace("\0", "");
		require(!text.isBlank(), Reason.BLANK_TEXT);
		return text;
	}

	private static void requireObject(JsonNode node, Set<String> allowedFields) {
		require(node.isObject(), Reason.WRONG_STRUCTURE);
		require(allowedFields.containsAll(node.propertyNames()), Reason.UNKNOWN_FIELD);
	}

	private static void require(boolean valid, Reason reason) {
		if (!valid) {
			throw new InvalidAnalysisException(reason);
		}
	}

}
