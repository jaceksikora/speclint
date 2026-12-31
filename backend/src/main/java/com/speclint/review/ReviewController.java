package com.speclint.review;

import java.util.UUID;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import com.speclint.review.ReviewService.CompletedReview;
import com.speclint.review.SavedReviewService.SaveResult;
import com.speclint.review.SavedReviewService.SaveState;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReviewController {

	private final ReviewService reviews;

	ReviewController(ReviewService reviews) {
		this.reviews = reviews;
	}

	/** No validation annotations here: Spring would write a rejected story to the log. */
	record AnalysisRequest(String story, Long expectedAccountId) {

		@Override
		public String toString() {
			return "AnalysisRequest[story hidden]";
		}

	}

	/** The result's own fields, with the save state next to them. */
	record AnalysisResponse(@JsonUnwrapped ResultResponse result, SaveResponse save) {
	}

	/** The review ID is missing for a blocked result, and the reason is there only for a blocked one. */
	@JsonInclude(JsonInclude.Include.NON_NULL)
	record SaveResponse(SaveState state, UUID reviewId, PrivacyCheck.Result reason) {
	}

	@PostMapping("/api/analyses")
	AnalysisResponse analyze(@AuthenticationPrincipal OidcUser user, @RequestBody AnalysisRequest request) {
		CompletedReview completed = this.reviews.review(user.getSubject(), request.expectedAccountId(),
				request.story());
		SaveResult save = completed.save();
		return new AnalysisResponse(ResultResponse.of(completed.review(), completed.versions()),
				new SaveResponse(save.state(), save.reviewId(), save.reason()));
	}

}
