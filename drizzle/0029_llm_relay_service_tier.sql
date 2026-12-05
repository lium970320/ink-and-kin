-- mirrai: idempotent-migration
ALTER TABLE "llm_provider_relays"
ADD COLUMN IF NOT EXISTS "serviceTier" varchar(16);
