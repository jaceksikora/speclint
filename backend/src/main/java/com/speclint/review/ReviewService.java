package com.speclint.review;

import java.time.Clock;

import com.speclint.account.AccountService;
import com.speclint.review.AnalysisOutcome.Evaluated;
import com.speclint.review.AnalysisOutcome.NotARequirement;
import com.speclint.review.ReviewException.Code;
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

	private final Clock clock;

	ReviewService(AccountService accounts, UsageLimiter usage, StoryAnalyzer analyzer, Clock clock) {
		this.accounts = accounts;
		this.usage = usage;
		this.analyzer = analyzer;
		this.clock = clock;
	}

	/** The scored review, with the name of the model that produced it. */
	record CompletedReview(ScoredReview review, String model) {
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
				case Evaluated evaluated -> new CompletedReview(Scorer.score(evaluated), analysis.model());
				case NotARequirement rejected -> throw ReviewException.notARequirement(rejected.reason());
			};
		}
		finally {
			finish(usageId);
		}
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
