-- Saved reviews. The story text is never stored: no copy, excerpt, title or hash of it. The explanation and
-- recommendation of a finding are written by the AI and pass the privacy check before they are saved.
CREATE TABLE review (
    id UUID PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user (id),
    -- The user's own note about their progress. It never affects the score or findings.
    status VARCHAR(20) NOT NULL DEFAULT 'NEW' CHECK (status IN ('NEW', 'IN_PROGRESS', 'COMPLETED')),
    created_at TIMESTAMPTZ NOT NULL
);

CREATE INDEX review_user_id_created_at ON review (user_id, created_at);

-- One row per scored analysis of the review.
CREATE TABLE review_version (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    review_id UUID NOT NULL REFERENCES review (id),
    version_number INTEGER NOT NULL,
    score INTEGER NOT NULL CHECK (score BETWEEN 0 AND 100),
    model TEXT NOT NULL,
    prompt_version TEXT NOT NULL,
    rule_set_version TEXT NOT NULL,
    scoring_version TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    UNIQUE (review_id, version_number)
);

-- Severity and penalty as they were at the time of the analysis, so later rule changes don't alter old reviews.
CREATE TABLE rule_result (
    version_id BIGINT NOT NULL REFERENCES review_version (id),
    rule_id VARCHAR(20) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL,
    penalty INTEGER NOT NULL,
    PRIMARY KEY (version_id, rule_id)
);

CREATE TABLE finding (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    version_id BIGINT NOT NULL,
    rule_id VARCHAR(20) NOT NULL,
    position INTEGER NOT NULL,
    explanation TEXT NOT NULL,
    recommendation TEXT NOT NULL,
    FOREIGN KEY (version_id, rule_id) REFERENCES rule_result (version_id, rule_id),
    UNIQUE (version_id, rule_id, position)
);
