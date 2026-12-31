package com.speclint.review;

import java.time.Instant;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.speclint.review.ReviewException.Code;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice(assignableTypes = { ReviewController.class, SavedReviewController.class })
class ReviewExceptionHandler {

	@JsonInclude(JsonInclude.Include.NON_NULL)
	record ErrorResponse(Code code, String message, Instant retryAt) {
	}

	@ExceptionHandler
	ResponseEntity<ErrorResponse> handle(ReviewException ex) {
		return ResponseEntity.status(ex.code().status())
			.body(new ErrorResponse(ex.code(), ex.userMessage(), ex.retryAt()));
	}

	/** Handled here because Spring's default would log part of the unreadable request. */
	@ExceptionHandler
	ResponseEntity<ErrorResponse> handleUnreadable(HttpMessageNotReadableException ex) {
		return handle(new ReviewException(Code.INVALID_REQUEST));
	}

}
