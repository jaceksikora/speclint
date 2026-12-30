-- One row per analysis sent to the AI provider, for usage limits only. Nothing about the story or result.
CREATE TABLE analysis_usage (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES app_user (id),
    started_at TIMESTAMPTZ NOT NULL,
    finished_at TIMESTAMPTZ
);

CREATE INDEX analysis_usage_started_at ON analysis_usage (started_at);
