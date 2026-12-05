import { createHash } from "node:crypto";
import { sql } from "drizzle-orm";
import { afterAll, beforeAll, beforeEach, describe, expect, it } from "vitest";
import { getDb } from "../db";
import { readSceneCastForMemory } from "./scene-cast-store";
import { extractSceneCastFacts } from "./scene-cast";

const testUrl = process.env.MIRRAI_SCENE_CAST_TEST_DATABASE_URL;
const databaseSuite = testUrl ? describe : describe.skip;
const scope = { userId: 1, personaId: 2, sceneId: 3 };

async function query(statement: ReturnType<typeof sql>) {
  const db = await getDb();
  if (!db) throw new Error("测试数据库未连接");
  return (await db.execute(statement)).rows;
}

async function message(content: string, input: Partial<typeof scope> & {
  role?: "user" | "assistant"; override?: boolean;
} = {}) {
  const [row] = await query(sql`INSERT INTO messages ("userId", "personaId", "sceneId", role, content, "contextOverride")
    VALUES (${input.userId ?? scope.userId}, ${input.personaId ?? scope.personaId}, ${input.sceneId ?? scope.sceneId},
      ${input.role ?? "user"}, ${content}, ${input.override ?? null}) RETURNING id`);
  return Number(row.id);
}

const bodyHash = (content: string) => createHash("md5").update(content).digest("hex");

databaseSuite("人物档案的只读归档回查", () => {
  let isolated = false;
  beforeAll(async () => {
    const url = new URL(testUrl!);
    if (!["postgresql:", "postgres:"].includes(url.protocol) || !["127.0.0.1", "localhost"].includes(url.hostname)
      || !url.port || url.port === "5434" || !url.pathname.startsWith("/mirrai_scene_cast_test")) {
      throw new Error("此回归只允许隔离的本机测试数据库");
    }
    process.env.DATABASE_URL = testUrl!;
    isolated = true;
    await query(sql`CREATE TABLE IF NOT EXISTS messages (
      id serial PRIMARY KEY, "userId" int NOT NULL, "personaId" int NOT NULL, "sceneId" int,
      role text NOT NULL, content text NOT NULL, "messageType" text DEFAULT 'text' NOT NULL,
      "contextOverride" boolean, mode varchar(16) DEFAULT 'scene' NOT NULL
    )`);
    await query(sql`CREATE TABLE IF NOT EXISTS scene_cast_evidence (
      "messageId" int PRIMARY KEY REFERENCES messages(id) ON DELETE CASCADE,
      "sourceHash" varchar(32) NOT NULL, facts jsonb NOT NULL
    )`);
    await query(sql`CREATE TABLE IF NOT EXISTS persona_runtime_states (
      id serial PRIMARY KEY, "userId" int NOT NULL, "personaId" int NOT NULL,
      "stateKey" varchar(120) NOT NULL, payload jsonb NOT NULL DEFAULT '{}'::jsonb,
      "updatedAt" timestamp DEFAULT now() NOT NULL
    )`);
  });

  beforeEach(async () => {
    await query(sql`TRUNCATE scene_cast_evidence, messages, persona_runtime_states RESTART IDENTITY`);
  });

  afterAll(async () => {
    if (!isolated) return;
    const db = await getDb();
    await (db as unknown as { $client?: { end?: () => Promise<void> } } | null)?.$client?.end?.();
  });

  it("陈旧未建档原文可补出场和职业，助手晚写的矛盾不覆盖用户更正", async () => {
    const intro = "加一个叫程雁的人，她是地图修复师。程雁和秦砚是朋友。";
    const earlyId = await message(intro);
    await query(sql`INSERT INTO messages ("userId", "personaId", "sceneId", role, content)
      SELECT ${scope.userId}, ${scope.personaId}, ${scope.sceneId}, 'user', '雨停了。' FROM generate_series(1, 70)`);
    const correction = "程雁不是师傅。程雁和秦砚是同事。";
    const correctionId = await message(correction);
    await message("孟佳是老师。", { sceneId: 4 });
    await message("何双是向导。", { userId: 9 });
    await message("谢源是船长。", { personaId: 9 });
    const contradiction = "【程雁是秦砚的师傅。】";
    const recentId = await message(contradiction, { role: "assistant" });
    await message("林河是医生。");

    const result = await readSceneCastForMemory({ ...scope, cutoffMessageId: recentId, baseNames: ["秦砚", "周薇"], focus: "程雁" });
    expect(result.instruction).toContain("第三人称");
    expect(result.names).toEqual(["程雁"]);
    expect(result.instruction).toContain("- 程雁：");
    expect(result.instruction).toContain("地图修复师");
    expect(result.instruction).toContain("程雁和秦砚是同事");
    expect(result.instruction).toContain("程雁不是师傅");
    for (const excluded of ["程雁是秦砚的师傅", "孟佳", "何双", "谢源", "林河"]) {
      expect(result.instruction).not.toContain(excluded);
    }
    expect(result.sourceMessageIds).toEqual([earlyId, correctionId, recentId]);
    expect(result.sourceMaxMessageId).toBe(recentId);
    expect(result.sourceHashes).toContainEqual({ id: earlyId, hash: bodyHash(intro) });
    expect(await query(sql`SELECT * FROM scene_cast_evidence`)).toEqual([]);
  });

  it("采纳强制纳入的原文，排除重开边界、编辑前档案、删除和助手追问", async () => {
    const forcedId = await message("Alice是老师。", { override: true });
    await message("何青是向导。");
    const beforeId = await message("叶舟是医生。");
    await query(sql`INSERT INTO persona_runtime_states ("userId", "personaId", "sceneContextBoundaries")
      VALUES (${scope.userId}, ${scope.personaId}, ${JSON.stringify({ [scope.sceneId]: beforeId })}::jsonb)`);
    await message("吴月是护士。", { override: false });

    const oldText = "林舟是木匠。";
    const editedId = await message(oldText);
    const oldFacts = extractSceneCastFacts(oldText, { role: "user" });
    await query(sql`INSERT INTO scene_cast_evidence ("messageId", "sourceHash", facts)
      VALUES (${editedId}, ${bodyHash(oldText)}, ${JSON.stringify(oldFacts)}::jsonb)`);
    await query(sql`UPDATE messages SET content = '林舟是船长。' WHERE id = ${editedId}`);

    const meta = "【你想让我写成这样，宋然是医生，还是说她是其他人？】";
    const metaId = await message(meta, { role: "assistant" });
    const badFact = { name: "宋然", kind: "identity", key: "职业", text: "宋然是医生" };
    await query(sql`INSERT INTO scene_cast_evidence ("messageId", "sourceHash", facts)
      VALUES (${metaId}, ${bodyHash(meta)}, ${JSON.stringify([badFact])}::jsonb)`);
    const questionId = await message("【郑竹是不是同一个人，郑竹是老师，还是她另有身份？】", { role: "assistant" });
    const dialogueId = await message("周宁：你想让我带上那盏灯吗？", { role: "assistant" });
    const deletedId = await message("沈宁是药师。");
    await query(sql`DELETE FROM messages WHERE id = ${deletedId}`);

    const result = await readSceneCastForMemory({ ...scope, cutoffMessageId: deletedId });
    expect(result.instruction).toContain("Alice是老师");
    expect(result.instruction).toContain("林舟是船长");
    expect(result.instruction).toContain("周宁");
    for (const excluded of ["何青", "叶舟", "吴月", "林舟是木匠", "宋然", "郑竹", "沈宁"]) {
      expect(result.instruction).not.toContain(excluded);
    }
    expect(result.sourceMessageIds).toEqual([forcedId, editedId, dialogueId]);
    expect(result.sourceMessageIds).not.toContain(questionId);
    expect(result.sourceMaxMessageId).toBe(dialogueId);
    expect(await query(sql`SELECT "messageId" FROM scene_cast_evidence ORDER BY "messageId"`))
      .toEqual([{ messageId: editedId }, { messageId: metaId }]);
  });

  it("首尾样本之外仍采用哈希匹配的旧规范化证据", async () => {
    const fill = () => query(sql`INSERT INTO messages ("userId", "personaId", "sceneId", role, content)
      SELECT ${scope.userId}, ${scope.personaId}, ${scope.sceneId}, filler.role, '码头很安静。'
      FROM generate_series(1, 36) CROSS JOIN (VALUES ('user'), ('assistant')) AS filler(role)`);
    await fill();
    const oldAssistant = "【此时，程雁正在门口等人。】";
    const oldUser = "她靠给古地图补损过活，名字叫程雁。";
    const appearanceId = await message(oldAssistant, { role: "assistant" });
    const jobId = await message(oldUser);
    await fill();
    const appearance = { name: "程雁", kind: "presence", key: "登场", text: "程雁已出场。" };
    const job = { name: "程雁", kind: "identity", key: "职业", text: "程雁的职业是地图修复师。" };
    await query(sql`INSERT INTO scene_cast_evidence ("messageId", "sourceHash", facts) VALUES
      (${appearanceId}, ${bodyHash(oldAssistant)}, ${JSON.stringify([appearance])}::jsonb),
      (${jobId}, ${bodyHash(oldUser)}, ${JSON.stringify([job])}::jsonb)`);

    const result = await readSceneCastForMemory({ ...scope, focus: "程雁" });
    expect(result.instruction).toContain(appearance.text);
    expect(result.instruction).toContain(job.text);
    expect(result.names).toEqual(["程雁"]);
    expect(result.sourceMessageIds).toEqual([appearanceId, jobId]);
    expect(result.sourceMaxMessageId).toBe(jobId);
  });

  it("旧库缺人物档案表时仍从原文取证，姓名只列入实际写出的档案", async () => {
    await query(sql`ALTER TABLE scene_cast_evidence RENAME TO scene_cast_evidence_test_hidden`);
    try {
      const earlyId = await message("程雁是地图修复师。");
      await query(sql`INSERT INTO messages ("userId", "personaId", "sceneId", role, content)
        SELECT ${scope.userId}, ${scope.personaId}, ${scope.sceneId}, 'user', '雨停了。' FROM generate_series(1, 40)`);
      for (const name of ["Alice", "Bruno", "Carla", "Diana", "Edgar", "Fiona", "Grace", "Helen", "Isaac", "Jason", "Karen", "Laura"]) {
        await message(`${name}是老师。`);
      }
      const result = await readSceneCastForMemory({ ...scope, focus: "程雁" });
      expect(result.instruction).toContain("程雁是地图修复师");
      expect(result.names[0]).toBe("程雁");
      expect(result.names).toHaveLength(10);
      expect(result.names).toEqual(result.instruction.split("\n").slice(2).map(line => line.split("：", 1)[0].slice(2)));
      expect(result.names).not.toContain("Alice");
      expect(result.sourceMessageIds).toContain(earlyId);
      expect(await query(sql`SELECT to_regclass('scene_cast_evidence') AS archive`)).toEqual([{ archive: null }]);
    } finally {
      await query(sql`ALTER TABLE scene_cast_evidence_test_hidden RENAME TO scene_cast_evidence`);
    }
  });
});
