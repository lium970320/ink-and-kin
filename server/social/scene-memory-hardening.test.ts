import { describe, expect, it } from "vitest";
import {
  isChineseSceneMemorySummary,
  isSceneMemoryClarification,
  isSceneMemoryRefusal,
  normalizeSceneMemoryCache,
  normalizeSceneMemoryModelFact,
  normalizeSceneMemorySummary,
  stripSceneMemoryReasoning,
} from "./scene-memory";

describe("场景记忆防误收与来源边界归一化", () => {
  it("剥离闭合与未闭合的思考标签", () => {
    expect(stripSceneMemoryReasoning("<thinking>internal</thinking>林舟和苏禾在江边茶馆约定次日再见。")).toBe(
      "林舟和苏禾在江边茶馆约定次日再见。",
    );
    expect(stripSceneMemoryReasoning("<analysis>The user wants a summary that got truncated...")).toBe("");
  });

  it("拦截拒答、纯英文元分析和场外澄清，不影响正常中文摘要", () => {
    expect(isSceneMemoryRefusal("I'm sorry, I cannot assist with this request.")).toBe(true);
    expect(isSceneMemoryRefusal("抱歉，我无法协助生成该段摘要。")).toBe(true);
    expect(isChineseSceneMemorySummary("The user wants a concise summary of the dialogue.")).toBe(false);
    expect(isSceneMemoryClarification("在继续前请先确认人物名单里是否采用新角色。")).toBe(true);

    expect(normalizeSceneMemorySummary("I cannot summarize this.")).toBeNull();
    expect(normalizeSceneMemorySummary("<think>plan</think>林舟在灯下整理旧信件，与苏禾约定明早一同前往旧书店。")).toBe(
      "林舟在灯下整理旧信件，与苏禾约定明早一同前往旧书店。",
    );
  });

  it("自动提炼事实拒绝英文拒答与场外澄清，手填事实原样保留并带 sourceMaxMessageId", () => {
    expect(normalizeSceneMemoryModelFact("Sorry, I can't help with that.")).toBeNull();
    expect(normalizeSceneMemoryModelFact("林舟和苏禾约好周末去旧书市。")).toBe("林舟和苏禾约好周末去旧书市。");

    const normalized = normalizeSceneMemoryCache({
      version: 1,
      summary: "<analysis>truncated analysis",
      summarySourceMaxMessageId: 42,
      openThreads: [],
      pinnedFacts: [
        { id: "f1", fact: "Sorry, I cannot process this.", source: "llm", sourceMaxMessageId: 40 },
        { id: "f2", fact: "林舟把钥匙交给了苏禾。", source: "llm", sourceMaxMessageId: 42 },
        { id: "f3", fact: "两人常去南门旧书店。", source: "user" },
      ],
      recentMessageIds: [40, 41, 42],
      updatedAt: "2026-12-05T00:00:00.000Z",
    });

    expect(normalized?.summary).toBeNull();
    expect(normalized?.summarySourceMaxMessageId).toBeUndefined();
    expect(normalized?.pinnedFacts.map(f => f.id)).toEqual(["f2", "f3"]);
    expect(normalized?.pinnedFacts[0]?.sourceMaxMessageId).toBe(42);
  });
});
