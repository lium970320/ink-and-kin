/**
 * 场景记忆缓存的纯函数契约与容量校验。
 *
 * 数据落在 scene_memory_states 表；本文件不访问数据库，只负责把外部 JSON 归一化成
 * 受上限约束的可注入结构，供 db helper 与 Phase 2 的运行时注入共同使用。
 */

export const SCENE_MEMORY_LIMITS = {
  summaryMaxChars: 2_000,
  openThreadsMax: 10,
  pinnedFactsMax: 20,
  recentMessageIdsMax: 12,
} as const;

export type SceneMemoryStoryState = {
  sceneKey: string;
  turn: number;
  startedAt: string;
  updatedAt: string;
  lastMessageId?: number | null;
  lastExitAt?: string | null;
};

export type SceneMemoryOpenThread = {
  id: string;
  summary: string;
  status: "open" | "resolved";
  createdAt?: string | null;
  updatedAt?: string | null;
};

export type SceneMemoryPinnedFact = {
  id: string;
  fact: string;
  source: "user" | "llm";
  createdAt?: string | null;
  sourceMaxMessageId?: number | null;
};

export type SceneMemoryCache = {
  version: 1;
  summary: string | null;
  summarySourceMaxMessageId?: number | null;
  openThreads: SceneMemoryOpenThread[];
  pinnedFacts: SceneMemoryPinnedFact[];
  recentMessageIds: number[];
  updatedAt: string;
};

const REFUSAL_PATTERNS = [
  /^(?:对不起|抱歉|我很抱歉|非常抱歉)[，,。！!]?\s*(?:我)?(?:无法|不能|不便)/,
  /无法(?:协助|提供|生成|完成|总结|提炼|处理).{0,24}(?:内容|请求|对话|摘要|事实|文本)/,
  /违反.{0,12}(?:政策|准则|规定|规范|安全)/,
  /不符合.{0,12}(?:政策|安全|使用|内容)/,
  /涉及.{0,12}(?:内容策略|使用限制|安全政策)/,
  /作为(?:一个)?\s*(?:AI|人工智能|语言模型)/i,
  /\bI(?:'m| am)\s+(?:sorry|unable)\b/i,
  /\bI\s+(?:cannot|can't|won't|will not)\s+(?:assist|help|fulfill|generate|summarize|process|comply|provide)\b/i,
  /\b(?:sorry|apologize),?\s*(?:but\s+)?I\s+(?:cannot|can't)\b/i,
  /\bagainst\s+(?:my|our)\s+(?:policy|guidelines|safety)\b/i,
];

const CLARIFICATION_PATTERNS = [
  /(?:在继续|在续写|在开始)前.{0,20}(?:确认|核对|说明)/,
  /(?:请|先|需要|麻烦).{0,10}(?:确认|核对|澄清|说明一下).{0,24}(?:人物|角色|名字|设定|名单|是否采用|是否替换)/,
  /(?:人物卡|场景卡|开场名单).{0,16}(?:没有|不含|只有).{0,20}(?:请确认|是否|还是)/,
];

const ENGLISH_META_ANALYSIS = /^(?:The user|Let(?:'s| me)|Here is|Okay,|First,|To summarize|Looking at|Analyzing|Based on the (?:conversation|dialogue|transcript))/i;

/** 剥离中转站/模型混入正文里的 <thinking>/<think>/<reasoning>/<analysis> 块（含被截断的未闭合块）。 */
export function stripSceneMemoryReasoning(raw: string): string {
  if (!raw) return "";
  let text = raw.replace(/<(thinking|think|reasoning|analysis)\b[^>]*>[\s\S]*?<\/\1>/gi, "");
  text = text.replace(/<(thinking|think|reasoning|analysis)\b[^>]*>[\s\S]*$/gi, "");
  return text.trim();
}

export function isSceneMemoryRefusal(text: string): boolean {
  const trimmed = text.trim();
  if (!trimmed) return true;
  return REFUSAL_PATTERNS.some(pattern => pattern.test(trimmed));
}

export function isSceneMemoryClarification(text: string): boolean {
  const trimmed = text.trim();
  if (!trimmed) return false;
  return CLARIFICATION_PATTERNS.some(pattern => pattern.test(trimmed));
}

export function isChineseSceneMemorySummary(text: string): boolean {
  const trimmed = text.trim();
  if (!trimmed || ENGLISH_META_ANALYSIS.test(trimmed)) return false;
  const hanCount = (trimmed.match(/[\u4E00-\u9FFF\u3400-\u4DBF]/g) ?? []).length;
  return hanCount >= 8;
}

export function normalizeSceneMemorySummary(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const cleaned = stripSceneMemoryReasoning(raw);
  if (!cleaned) return null;
  if (isSceneMemoryRefusal(cleaned) || isSceneMemoryClarification(cleaned) || !isChineseSceneMemorySummary(cleaned)) {
    return null;
  }
  return clipText(cleaned, SCENE_MEMORY_LIMITS.summaryMaxChars);
}

export function normalizeSceneMemoryModelFact(raw: unknown): string | null {
  if (typeof raw !== "string") return null;
  const cleaned = stripSceneMemoryReasoning(raw).replace(/^[-*•\s]+/, "").trim();
  if (!cleaned) return null;
  if (isSceneMemoryRefusal(cleaned) || isSceneMemoryClarification(cleaned)) return null;
  if (ENGLISH_META_ANALYSIS.test(cleaned)) return null;
  return clipText(cleaned, 320);
}

function clipText(value: string, max: number): string {
  const trimmed = value.trim();
  return trimmed.length > max ? `${trimmed.slice(0, max)}…` : trimmed;
}

function asString(value: unknown): string | null {
  return typeof value === "string" && value.trim() ? value.trim() : null;
}

function asSafeInteger(value: unknown): number | null {
  return typeof value === "number" && Number.isSafeInteger(value) ? value : null;
}

export function buildInitialSceneMemoryStoryState(
  sceneKey: string,
  now = new Date().toISOString(),
): SceneMemoryStoryState {
  const key = (sceneKey ?? "").trim();
  if (!key) throw new Error("scene memory story state requires a scene key");
  return {
    sceneKey: key,
    turn: 0,
    startedAt: now,
    updatedAt: now,
    lastMessageId: null,
    lastExitAt: null,
  };
}

export function normalizeSceneMemoryStoryState(value: unknown): SceneMemoryStoryState | null {
  if (!value || typeof value !== "object" || Array.isArray(value)) return null;
  const state = value as Record<string, unknown>;
  const sceneKey = asString(state.sceneKey);
  const turn = asSafeInteger(state.turn);
  const startedAt = asString(state.startedAt);
  const updatedAt = asString(state.updatedAt);
  if (!sceneKey || turn === null || turn < 0 || !startedAt || !updatedAt) return null;
  const lastMessageId = state.lastMessageId == null ? null : asSafeInteger(state.lastMessageId);
  const lastExitAt = asString(state.lastExitAt);
  return {
    sceneKey,
    turn,
    startedAt,
    updatedAt,
    lastMessageId,
    lastExitAt,
  };
}

export function normalizeSceneMemoryCache(value: unknown): SceneMemoryCache | null {
  if (!value || typeof value !== "object" || Array.isArray(value)) return null;
  const cache = value as Record<string, unknown>;
  const summary = normalizeSceneMemorySummary(cache.summary);
  const rawSummaryMax = cache.summarySourceMaxMessageId == null ? null : asSafeInteger(cache.summarySourceMaxMessageId);
  const summarySourceMaxMessageId = summary && rawSummaryMax && rawSummaryMax > 0 ? rawSummaryMax : null;
  const openThreads = Array.isArray(cache.openThreads)
    ? cache.openThreads
      .map(item => normalizeSceneMemoryOpenThread(item))
      .filter((item): item is SceneMemoryOpenThread => Boolean(item))
      .slice(0, SCENE_MEMORY_LIMITS.openThreadsMax)
    : [];
  const pinnedFacts = Array.isArray(cache.pinnedFacts)
    ? cache.pinnedFacts
      .map(item => normalizeSceneMemoryPinnedFact(item))
      .filter((item): item is SceneMemoryPinnedFact => Boolean(item))
      .slice(0, SCENE_MEMORY_LIMITS.pinnedFactsMax)
    : [];
  const recentMessageIds = Array.isArray(cache.recentMessageIds)
    ? cache.recentMessageIds
      .map(id => asSafeInteger(id))
      .filter((id): id is number => id !== null && id > 0)
      .slice(-SCENE_MEMORY_LIMITS.recentMessageIdsMax)
    : [];
  return {
    version: 1,
    summary,
    ...(summarySourceMaxMessageId !== null ? { summarySourceMaxMessageId } : {}),
    openThreads,
    pinnedFacts,
    recentMessageIds,
    updatedAt: asString(cache.updatedAt) ?? new Date().toISOString(),
  };
}

export function normalizeSceneMemoryOpenThread(value: unknown): SceneMemoryOpenThread | null {
  if (!value || typeof value !== "object" || Array.isArray(value)) return null;
  const thread = value as Record<string, unknown>;
  const id = asString(thread.id);
  const summary = asString(thread.summary);
  if (!id || !summary) return null;
  const status = thread.status === "resolved" ? "resolved" : "open";
  return {
    id: id.slice(0, 80),
    summary: clipText(summary, 240),
    status,
    createdAt: asString(thread.createdAt),
    updatedAt: asString(thread.updatedAt),
  };
}

export function normalizeSceneMemoryPinnedFact(value: unknown): SceneMemoryPinnedFact | null {
  if (!value || typeof value !== "object" || Array.isArray(value)) return null;
  const fact = value as Record<string, unknown>;
  const source = fact.source === "llm" ? "llm" : "user";
  const text = source === "llm" ? normalizeSceneMemoryModelFact(fact.fact) : asString(fact.fact);
  if (!text) return null;
  const rawMax = fact.sourceMaxMessageId == null ? null : asSafeInteger(fact.sourceMaxMessageId);
  return {
    id: (asString(fact.id) ?? `fact-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`).slice(0, 80),
    fact: clipText(text, 320),
    source,
    createdAt: asString(fact.createdAt),
    ...(rawMax && rawMax > 0 ? { sourceMaxMessageId: rawMax } : {}),
  };
}

export function buildInitialSceneMemoryCache(now = new Date().toISOString()): SceneMemoryCache {
  return {
    version: 1,
    summary: null,
    openThreads: [],
    pinnedFacts: [],
    recentMessageIds: [],
    updatedAt: now,
  };
}

export function appendSceneMemoryRecentMessages(
  cache: SceneMemoryCache,
  messageIds: number[],
  now = new Date().toISOString(),
): SceneMemoryCache {
  const ids = messageIds
    .map(id => (Number.isSafeInteger(id) && id > 0 ? id : null))
    .filter((id): id is number => id !== null);
  return {
    ...cache,
    recentMessageIds: [...cache.recentMessageIds, ...ids].slice(-SCENE_MEMORY_LIMITS.recentMessageIdsMax),
    updatedAt: now,
  };
}

export function removeSceneMemoryMessageIds(
  cache: SceneMemoryCache,
  messageIds: number[],
  now = new Date().toISOString(),
): SceneMemoryCache {
  const removed = new Set(messageIds.filter(id => Number.isSafeInteger(id) && id > 0));
  if (removed.size === 0) return cache;
  return {
    ...cache,
    recentMessageIds: cache.recentMessageIds.filter(id => !removed.has(id)),
    updatedAt: now,
  };
}

/**
 * 把场景记忆缓存压缩成可注入系统提示词的一小段。空缓存且尚未推进时返回空串，
 * 避免给新场景强加一段“上次讲到这里”。
 */
export function buildSceneMemoryInstruction(params: {
  turn: number;
  cache: SceneMemoryCache | null;
}): string {
  const cache = params.cache;
  const hasContent = Boolean(
    cache?.summary?.trim()
    || (cache?.openThreads ?? []).some(thread => thread.status === "open")
    || (cache?.pinnedFacts ?? []).length > 0,
  );
  if (params.turn <= 0 && !hasContent) return "";

  const lines: string[] = [];
  const hasPlotContext = Boolean(cache?.summary?.trim()
    || (cache?.openThreads ?? []).some(thread => thread.status === "open"));
  lines.push(params.turn <= 0 && !hasPlotContext
    ? "这是新一段场景对话的第 1 个回复回合，从当前输入重新开场；已确认事实可保留，但不要续接旧段剧情。"
    : `这是这个场景的第 ${Math.max(0, params.turn) + 1} 个回复回合，继续已经发生的剧情，不要重新开场。`);
  if (cache?.summary?.trim()) {
    lines.push(`前情提要：${cache.summary.trim()}`);
  }
  const openThreads = (cache?.openThreads ?? []).filter(thread => thread.status === "open");
  if (openThreads.length > 0) {
    lines.push(`未完成的事：${openThreads.map(thread => thread.summary).join("；")}`);
  }
  const pinnedFacts = cache?.pinnedFacts ?? [];
  if (pinnedFacts.length > 0) {
    lines.push(`场景内已确认事实：${pinnedFacts.map(fact => fact.fact).join("；")}`);
  }
  lines.push(params.turn <= 0 && !hasPlotContext
    ? "这些只是场景内已确认事实，不是旧聊天记录；不要把旧段剧情或台词带入新段，也不要写成日常事实。"
    : "这些只是这个场景的剧情记忆；把它当成上一段的延续，不要写成日常事实，也不要重播开场。");
  return `【场景记忆缓存·上次讲到这里】
${lines.join("\n")}`;
}

