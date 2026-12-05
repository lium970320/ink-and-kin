import { describe, expect, it } from "vitest";
import {
  buildSceneCastInstruction,
  extractSceneCastFacts,
  isSceneCastDeliberation,
  normalizeSceneCastFacts,
  type SceneCastRecord,
} from "./scene-cast";

const baseNames = ["柏舟", "钟岚"];
const knownNames = ["程雁", "秦砚", "柏舟", "钟岚"];

function record(sourceId: number, content: string, role: SceneCastRecord["role"] = "user"): SceneCastRecord {
  return { sourceId, role, facts: extractSceneCastFacts(content, { role, baseNames, knownNames }) };
}

describe("场景人物档案", () => {
  it("区分待讨论的新增设想与对已采用人物的查询", () => {
    for (const input of ["考虑加个新人物？", "要不要让程雁出场？", "这两个人物要不要选一个", "要不要采用林舟"]) {
      expect(isSceneCastDeliberation(input)).toBe(true);
      expect(record(1, input).facts).toEqual([]);
    }
    for (const input of ["程雁到底是谁？", "程雁是什么职业？", "程雁和柏舟认识吗？", "程雁这个人物以前就认识柏舟，还是第一次见面？"]) {
      expect(isSceneCastDeliberation(input)).toBe(false);
      expect(record(1, input).facts).toEqual([]);
    }
    expect(record(2, "新角色叫程雁，她之前是谁？").facts).toContainEqual(expect.objectContaining({
      name: "程雁", kind: "presence",
    }));
  });

  it("从续写要求与纠正保留实际关联，从简单陈述识别朋友、表亲和生计", () => {
    const options = { role: "user" as const, baseNames: ["林舟", "苏禾"] };
    const directive = "继续写阿青和林舟谈恋爱";
    expect(extractSceneCastFacts(directive, options)).toContainEqual({
      name: "阿青", kind: "relationship", key: "林舟", text: directive,
    });
    const correction = "阿青不是师傅，你看看之前的故事啊";
    expect(extractSceneCastFacts(correction, options)).toContainEqual({
      name: "阿青", kind: "identity", key: "身份", text: "阿青不是师傅",
    });
    for (const label of ["表妹", "表哥", "朋友", "老朋友"]) {
      const text = `阿青是苏禾的${label}。`;
      expect(extractSceneCastFacts(text, options)).toContainEqual({
        name: "阿青", kind: "relationship", key: "苏禾", text,
      });
    }
    const livelihood = "新人物叫程雁，靠修复古地图为生。";
    expect(extractSceneCastFacts(livelihood, options)).toContainEqual({
      name: "程雁", kind: "identity", key: "职业", text: livelihood,
    });
    expect(extractSceneCastFacts("程雁的职业是修复古地图。", options)).toContainEqual(expect.objectContaining({
      name: "程雁", kind: "identity", key: "职业",
    }));
  });

  it("跨逗号解析具名两人的回指和时间，证据止于明确关系", () => {
    const options = { role: "user" as const, baseNames: ["林舟"] };
    for (const text of [
      "继续写阿青和林舟，两个人白天谈恋爱",
      "接着写林舟与阿青，他们晚上谈恋爱",
      "续写阿青跟林舟，这两人傍晚谈恋爱",
    ]) {
      expect(extractSceneCastFacts(`【${text}，街上起了风。】`, options)).toContainEqual({
        name: "阿青", kind: "relationship", key: "林舟", text,
      });
    }
  });

  it("动作与叠字副词不会吞入既有人名或成为新人", () => {
    const body = "【轻轻走进门口。慢慢站在门边。悄悄来到窗前。阿青抬起身。阿青还站在门口。阿青轻轻走进去。王母走进书屋。】";
    const result = extractSceneCastFacts(body, { role: "assistant", knownNames: ["阿青"] });
    expect(Array.from(new Set(result.map(fact => fact.name))).sort()).toEqual(["王母", "阿青"]);
    expect(extractSceneCastFacts("【程雁还站在门口。】", { role: "assistant", knownNames: ["程雁"] })).toEqual([
      { name: "程雁", kind: "presence", key: "登场", text: "程雁还站在门口。" },
    ]);
  });

  it("按完整姓名拆关系，能够接纳短昵称", () => {
    const relation = "林和光和团团是好友。";
    const facts = record(15, relation).facts;
    expect(facts).toEqual(expect.arrayContaining([
      { name: "林和光", kind: "relationship", key: "团团", text: relation },
      { name: "团团", kind: "relationship", key: "林和光", text: relation },
    ]));
    expect(facts.map(fact => fact.name).sort()).toEqual(["团团", "林和光"]);
  });

  it("把有已知全名支持的单字姓仅作为关系称呼，同姓角色保持独立", () => {
    const names = { role: "user" as const, baseNames: ["林舟", "苏禾"], knownNames: ["王若水"] };
    for (const text of ["王和阿青是同事", "阿青和王是同事", "阿青是王的同事"]) {
      expect(extractSceneCastFacts(text, names)).toEqual([
        { name: "阿青", kind: "relationship", key: "王", text },
      ]);
    }
    const records: SceneCastRecord[] = [
      { sourceId: 15, role: "user", facts: extractSceneCastFacts("阿青是王的同事", names) },
      { sourceId: 16, role: "user", facts: extractSceneCastFacts("阿青与王若水是朋友", names) },
    ];
    const prompt = buildSceneCastInstruction(records, "阿青跟谁是同事？");
    expect(prompt).toContain("阿青是王的同事");
    expect(prompt).toContain("阿青与王若水是朋友");
    expect(prompt).not.toContain("阿青是林舟的同事");
    expect(prompt).not.toContain("阿青是王若水的同事");
    expect(extractSceneCastFacts("走和阿青是同事。王还站在门口。", names))
      .toEqual([]);
    expect(extractSceneCastFacts("王和阿青是同事", { role: "user" })).toEqual([]);
  });

  it("跟随唯一明确介绍承接省略的人名，遇到其他主体、提问或引语就停止跨句承接", () => {
    const options = { role: "user" as const, baseNames: ["苏禾"] };
    const intro = "加一个叫阿禾的人，她是苏禾的表妹，在镇上开书店。";
    expect(extractSceneCastFacts(intro, options)).toEqual(expect.arrayContaining([
      { name: "阿禾", kind: "presence", key: "登场", text: "加一个叫阿禾的人" },
      { name: "阿禾", kind: "relationship", key: "苏禾", text: "加一个叫阿禾的人，她是苏禾的表妹" },
      { name: "阿禾", kind: "identity", key: "职业", text: intro },
    ]));
    const followUp = "新来的女孩叫阿青。她是苏禾的同事。";
    expect(extractSceneCastFacts(followUp, options)).toContainEqual({
      name: "阿青", kind: "relationship", key: "苏禾", text: followUp,
    });
    expect(extractSceneCastFacts("让阿禾进门。", options)).toContainEqual(expect.objectContaining({
      name: "阿禾", kind: "presence", key: "登场",
    }));
    for (const text of [
      "新来的女孩叫阿青，同行的女孩叫阿禾。她是苏禾的同事。",
      "新来的女孩叫阿青。她认识谁？她是苏禾的同事。",
      "新来的女孩叫阿青。“我刚刚来。”她是苏禾的同事。",
      "新来的女孩叫阿青。她是苏禾的同事吗？",
    ]) {
      expect(extractSceneCastFacts(text, options).filter(fact => fact.kind === "relationship")).toEqual([]);
    }
  });

  it("让逐字可信的反思候选补充职业和关系，并拒绝跨角色、假设和引语", () => {
    const job = { name: "程雁", kind: "identity", key: "职业", text: "程雁是地图拓印人。" };
    const relation = { name: "程雁", kind: "relationship", key: "秦砚", text: "程雁是秦砚的漆器上色搭子。" };
    const options = { role: "user" as const, baseNames, knownNames, hints: [job, relation] };
    expect(extractSceneCastFacts(job.text + relation.text, options)).toEqual(expect.arrayContaining([job, relation]));
    const jobWithoutPunctuation = { ...job, text: job.text.slice(0, -1) };
    expect(extractSceneCastFacts(job.text, { ...options, hints: [jobWithoutPunctuation] })).toContainEqual(jobWithoutPunctuation);
    expect(extractSceneCastFacts(`如果${job.text}`, options)).toEqual([]);
    expect(extractSceneCastFacts(`“${job.text}”`, options)).toEqual([]);
    expect(extractSceneCastFacts("程雁是地图拓印材料。程雁来交资料，秦砚是地图拓印人。", options)).toEqual([]);
    expect(extractSceneCastFacts(job.text, { ...options, hints: [{ ...job, text: "程雁是古籍拓印人。" }] })).toEqual([]);
    expect(extractSceneCastFacts(relation.text, { ...options, hints: [{ ...relation, key: "钟岚" }] })).toEqual([]);
  });

  it("通用身份更正消除旧角色断言，保留与该身份无关的关系", () => {
    const rows = [
      record(31, "【程雁是秦砚的姐姐。程雁与秦砚是同事。】", "assistant"),
      record(32, "程雁不是姐姐。"),
    ];
    const instruction = buildSceneCastInstruction(rows, "秦砚和程雁");
    expect(instruction).toContain("程雁不是姐姐");
    expect(instruction).toContain("程雁与秦砚是同事");
    expect(instruction).not.toContain("程雁是秦砚的姐姐");
  });

  it("从自然句保留人物登场、职业、偏好和与另一方见过的原文", () => {
    const input = "有一个新人物，叫程雁，是地图修复师，喜欢旧邮票，已经和柏舟见过一面。";
    const facts = record(3, input).facts;
    expect(facts).toEqual(expect.arrayContaining([
      expect.objectContaining({ name: "程雁", kind: "presence" }),
      expect.objectContaining({ name: "程雁", kind: "identity", key: "职业", text: expect.stringContaining("地图修复师") }),
      expect.objectContaining({ name: "程雁", kind: "detail", key: "偏好", text: expect.stringContaining("旧邮票") }),
      expect.objectContaining({ name: "程雁", kind: "relationship", key: "柏舟", text: expect.stringContaining("见过一面") }),
    ]));
    expect(facts.every(fact => input.includes(fact.text))).toBe(true);
  });

  it("多人共用设定和与多个对象的关系按姓名分别记录", () => {
    const facts = record(4, "程雁、秦砚及钟岚都是书商；程雁认识柏舟和钟岚；秦砚与程雁是同事。").facts;
    for (const name of ["程雁", "秦砚"]) {
      expect(facts).toContainEqual(expect.objectContaining({ name, kind: "identity", key: "职业" }));
    }
    expect(facts).toContainEqual(expect.objectContaining({ name: "程雁", kind: "relationship", key: "柏舟" }));
    expect(facts).toContainEqual(expect.objectContaining({ name: "程雁", kind: "relationship", key: "钟岚" }));
    expect(facts).toContainEqual(expect.objectContaining({ name: "程雁", kind: "relationship", key: "秦砚" }));
    expect(facts).toContainEqual(expect.objectContaining({ name: "秦砚", kind: "relationship", key: "程雁" }));
    expect(facts.every(fact => !baseNames.includes(fact.name))).toBe(true);
  });

  it("只接受有当前原文支持的反思名字，拒绝猜测、对白、名单和普通词语", () => {
    const speculative = "【程雁说：“秦砚是柏舟的师傅。”】程雁是书商。角色：程雁、秦砚。";
    expect(record(5, speculative, "assistant").facts).toEqual([]);
    expect(record(6, "【程雁可能认识柏舟。】小心走进书店。").facts).toEqual([]);
    expect(record(6, "【程雁说是柏舟的老师。小雨落在门口。】", "assistant").facts).toEqual([]);
    expect(record(6, "来个新人物小雨。小雨是书商。").facts).toContainEqual(expect.objectContaining({
      name: "小雨", kind: "identity", key: "职业",
    }));
    expect(record(7, "【这时，程雁走进书店。两人仍在等。】", "assistant").facts).toContainEqual(expect.objectContaining({
      name: "程雁", kind: "presence", text: expect.stringContaining("走进书店"),
    }));
    const options = {
      role: "user" as const, baseNames,
      hints: { facts: [{ name: "青竹", kind: "relationship", key: "柏舟", text: "青竹与柏舟曾经是朋友。" }] },
    };
    expect(extractSceneCastFacts("柏舟走进了书店。", options)).toEqual([]);
    const evidenced = extractSceneCastFacts("青竹与柏舟是同事。", options);
    expect(evidenced).toEqual([{ name: "青竹", kind: "relationship", key: "柏舟", text: "青竹与柏舟是同事。" }]);
  });

  it("优先保留用户最新纠正，并继续累积没有冲突的身份和关系", () => {
    const records = [
      record(10, "程雁是书商。她朝门口走去。"),
      record(11, "【程雁是柏舟的师傅。程雁和柏舟早就相识。】", "assistant"),
      record(12, "程雁不是师傅。程雁不是书商，而是地图修复师。"),
      record(13, "【程雁是木匠。程雁和秦砚是同事。】", "assistant"),
      record(14, "程雁擅长修补古籍。"),
    ];
    const instruction = buildSceneCastInstruction(records.reverse(), "程雁会什么？她认识柏舟吗？");
    expect(instruction).toContain("程雁不是师傅");
    expect(instruction).toContain("地图修复师");
    expect(instruction).toContain("程雁和柏舟早就相识");
    expect(instruction).toContain("程雁和秦砚是同事");
    expect(instruction).toContain("程雁擅长修补古籍");
    expect(instruction).not.toContain("程雁是木匠");
    expect(instruction).not.toContain("程雁是柏舟的师傅");
    expect(instruction).toContain("未交代的关系或知情状态继续未知");
  });

  it("优先使用问到的人物，限制提示体积且不丢弃输入历史", () => {
    const result = record(1, "程雁是地图修复师。");
    const history: SceneCastRecord[] = [
      result,
      ...Array.from({ length: 35 }, (_, index) => ({
        sourceId: index + 2,
        role: "user" as const,
        facts: [{ name: `余${String.fromCharCode(0x5b81 + index)}`, kind: "identity" as const, key: "职业", text: `余${String.fromCharCode(0x5b81 + index)}是书商。` }],
      })),
    ];
    const instruction = buildSceneCastInstruction(history, "程雁后来怎么样？");
    expect(instruction).toContain("- 程雁：");
    expect(instruction.length).toBeLessThanOrEqual(2_400);
    expect(history).toHaveLength(36);
    expect(buildSceneCastInstruction(history, "谁是地图修复师？")).toContain("- 程雁：");
  });

  it("兼容合法旧 JSON，只保留字段和证据都可用的记录", () => {
    const fact = { name: "程雁", kind: "relationship", key: "柏舟", text: "程雁与柏舟是同事。" };
    expect(normalizeSceneCastFacts([
      fact,
      { ...fact, key: "其他人" },
      { ...fact, name: "对象" },
      { ...fact, kind: "guess" },
      null,
    ])).toEqual([fact]);
    expect(normalizeSceneCastFacts({ facts: [fact] })).toEqual([]);
  });
});
