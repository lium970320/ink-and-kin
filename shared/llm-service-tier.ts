export const LLM_SERVICE_TIERS = ["default", "fast", "ultrafast"] as const;
export type LlmServiceTier = (typeof LLM_SERVICE_TIERS)[number];

export function normalizeLlmServiceTier(value: unknown): LlmServiceTier | null {
  if (typeof value !== "string") return null;
  const normalized = value.trim().toLowerCase();
  if (!normalized || normalized === "auto" || normalized === "inherit") return null;
  return (LLM_SERVICE_TIERS as readonly string[]).includes(normalized)
    ? (normalized as LlmServiceTier)
    : null;
}

/** OpenAI 兼容协议的中转站均可选配通用 service_tier 速度档位，不绑定特定站点或模型。 */
export function supportsRelayServiceTier(providerName?: string | null): boolean {
  const key = (providerName ?? "").trim().toLowerCase();
  if (!key) return false;
  return key !== "claude" && key !== "ollama" && key !== "dify";
}
