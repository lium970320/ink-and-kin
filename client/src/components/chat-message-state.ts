type ChatMessageIdentity = {
  id: number | string;
  awaitingHistory?: boolean;
  isStreaming?: boolean;
};

export function isSavedChatMessageId(id: unknown): id is number {
  return typeof id === "number" && Number.isSafeInteger(id) && id > 0;
}

export function confirmedChatMessageIds(receipt: object) {
  return {
    user: "userMessageId" in receipt && isSavedChatMessageId(receipt.userMessageId)
      ? receipt.userMessageId : undefined,
    assistant: "assistantMessageId" in receipt && isSavedChatMessageId(receipt.assistantMessageId)
      ? receipt.assistantMessageId : undefined,
  };
}

export function confirmedChatMessageRemovals(receipt: object, requestedIds: readonly number[]) {
  const requested = new Set(requestedIds);
  const confirmed = (ids: unknown) => Array.isArray(ids)
    ? ids.filter((id: unknown): id is number => isSavedChatMessageId(id) && requested.has(id))
    : [];
  const deleted = new Set(confirmed("deletedMessageIds" in receipt ? receipt.deletedMessageIds : undefined));
  const missing = confirmed("missingMessageIds" in receipt ? receipt.missingMessageIds : undefined);
  return { deleted, removed: new Set([...Array.from(deleted), ...missing]) };
}

export type ChatScrollState = {
  tail: ChatMessageIdentity | null;
  latestSavedId: number;
};

/** 回填更旧的历史和移除任何一条消息，都不会把阅读中的用户拉回底部。 */
export function updateChatScroll(messages: readonly ChatMessageIdentity[], previous: ChatScrollState) {
  const last = messages.at(-1);
  if (!last) return { state: previous };
  const newestId = messages.reduce((max, message) => isSavedChatMessageId(message.id) ? Math.max(max, message.id) : max, 0);
  const newMessage = newestId > previous.latestSavedId
    || (typeof last.id === "string" && last.awaitingHistory && last.id !== previous.tail?.id)
    || (last.id === previous.tail?.id && previous.tail.isStreaming && !last.isStreaming);
  return {
    state: { tail: last, latestSavedId: Math.max(previous.latestSavedId, newestId) },
    behavior: !previous.tail ? "auto" as const : newMessage ? "smooth" as const : undefined,
  };
}

/** 缓存刷新可能早于发送回执，也可能晚于删除回执。为这两种顺序保留本地的真实状态。 */
export function mergeChatHistory<T extends ChatMessageIdentity>(
  history: readonly T[], current: readonly T[], deleted: ReadonlySet<number>,
): T[] {
  const saved = history.filter(message => !isSavedChatMessageId(message.id) || !deleted.has(message.id));
  const visibleIds = new Set(saved.map(message => message.id));
  return [...saved, ...current.filter(message => message.awaitingHistory && !visibleIds.has(message.id)
    && (!isSavedChatMessageId(message.id) || !deleted.has(message.id)))];
}

/** 用服务端确认的编号替换本次占位，已从历史载入同一行时只留下历史版本。 */
export function settleChatTurn<T extends ChatMessageIdentity>(
  current: readonly T[], replacements: ReadonlyMap<number | string, T | null>, deleted: ReadonlySet<number>,
): T[] {
  const historyIds = new Set(current.filter(message => !replacements.has(message.id)).map(message => message.id));
  const result: T[] = [];
  for (const message of current) {
    if (!replacements.has(message.id)) {
      result.push(message);
      continue;
    }
    const replacement = replacements.get(message.id);
    if (!replacement || historyIds.has(replacement.id) ||
        (isSavedChatMessageId(replacement.id) && deleted.has(replacement.id))) continue;
    historyIds.add(replacement.id);
    result.push(replacement);
  }
  return result;
}
