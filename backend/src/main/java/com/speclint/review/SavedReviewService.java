package com.speclint.review;

import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;

import com.speclint.account.AccountService;
import com.speclint.review.ReviewDraft.Versions;
import com.speclint.review.ReviewException.Code;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.TransactionException;

/** Saves reviews, and opens, changes and deletes them for their owner. It has no access to the AI, so retrying a save can never start another analysis. */
@Service
class SavedReviewService {

	private static final Logger log = LoggerFactory.getLogger(SavedReviewService.class);

	private final AccountService accounts;

	private final ReviewStore store;

	private final PendingSaves pending;

	private final Clock clock;

	SavedReviewService(AccountService accounts, ReviewStore store, PendingSaves pending, Clock clock) {
		this.accounts = accounts;
		this.store = store;
		this.pending = pending;
		this.clock = clock;
	}

	enum SaveState {

		SAVED, BLOCKED, FAILED

	}

	/** The review ID is null for a blocked result, and the reason is null for every other one. */
	record SaveResult(SaveState state, UUID reviewId, PrivacyCheck.Result reason) {
	}

	/** Saves a new review if it passes the privacy check. A failed save can be retried for 30 minutes. */
	SaveResult save(String googleSubject, long accountId, String story, ScoredReview review, Versions versions) {
		PrivacyCheck.Result privacy = PrivacyCheck.check(story, review);
		if (privacy != PrivacyCheck.Result.CLEAR) {
			return new SaveResult(SaveState.BLOCKED, null, privacy);
		}
		ReviewDraft draft = new ReviewDraft(UUID.randomUUID(), accountId, this.clock.instant(), review, versions);
		try {
			this.store.save(draft);
			return new SaveResult(SaveState.SAVED, draft.reviewId(), null);
		}
		catch (DataAccessException | TransactionException ex) {
			logFailure(draft.reviewId(), ex);
			this.pending.add(googleSubject, draft);
			return new SaveResult(SaveState.FAILED, draft.reviewId(), null);
		}
	}

	/** Succeeds without writing if the review is already saved. */
	void retrySave(String googleSubject, String displayedAccount, String id) {
		UUID reviewId = null;
		try {
			long accountId = requireDisplayedAccount(googleSubject, displayedAccount);
			reviewId = parse(id).orElseThrow(() -> new ReviewException(Code.SAVE_NOT_AVAILABLE));
			// Read before the database: a parallel retry removes this result only after saving it.
			Optional<ReviewDraft> draft = this.pending.find(googleSubject, reviewId);
			if (this.store.find(accountId, reviewId).isEmpty()) {
				this.store.save(draft.orElseThrow(() -> new ReviewException(Code.SAVE_NOT_AVAILABLE)));
			}
			this.pending.remove(googleSubject, reviewId);
		}
		catch (DataAccessException | TransactionException ex) {
			logFailure(reviewId, ex);
			throw new ReviewException(Code.SAVE_FAILED);
		}
	}

	List<ReviewSummary> list(String googleSubject, String displayedAccount) {
		return this.store.list(requireDisplayedAccount(googleSubject, displayedAccount));
	}

	/** Another user's review and a malformed ID get the same answer as a review that doesn't exist. */
	SavedReview open(String googleSubject, String displayedAccount, String id) {
		long accountId = requireDisplayedAccount(googleSubject, displayedAccount);
		return parse(id).flatMap(reviewId -> this.store.find(accountId, reviewId))
			.orElseThrow(() -> new ReviewException(Code.REVIEW_NOT_FOUND));
	}

	/** Changes only the user's own note. The score and findings stay as they are. */
	ReviewStatus changeStatus(String googleSubject, String displayedAccount, String id, String newStatus) {
		long accountId = requireDisplayedAccount(googleSubject, displayedAccount);
		ReviewStatus status = Stream.of(ReviewStatus.values())
			.filter(value -> value.name().equals(newStatus))
			.findFirst()
			.orElseThrow(() -> new ReviewException(Code.INVALID_REQUEST));
		if (parse(id).filter(reviewId -> this.store.updateStatus(accountId, reviewId, status)).isEmpty()) {
			throw new ReviewException(Code.REVIEW_NOT_FOUND);
		}
		return status;
	}

	/** Permanent. Usage limits don't change, because they are counted separately from saved reviews. */
	void delete(String googleSubject, String displayedAccount, String id) {
		long accountId = requireDisplayedAccount(googleSubject, displayedAccount);
		UUID reviewId = parse(id).filter(parsed -> this.store.delete(accountId, parsed))
			.orElseThrow(() -> new ReviewException(Code.REVIEW_NOT_FOUND));
		// A saved review can still be waiting if its save succeeded without an answer. A retry would bring it back.
		this.pending.remove(googleSubject, reviewId);
	}

	/**
	 * The session alone decides whose reviews these are. The displayed account may be out of date after a
	 * switch in another tab, and one user's data must not appear under another user's email.
	 */
	private long requireDisplayedAccount(String googleSubject, String displayedAccount) {
		long accountId = this.accounts.findOrCreate(googleSubject);
		if (!Long.toString(accountId).equals(displayedAccount)) {
			throw new ReviewException(Code.ACCOUNT_CHANGED);
		}
		return accountId;
	}

	private static Optional<UUID> parse(String id) {
		try {
			return Optional.of(UUID.fromString(id));
		}
		catch (IllegalArgumentException ex) {
			return Optional.empty();
		}
	}

	/** Only the exception's class, because its message can contain the row with the finding text. */
	private static void logFailure(UUID reviewId, Exception ex) {
		log.warn("Could not save review {}: {}", reviewId, ex.getClass().getName());
	}

}
