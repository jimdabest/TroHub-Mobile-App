CREATE TABLE admin_audit_log (
    id UUID PRIMARY KEY,
    actor_id UUID,
    actor_username VARCHAR(50),
    action VARCHAR(50) NOT NULL,
    target_type VARCHAR(50) NOT NULL,
    target_id VARCHAR(64),
    reason VARCHAR(500),
    before_data TEXT,
    after_data TEXT,
    created_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_admin_audit_log_created ON admin_audit_log (created_at DESC);

CREATE TABLE moderation_flag (
    id UUID PRIMARY KEY,
    user_id UUID,
    target_type VARCHAR(50) NOT NULL,
    target_id VARCHAR(64),
    severity VARCHAR(20) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(20) NOT NULL,
    resolved_by_id UUID,
    resolved_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL
);
CREATE INDEX idx_moderation_flag_status ON moderation_flag (status, created_at DESC);
CREATE INDEX idx_moderation_flag_user ON moderation_flag (user_id);
