-- 소비자 함께 사기 모집 명령의 재시도 안전성 및 append-only 감사 이력
-- 설계 근거: docs/table-change-decisions-eunseo.md 결정 2, 5, 7
--            docs/table-redesign-consumer-together-buy.md § 2, § 4, § 5

ALTER TABLE group_buys
    ADD COLUMN creation_idempotency_key VARCHAR(100) NULL;

CREATE UNIQUE INDEX uk_group_buys_organizer_creation_idempotency_key
    ON group_buys (organizer_user_id, creation_idempotency_key);

CREATE TABLE room_transition_audit_logs
(
    id             BIGINT AUTO_INCREMENT PRIMARY KEY,
    group_buy_id   BIGINT       NOT NULL,
    subject_type   VARCHAR(40)  NOT NULL,
    subject_id     BIGINT       NOT NULL,
    event_type     VARCHAR(60)  NOT NULL,
    before_status  VARCHAR(40)  NULL,
    after_status   VARCHAR(40)  NULL,
    before_quantity INT         NULL,
    after_quantity  INT         NULL,
    before_amount   INT         NULL,
    after_amount    INT         NULL,
    actor_user_id  BIGINT       NULL,
    actor_role     VARCHAR(30)  NOT NULL,
    reason_code    VARCHAR(60)  NOT NULL,
    request_id     VARCHAR(100) NOT NULL,
    occurred_at    DATETIME     NOT NULL,
    created_at     DATETIME     NOT NULL,
    CONSTRAINT fk_room_transition_audits_group_buy_id
        FOREIGN KEY (group_buy_id) REFERENCES group_buys (id),
    CONSTRAINT fk_room_transition_audits_actor_user_id
        FOREIGN KEY (actor_user_id) REFERENCES users (id),
    CONSTRAINT uk_room_transition_audits_event_request
        UNIQUE (subject_type, subject_id, event_type, request_id)
);

CREATE INDEX idx_room_transition_audits_room_occurred
    ON room_transition_audit_logs (group_buy_id, occurred_at);
CREATE INDEX idx_room_transition_audits_subject_occurred
    ON room_transition_audit_logs (subject_type, subject_id, occurred_at);
