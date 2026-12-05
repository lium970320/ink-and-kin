import { type ReactElement } from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it, vi } from "vitest";
import { ChatMessageActions, ChatMessageDeletionDialog } from "./ChatMessageActions";
import {
  confirmedChatMessageIds,
  confirmedChatMessageRemovals,
  isSavedChatMessageId,
  mergeChatHistory,
  settleChatTurn,
  updateChatScroll,
} from "./chat-message-state";

type TestMessage = { id: number | string; awaitingHistory?: boolean; isStreaming?: boolean };

describe("主聊天删除交互", () => {
  it("始终呈现可用键盘或触屏打开的消息操作入口，菜单分别触发单删或选择", () => {
    const onSelect = vi.fn();
    const onDelete = vi.fn();
    const element = ChatMessageActions({
      selecting: false, selected: false, alignRight: true, disabled: false, onSelect, onDelete,
    });
    const html = renderToStaticMarkup(element);
    expect(html).toContain('aria-label="消息操作"');
    expect(html).toContain('aria-haspopup="menu"');

    type Item = ReactElement<{ onSelect: () => void; children: unknown[] }>;
    const [, menu] = (element.props as { children: [ReactElement, ReactElement<{ children: Item[] }>] }).children;
    const [select, remove] = menu.props.children;
    expect(select.props.children).toContain("多选消息");
    expect(remove.props.children).toContain("删除这条消息");
    select.props.onSelect();
    remove.props.onSelect();
    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onDelete).toHaveBeenCalledTimes(1);
  });

  it("多选模式给每整条消息一个可切换的复选框", () => {
    const onSelect = vi.fn();
    const onDelete = vi.fn();
    const toggled = ChatMessageActions({
      selecting: true, selected: true, alignRight: false, disabled: false, onSelect, onDelete,
    });
    const html = renderToStaticMarkup(toggled);
    expect(html.match(/role="checkbox"/g)).toHaveLength(1);
    expect(html).toContain('aria-checked="true"');
    (toggled.props as { onClick: () => void }).onClick();
    expect(onSelect).toHaveBeenCalledTimes(1);
    expect(onDelete).not.toHaveBeenCalled();
  });

  it("只认服务端真实编号，无编号或失败的占位不能成为可删消息", () => {
    expect(confirmedChatMessageIds({ userMessageId: 33, assistantMessageId: 34 })).toEqual({ user: 33, assistant: 34 });
    expect(confirmedChatMessageIds({ suppressed: true })).toEqual({ user: undefined, assistant: undefined });
    expect(confirmedChatMessageIds({ userMessageId: "33", assistantMessageId: 0 })).toEqual({ user: undefined, assistant: undefined });
    expect(isSavedChatMessageId("temp-33")).toBe(false);
    expect(isSavedChatMessageId("stream-34")).toBe(false);
  });

  it("收到回执时替换占位；刷新较快也只保留一份真实行", () => {
    const awaitingHistory = true;
    const pending: TestMessage[] = [{ id: "temp", awaitingHistory }, { id: "stream", awaitingHistory, isStreaming: true }];
    const saved = [{ id: 33, awaitingHistory }, { id: 34, awaitingHistory }];
    const replacements = new Map<TestMessage["id"], TestMessage>([
      ["temp", saved[0]], ["stream", saved[1]],
    ]);
    expect(settleChatTurn(pending, replacements, new Set())).toEqual(saved);
    const raced = mergeChatHistory([{ id: 33 }], pending, new Set());
    expect(settleChatTurn(raced, replacements, new Set())).toEqual([{ id: 33 }, saved[1]]);
  });

  it("晚到的历史和较早发出的发送回执都无法让已删消息复现", () => {
    const deleted = new Set([33, 34]);
    const stale = [{ id: 32 }, { id: 33 }, { id: 34 }];
    const local = [{ id: 35, awaitingHistory: true }];
    expect(mergeChatHistory(stale, local, deleted)).toEqual([{ id: 32 }, local[0]]);
    const pending: TestMessage[] = [{ id: "temp", awaitingHistory: true }];
    const replacements = new Map<TestMessage["id"], TestMessage>([["temp", { id: 33 }]]);
    expect(settleChatTurn([...pending, { id: 32 }], replacements, deleted)).toEqual([{ id: 32 }]);
  });

  it("混合回执只清理实际删除和明确缺失的本次记录，提示条数只算新删行", () => {
    const receipt = confirmedChatMessageRemovals({
      deletedMessageIds: [33, 33, 99, "34"],
      missingMessageIds: [34, 33, 98, "35"],
    }, [33, 34, 35]);
    expect(Array.from(receipt.deleted)).toEqual([33]);
    expect(Array.from(receipt.removed)).toEqual([33, 34]);
    expect(mergeChatHistory([{ id: 33 }, { id: 34 }, { id: 35 }], [], receipt.removed)).toEqual([{ id: 35 }]);
  });

  it("另一个端先删除时，已确认缺失的真实编号不再被迟到历史或等待确认的本地行带回", () => {
    const receipt = confirmedChatMessageRemovals({ deletedMessageIds: [], missingMessageIds: [34] }, [34, 35]);
    const local: Array<{ id: number; awaitingHistory?: boolean }> = [{ id: 34, awaitingHistory: true }, { id: 35, awaitingHistory: true }];
    expect(receipt.deleted.size).toBe(0);
    expect(mergeChatHistory([{ id: 34 }], local, receipt.removed)).toEqual([local[1]]);
    expect(mergeChatHistory([], local, receipt.removed)).toEqual([local[1]]);
  });

  it("确认框说明下一次模型上下文，只有涉及场景助手回复才强调台词和旁白整条删除", () => {
    const common = { open: true, count: 2, submitting: false, error: "", onCancel: vi.fn(), onConfirm: vi.fn() };
    const mixed = ChatMessageDeletionDialog({ ...common, includesSceneReply: true });
    const daily = ChatMessageDeletionDialog({ ...common, includesSceneReply: false });
    expect(JSON.stringify(mixed)).toContain("从聊天记录和下一次模型上下文中移除");
    expect(JSON.stringify(mixed)).toContain("各人物的台词和旁白，会一起删除");
    expect(JSON.stringify(daily)).not.toContain("各人物的台词和旁白");
    (mixed.props as { onOpenChange: (open: boolean) => void }).onOpenChange(false);
    expect(common.onCancel).toHaveBeenCalledTimes(1);
  });

  it("单删、多删及补回较旧消息不会强制滚动，真正新消息仍触发滚动", () => {
    const initial = updateChatScroll([{ id: 34 }, { id: 35 }], { tail: null, latestSavedId: 0 });
    expect(initial.behavior).toBe("auto");
    expect(updateChatScroll([{ id: 35 }], initial.state).behavior).toBeUndefined();
    const afterDelete = updateChatScroll([], initial.state);
    expect(afterDelete.behavior).toBeUndefined();
    expect(updateChatScroll([{ id: 32 }, { id: 33 }], afterDelete.state).behavior).toBeUndefined();
    expect(updateChatScroll([{ id: 32 }, { id: 36 }], afterDelete.state).behavior).toBe("smooth");
    expect(updateChatScroll([{ id: "stream-36", awaitingHistory: true, isStreaming: true }], afterDelete.state).behavior).toBe("smooth");
  });
});
