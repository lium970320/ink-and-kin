-- mirrai: idempotent-migration
CREATE TABLE IF NOT EXISTS "scene_cast_evidence" (
  "messageId" integer PRIMARY KEY REFERENCES "messages" ("id") ON DELETE CASCADE,
  "sourceHash" varchar(32) NOT NULL,
  "facts" jsonb NOT NULL
);
