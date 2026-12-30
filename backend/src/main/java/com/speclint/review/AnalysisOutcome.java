package com.speclint.review;

import java.util.List;
import java.util.Map;

/** A validated AI response: either an evaluation of every rule, or the reason the text can't be reviewed. */
sealed interface AnalysisOutcome {

	record Evaluated(Map<Rule, Evaluation> evaluations) implements AnalysisOutcome {

		public Evaluated {
			evaluations = Map.copyOf(evaluations);
			if (evaluations.size() != Rule.values().length) {
				throw new IllegalArgumentException("Every rule needs an evaluation");
			}
		}

	}

	record NotARequirement(String reason) implements AnalysisOutcome {
	}

	record Evaluation(RuleStatus status, List<Finding> findings) {

		public Evaluation {
			findings = List.copyOf(findings);
		}

	}

	record Finding(String explanation, String recommendation) {
	}

}
