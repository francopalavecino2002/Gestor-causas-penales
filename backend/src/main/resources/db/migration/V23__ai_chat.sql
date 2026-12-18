-- The assistant's chat (ADR-0051) logs each question in ai_assist_use like the hearing draft does:
-- who, when, which case (none when the chat was about everything) and how it went. The question and
-- the answer are not kept.
ALTER TABLE ai_assist_use DROP CONSTRAINT ai_assist_use_feature_ck;
ALTER TABLE ai_assist_use
    ADD CONSTRAINT ai_assist_use_feature_ck CHECK (feature IN ('HEARING_FROM_NOTIFICATION', 'CHAT'));
