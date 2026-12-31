package com.speclint.review;

import java.time.Instant;

import org.springframework.http.HttpStatus;

/** A refused or failed request, for a reason the user can be told. */
class ReviewException extends RuntimeException {

	/** Stable codes for the frontend. The names and statuses are part of the API. */
	enum Code {

		INVALID_REQUEST(HttpStatus.BAD_REQUEST, "The request could not be read."),
		STORY_EMPTY(HttpStatus.BAD_REQUEST, "Paste a user story first."),
		STORY_TOO_LONG(HttpStatus.BAD_REQUEST, "The story is longer than 5,000 characters."),
		NOT_A_REQUIREMENT(HttpStatus.UNPROCESSABLE_CONTENT, "This text can't be reviewed as a software requirement."),
		ACCOUNT_CHANGED(HttpStatus.CONFLICT, "The signed-in account has changed. Reload the page and try again."),
		ANALYSIS_RUNNING(HttpStatus.CONFLICT, "You already have an analysis running. Wait for it to finish."),
		USER_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "You have used all your analyses for today."),
		PRODUCT_LIMIT(HttpStatus.TOO_MANY_REQUESTS, "SpecLint has reached its limit of analyses for today."),
		INVALID_ANALYSIS(HttpStatus.BAD_GATEWAY, "The AI service returned an unusable result, so there is no score."),
		AI_BUSY(HttpStatus.SERVICE_UNAVAILABLE, "The AI service is busy."),
		AI_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "Analysis is not available right now."),
		ANALYSIS_TIMEOUT(HttpStatus.GATEWAY_TIMEOUT, "The analysis took longer than 60 seconds and was stopped."),
		SAVE_FAILED(HttpStatus.SERVICE_UNAVAILABLE, "The review could not be saved. Try again."),
		SAVE_NOT_AVAILABLE(HttpStatus.NOT_FOUND,
				"This result can no longer be saved. Run a new review to save one."),
		REVIEW_NOT_FOUND(HttpStatus.NOT_FOUND, "This review was not found.");

		private final HttpStatus status;

		private final String message;

		Code(HttpStatus status, String message) {
			this.status = status;
			this.message = message;
		}

		HttpStatus status() {
			return this.status;
		}

	}

	private final Code code;

	private final String userMessage;

	private final Instant retryAt;

	private ReviewException(Code code, String userMessage, Instant retryAt) {
		// Only the code, so AI text can't reach a log through the exception.
		super(code.name());
		this.code = code;
		this.userMessage = userMessage;
		this.retryAt = retryAt;
	}

	ReviewException(Code code) {
		this(code, code.message, null);
	}

	ReviewException(Code code, Instant retryAt) {
		this(code, code.message, retryAt);
	}

	/** Shows Claude's own explanation of why the text can't be reviewed. */
	static ReviewException notARequirement(String explanation) {
		return new ReviewException(Code.NOT_A_REQUIREMENT, explanation, null);
	}

	Code code() {
		return this.code;
	}

	String userMessage() {
		return this.userMessage;
	}

	/** When trying again makes sense, or null if unknown. */
	Instant retryAt() {
		return this.retryAt;
	}

}
