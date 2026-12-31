package com.speclint.review;

import java.time.Clock;

import com.speclint.account.AccountService;
import com.speclint.review.AnalysisOutcome.Evaluated;
import com.speclint.review.AnalysisOutcome.NotARequirement;
import com.speclint.review.ReviewDraft.Versions;
import com.speclint.review.ReviewException.Code;
import com.speclint.review.SavedReviewService.SaveResult;
import com.speclint.review.StoryAnalyzer.Analysis;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;

/** Runs one review from start to finish. No database transaction is open during the call to Claude. */
@Service
class ReviewService {

	static final int MAX_STORY_LENGTH = 5000;

	private static final Logger log = LoggerFactory.getLogger(ReviewService.class);

	private final AccountService accounts;

	private final UsageLimiter usage;

	private final StoryAnalyzer analyzer;

	private final SavedReviewService savedReviews;

	private final Clock clock;

	ReviewService(AccountService accounts, UsageLimiter usage, StoryAnalyzer analyzer, SavedReviewService savedReviews,
			Clock clock) {
		this.accounts = accounts;
		this.usage = usage;
		this.analyzer = analyzer;
		this.savedReviews = savedReviews;
		this.clock = clock;
	}

	/** The scored review, what produced it, and whether it was saved. */
	record CompletedReview(ScoredReview review, Versions versions, SaveResult save) {
	}

	/**
	 * The session alone decides whose review this is. The expected account is the one the page
	 * displays, which may be out of date after a switch in another tab.
	 */
	CompletedReview review(String googleSubject, Long expectedAccountId, String story) {
		long accountId = this.accounts.findOrCreate(googleSubject);
		if (expectedAccountId == null || expectedAccountId != accountId) {
			throw new ReviewException(Code.ACCOUNT_CHANGED);
		}
		if (story == null || story.isBlank()) {
			throw new ReviewException(Code.STORY_EMPTY);
		}
		if (story.length() > MAX_STORY_LENGTH) {
			throw new ReviewException(Code.STORY_TOO_LONG);
		}
		if (!this.analyzer.isAvailable()) {
			throw new ReviewException(Code.AI_UNAVAILABLE);
		}
		long usageId = this.usage.reserve(accountId);
		try {
			Analysis analysis = analyze(story);
			return switch (analysis.outcome()) {
				// Saved before the analysis counts as finished, so a second submission stays blocked until then.
				case Evaluated evaluated -> complete(googleSubject, accountId, story, evaluated, analysis.model());
				case NotARequirement rejected -> throw ReviewException.notARequirement(rejected.reason());
			};
		}
		finally {
			finish(usageId);
		}
	}

	/** The user has already paid for the result with one analysis, so it is returned even if it wasn't saved. */
	private CompletedReview complete(String googleSubject, long accountId, String story, Evaluated evaluated,
			String model) {
		ScoredReview review = Scorer.score(evaluated);
		Versions versions = new Versions(model, AnalysisPrompt.PROMPT_VERSION, Rule.RULE_SET_VERSION,
				Scorer.SCORING_VERSION);
		return new CompletedReview(review, versions,
				this.savedReviews.save(googleSubject, accountId, story, review, versions));
	}

	private Analysis analyze(String story) {
		try {
			return this.analyzer.analyze(story);
		}
		catch (AnalysisFailedException ex) {
			throw switch (ex.kind()) {
				case TIMEOUT -> new ReviewException(Code.ANALYSIS_TIMEOUT);
				case INVALID -> new ReviewException(Code.INVALID_ANALYSIS);
				case UNAVAILABLE -> new ReviewException(Code.AI_UNAVAILABLE);
				case BUSY -> new ReviewException(Code.AI_BUSY,
						ex.retryAfter().map(wait -> this.clock.instant().plus(wait)).orElse(null));
			};
		}
	}

	private void finish(long usageId) {
		try {
			this.usage.finish(usageId);
		}
		catch (DataAccessException ex) {
			// The result is already paid for, so still show it. The user can start again after 90 seconds.
			log.warn("Could not mark analysis {} as finished", usageId);
		}
	}

}
