import { describe, expect, it, vi } from "vitest";
import {
  correctSceneCastConfirmation,
  hasSceneCastConfirmation,
  selectSceneCastReply,
  stripSceneCastConfirmation,
} from "./scene-cast-confirmation";

describe("场景新人物采用确认纠偏", () => {
  it("检出题外确认并通过重写返回正文，采用用户明确加入的人物", async () => {
    const meta = "先确认一下：确定要采用林舟这个新角色，还是替换原有的人物？";
    const story = "【门开了，林舟把伞放在门边。】\n\n林舟：我来了。";
    const retry = vi.fn().mockResolvedValueOnce(story);

    expect(hasSceneCastConfirmation(meta)).toBe(true);
    const result = await correctSceneCastConfirmation({
      draft: meta,
      sceneCastCue: true,
      systemPrompt: "当前场景在门厅。",
      sceneCastFallback: "林舟按本场景的新人物处理。",
      retry,
    });

    expect(retry).toHaveBeenCalledTimes(1);
    expect(retry.mock.calls[0][0]).toContain("场景新人物纠偏");
    expect(result).toBe(story);
  });

  it("两份草稿都只剩题外确认时，用给定的人物反馈收尾", async () => {
    const meta = "好的，先确认一下。\n\n是不是要把林舟加入本场景，还是替换原来的两个人物？\n\n等你确认后我再续写。";
    const retry = vi.fn().mockResolvedValue(meta);

    const result = await correctSceneCastConfirmation({
      draft: meta,
      sceneCastCue: true,
      systemPrompt: "当前场景在门厅。",
      sceneCastFallback: "林舟按本场景的新人物处理。",
      retry,
    });

    expect(retry).toHaveBeenCalledTimes(1);
    expect(result).toBe("林舟按本场景的新人物处理。");
  });

  it.each(["是否真的采用林舟？", "请确认设定。"])("识别没有附加解释的题外短确认 %s", async meta => {
    const retry = vi.fn().mockResolvedValue(meta);

    expect(hasSceneCastConfirmation(meta)).toBe(true);
    const result = await correctSceneCastConfirmation({
      draft: meta,
      sceneCastCue: true,
      systemPrompt: "当前场景在门厅。",
      sceneCastFallback: "林舟按本场景的新人物处理。",
      retry,
    });

    expect(retry).toHaveBeenCalledTimes(1);
    expect(result).toBe("林舟按本场景的新人物处理。");
  });

  it("开场名单和具名否认分行或分旁白时，仍识别为题外回退并清掉名单", async () => {
    const story = "【阿青轻轻推开门，屋里传来纸张摩擦的声音。】";
    const blocked = [
      "【按照之前的故事设定：】",
      "开场只有林舟和顾远两个人。",
      '【根本没有"阿青"这个人。】',
    ].join("\n\n");
    const raw = story + "\n\n" + blocked;
    const retry = vi.fn().mockResolvedValue(raw);

    expect(hasSceneCastConfirmation(blocked)).toBe(true);
    expect(hasSceneCastConfirmation('【之前的故事设定里只有林舟和顾远。根本没有"阿青"这个人。】')).toBe(true);
    expect(stripSceneCastConfirmation(raw)).toBe(story);

    const result = await correctSceneCastConfirmation({
      draft: raw,
      sceneCastCue: true,
      systemPrompt: "当前场景在门厅。",
      retry,
    });

    expect(retry).toHaveBeenCalledTimes(1);
    expect(result).toBe(story);
  });

  it("原有故事用身份插注和“是……两个人”列举时，连同紧邻补问一起剔除", async () => {
    const reported = [
      "【等一下】",
      "我刚才把故事里的人搞错了。",
      '木工坊的故事里，是苏禾（原身份）和林舟（原身份）两个人。根本没有"阿青"这个人。',
    ].join("\n\n");
    const followup = "你是不是换了另一个场景？\n\n能告诉我你说的阿青是谁吗？";
    const story = "【阿青把修好的铃铛挂回门口。】\n\n刚才是谁敲门？";
    const first = reported + "\n\n" + followup;
    const retry = vi.fn().mockResolvedValueOnce(story);

    expect(hasSceneCastConfirmation(reported)).toBe(true);
    expect(stripSceneCastConfirmation(reported)).toBe("");
    expect(stripSceneCastConfirmation(first)).toBe("");
    expect(stripSceneCastConfirmation(first + "\n\n" + story)).toBe(story);
    expect(hasSceneCastConfirmation(reported.replace("阿青", "林舟"))).toBe(true);

    const result = await correctSceneCastConfirmation({
      draft: first,
      sceneCastCue: true,
      systemPrompt: "当前场景在木工坊。",
      retry,
    });
    expect(retry).toHaveBeenCalledTimes(1);
    expect(result).toBe(story);
  });

  it("剧情里的具名否认和角色台词保持原样，不误判为题外确认", async () => {
    const story = "【门卫翻开登记册。】\n\n村里根本没有阿青这个人。";
    const quoted = "【门卫翻开登记册，低声说道：“村里根本没有阿青这个人。”】";
    const theaterQuote = "【林舟站在剧院后台，低声问道：“你确定要采用这个新角色吗？”】";
    const retry = vi.fn();

    expect(hasSceneCastConfirmation(story)).toBe(false);
    expect(hasSceneCastConfirmation(quoted)).toBe(false);
    expect(hasSceneCastConfirmation(theaterQuote)).toBe(false);
    expect(stripSceneCastConfirmation(story)).toBe(story);

    const result = await correctSceneCastConfirmation({
      draft: story,
      sceneCastCue: true,
      systemPrompt: "当前场景在门口。",
      retry,
    });
    expect(retry).not.toHaveBeenCalled();
    expect(result).toBe(story);
  });

  it("重复题外确认时留下原稿的场景和人物台词", () => {
    const story = "【林舟站在门边，把伞递了过去。】\n\n你确定吗？";
    const first = story + "人物卡只有原有角色，请确认这个新设定是否采用。";
    const second = "林舟这个新名字不在原有角色名单里，不能直接使用。";
    expect(selectSceneCastReply(first, second)).toBe(story);
  });

  it("没有本轮采用信号时不触发纠偏", async () => {
    const options = "【窗外还下着雨。】\n\n你是要采用林舟这个新角色，还是保留原有人物？";
    const retry = vi.fn();
    const result = await correctSceneCastConfirmation({
      draft: options,
      sceneCastCue: false,
      systemPrompt: "当前场景在门厅。",
      retry,
    });
    expect(retry).not.toHaveBeenCalled();
    expect(result).toBe(options);
  });

  it("媒体共用纠偏在重试失败时保留有效正文和附带协议", async () => {
    const story = "【林舟从门口走进来。】\n\n我把照片带来了。";
    const attachment = "[[SCENE_PROMPT]]\n请确认要不要采用这位新角色作为构图素材。\n[[/SCENE_PROMPT]]";
    const draft = story + "\n\n请确认要不要采用林舟这个新角色？\n\n" + attachment;
    const retry = vi.fn().mockRejectedValue(new Error("temporary transport failure"));

    const result = await correctSceneCastConfirmation({
      draft, sceneCastCue: true, systemPrompt: "场景提示", retry,
    });

    expect(retry).toHaveBeenCalledTimes(1);
    expect(result).toContain(story);
    expect(result).toContain(attachment);
    expect(stripSceneCastConfirmation(draft)).toBe(result);
    expect(hasSceneCastConfirmation(result)).toBe(false);
  });

  it("供应商拒答原样放行，不触发新人物确认纠偏", async () => {
    const refusal = "As an AI language model, I cannot fulfill this request.\n请确认要不要采用林舟这个新角色？";
    const retry = vi.fn();

    expect(hasSceneCastConfirmation(refusal)).toBe(false);
    await expect(correctSceneCastConfirmation({
      draft: refusal, sceneCastCue: true, systemPrompt: "场景提示", retry,
    })).resolves.toBe(refusal);
    expect(retry).not.toHaveBeenCalled();
  });
});
