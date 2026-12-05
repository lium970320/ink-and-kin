import { createHash } from "node:crypto";
import { and, desc, eq, gt, inArray, isNull, lte, or, sql } from "drizzle-orm";
import { messages, sceneCastEvidence as evidence } from "../../drizzle/schema";
import { getDb, getSceneConversationContextStartMessageId } from "../db";
import {
  buildSceneCastInstruction, buildSceneCastInstructionDetails, extractSceneCastFacts, filterIndexedSceneCastFacts,
  isSceneCastDeliberation, normalizeSceneCastFacts,
  type SceneCastFact, type SceneCastRecord,
} from "./scene-cast";

type Scope = { personaId: number; userId: number; sceneId: number | null };
type Database = NonNullable<Awaited<ReturnType<typeof getDb>>>;
type Source = { id: number; role: "user" | "assistant"; content: string; messageType: string };
type Observation = { id: number; hash: string; facts: SceneCastFact[] };

function getBoundary(s: Scope) {
  return getSceneConversationContextStartMessageId(s.personaId, s.userId, s.sceneId);
}

function eligible(s: Scope, cutoff: number, boundary: number) {
  return and(
    eq(messages.userId, s.userId), eq(messages.personaId, s.personaId), lte(messages.id, cutoff),
    eq(messages.mode, "scene"), s.sceneId == null ? isNull(messages.sceneId) : eq(messages.sceneId, s.sceneId),
    or(eq(messages.contextOverride, true), and(isNull(messages.contextOverride), gt(messages.id, boundary))),
  );
}

async function readRecords(db: Database, scope: Scope, cutoff: number, boundary: number): Promise<SceneCastRecord[]> {
  const rows = await db.select({ sourceId: messages.id, role: messages.role, facts: evidence.facts })
    .from(evidence).innerJoin(messages, eq(messages.id, evidence.messageId))
    .where(and(eligible(scope, cutoff, boundary), sql`${evidence.facts} <> '[]'::jsonb`,
      sql`${evidence.sourceHash} = md5(${messages.content})`))
    .orderBy(messages.id);
  return rows.map(row => ({ ...row, facts: normalizeSceneCastFacts(row.facts) }));
}

async function writeObservations(db: Database, scope: Scope, cutoff: number, boundary: number, rows: Observation[]) {
  if (!rows.length) return;
  // 只挂在仍属于本场景、正文仍匹配的原消息上。并发回填同一条原文时合并证据，
  // 原文若被编辑则丢弃旧提取；原消息删除时由外键级联删除。
  await db.execute(sql`
    INSERT INTO ${evidence} ("messageId", "sourceHash", facts)
    SELECT ${messages.id}, item.hash, item.facts
    FROM jsonb_to_recordset(${JSON.stringify(rows)}::jsonb) item(id int, hash text, facts jsonb)
    JOIN ${messages} ON ${messages.id} = item.id AND md5(${messages.content}) = item.hash
    WHERE ${eligible(scope, cutoff, boundary)}
    ORDER BY ${messages.id}
    ON CONFLICT ("messageId") DO UPDATE SET
      "sourceHash" = excluded."sourceHash",
      facts = CASE WHEN ${evidence.sourceHash} IS DISTINCT FROM excluded."sourceHash" THEN excluded.facts
        ELSE (SELECT coalesce(jsonb_agg(fact ORDER BY pos), '[]'::jsonb) FROM (
          SELECT fact, min(ord) AS pos FROM jsonb_array_elements(${evidence.facts} || excluded.facts)
            WITH ORDINALITY f(fact,ord) GROUP BY fact
        ) merged) END
    WHERE ${evidence.sourceHash} IS DISTINCT FROM excluded."sourceHash" OR NOT (${evidence.facts} @> excluded.facts)
  `);
}

const hash = (body: string) => createHash("md5").update(body).digest("hex");
function namesIn(records: readonly SceneCastRecord[]): string[] {
  return Array.from(new Set(records.flatMap(r => r.facts.map(f => f.name))));
}

type SceneCastMemoryInput = Scope & {
  baseNames?: readonly string[];
  cutoffMessageId?: number;
  focus?: string;
};

type SceneCastMemoryResult = {
  instruction: string;
  names: string[];
  sourceMaxMessageId?: number;
  sourceMessageIds: number[];
  sourceHashes: Array<{ id: number; hash: string }>;
};

/** 归档前只读取人物证据。有限回查早期介绍和近期纠正，不回填档案或调用模型。 */
export async function readSceneCastForMemory(input: SceneCastMemoryInput): Promise<SceneCastMemoryResult> {
  const empty: SceneCastMemoryResult = { instruction: "", names: [], sourceMessageIds: [], sourceHashes: [] };
  const cutoff = input.cutoffMessageId ?? 2_147_483_647;
  if (!Number.isSafeInteger(cutoff) || cutoff <= 0 || cutoff > 2_147_483_647) return empty;
  try {
    const database = await getDb();
    if (!database) return empty;
    const boundary = await getBoundary(input);
    const { indexed, sample } = await database.transaction(async tx => {
      const scoped = eligible(input, cutoff, boundary);
      // 旧库可能还没创建人物档案表。先查系统目录，避免缺表语句使只读事务失效。
      const [tables] = (await tx.execute<{ hasArchive: boolean }>(
        sql`SELECT to_regclass('scene_cast_evidence') IS NOT NULL AS "hasArchive"`,
      )).rows;
      const indexed = tables?.hasArchive ? await tx.select({
        id: messages.id, role: messages.role, content: messages.content,
        hash: evidence.sourceHash, facts: evidence.facts,
      }).from(evidence).innerJoin(messages, eq(messages.id, evidence.messageId))
        .where(and(scoped, sql`${evidence.facts} <> '[]'::jsonb`, sql`${evidence.sourceHash} = md5(${messages.content})`))
        .orderBy(desc(messages.id)).limit(512) : [];

      const sources = (role: Source["role"], recent: boolean, limit: number, forced = false) => tx.select({
        id: messages.id, role: messages.role, content: messages.content, messageType: messages.messageType,
      }).from(messages).where(and(scoped, eq(messages.role, role), sql`${messages.messageType} <> 'image'`,
        forced ? eq(messages.contextOverride, true) : undefined))
        .orderBy(recent ? desc(messages.id) : messages.id).limit(limit);

      const sample = [
        ...await sources("user", false, 32),
        ...await sources("user", true, 24),
        ...await sources("assistant", false, 12),
        ...await sources("assistant", true, 12),
        ...await sources("user", true, 12, true),
        ...await sources("assistant", true, 12, true),
      ];
      return { indexed, sample };
    }, { isolationLevel: "repeatable read", accessMode: "read only" });
    if (await getBoundary(input) !== boundary) return empty;

    const observed = new Map<number, SceneCastRecord>();
    const sourceHashes = new Map<number, string>();
    for (const row of indexed) {
      // 正文哈希相符之外，拒绝旧版本可能错误登记的助手追问。
      const facts = filterIndexedSceneCastFacts(row.content, row.role, normalizeSceneCastFacts(row.facts));
      if (!facts.length) continue;
      observed.set(row.id, { sourceId: row.id, role: row.role, facts });
      sourceHashes.set(row.id, row.hash);
    }

    const knownNames = new Set(namesIn(Array.from(observed.values())));
    const rows = Array.from(new Map(sample.map(row => [row.id, row] as const)).values()).sort((a, b) => a.id - b.id);
    const records: SceneCastRecord[] = [];
    for (const row of rows) {
      const facts = extractSceneCastFacts(row.content, { role: row.role, baseNames: input.baseNames, knownNames: Array.from(knownNames) });
      if (!facts.length) continue;
      for (const fact of facts) knownNames.add(fact.name);
      records.push({ sourceId: row.id, role: row.role, facts });
      if (!sourceHashes.has(row.id)) sourceHashes.set(row.id, hash(row.content));
    }
    records.push(...Array.from(observed.values()));
    const { instruction, names } = buildSceneCastInstructionDetails(records, input.focus ?? "", { forMemory: true });
    if (!instruction) return empty;

    // 用于识别姓名、排序和压住旧说法的证据也可能影响档案，保守纳入来源。
    const sourceMessageIds = Array.from(sourceHashes.keys()).sort((a, b) => a - b);
    return {
      instruction, names, sourceMessageIds, sourceMaxMessageId: sourceMessageIds.at(-1),
      sourceHashes: sourceMessageIds.map(id => ({ id, hash: sourceHashes.get(id)! })),
    };
  } catch {
    console.warn("[SceneCast] memory archive unavailable", { sceneId: input.sceneId });
    return empty;
  }
}

function makeTurn(records: SceneCastRecord[], focus: string, currentId: number, indexed: boolean) {
  const names = namesIn(records);
  const currentNames = namesIn(records.filter(r => r.sourceId === currentId));
  const mentioned = names.filter(name => focus.includes(name));
  const active = currentNames.length ? currentNames : mentioned;
  const continuation = /^(?:【\s*)?(?:请)?(?:继续|接着|往下|下一段)(?:写|讲|说)?[吧啊啦。！!\s】]*$/.test(focus.trim());
  const introducing = /(?:新增|引入|加入|添加|登场|出场)(?:一[个名位])?(?:新)?(?:人物|配角|角色)|(?:新人物|新角色|新配角)(?:名叫|叫|是|[：:])/.test(focus);
  const cue = !isSceneCastDeliberation(focus) && (introducing || active.length > 0 || (continuation && names.length > 0));
  return {
    instruction: buildSceneCastInstruction(records, focus),
    names, cue, indexed,
    fallback: active.length ? `接下来沿用${active.slice(0, 3).join("、")}在本场景里的设定。` : "接下来沿用本场景已经出场的人物设定。",
  };
}

type TurnInput = Scope & {
  currentId: number; input: string; baseNames: readonly string[];
  hints?: unknown; priorityIds?: number[]; currentImageCaption?: string;
};

/** 当轮就登记明确设定；旧场景优先补出场消息，再逐轮补齐未处理的旧记录。 */
export async function prepareSceneCast(input: TurnInput) {
  try {
    const db = await getDb();
    if (!db) throw new Error("DB unavailable");
    const boundary = await getBoundary(input);
    const before = await readRecords(db, input, input.currentId, boundary);
    const priorityIds = Array.from(new Set([input.currentId, ...(input.priorityIds ?? []).slice(0, 8)]));
    const priority = inArray(messages.id, priorityIds);
    const unread = or(isNull(evidence.messageId), sql`${evidence.sourceHash} <> md5(${messages.content})`);
    const scoped = eligible(input, input.currentId, boundary);
    const sources = () => db.select({
      id: messages.id, role: messages.role, content: messages.content, messageType: messages.messageType,
    }).from(messages).leftJoin(evidence, eq(evidence.messageId, messages.id));
    // 老场景首次只说“继续”时，要有机会同时读到早期引入和最近进展。
    const [recent, early] = await Promise.all([
      sources().where(and(scoped, or(priority, unread)))
        .orderBy(desc(sql`CASE WHEN ${priority} THEN 1 ELSE 0 END`), desc(messages.id)).limit(24),
      sources().where(and(scoped, eq(messages.role, "user"), unread)).orderBy(messages.id).limit(8),
    ]);
    const pending = Array.from(new Map([...early, ...recent].map(row => [row.id, row] as const)).values());
    const knownNames = new Set(namesIn(before));
    const current = pending.find(row => row.id === input.currentId);
    const sourceText = (row: Source): string => {
      if (row.messageType !== "image") return row.content.split("[[SCENE_PROMPT]]", 1)[0];
      // 只收随图文字；不能把视觉描述或图片占位当成用户的人物设定。
      const caption = input.currentImageCaption?.trim();
      return row.id === input.currentId && row.role === "user" && caption && row.content.endsWith(`附带文字：${caption}`) ? caption : "";
    };
    const extract = (row: Source): SceneCastFact[] => {
      return extractSceneCastFacts(sourceText(row), {
        role: row.role, baseNames: input.baseNames, knownNames: Array.from(knownNames),
        hints: row.id === input.currentId && row.role === "user" ? input.hints : undefined,
      });
    };
    if (current) for (const fact of extract(current)) knownNames.add(fact.name);
    const observations = pending.sort((a, b) => a.id - b.id).map(row => {
      const facts = extract(row);
      for (const fact of facts) knownNames.add(fact.name);
      return {id: row.id, hash: hash(row.content), facts};
    });
    await writeObservations(db, input, input.currentId, boundary, observations);
    const latestBoundary = await getBoundary(input);
    const records = await readRecords(db, input, input.currentId, latestBoundary);
    return makeTurn(records, input.input, input.currentId, true);
  } catch {
    // 档案暂时不可用时仍接住当前设定；下一回合可从已保存的原消息补录。
    console.warn("[SceneCast] archive unavailable", { sceneId: input.sceneId, currentId: input.currentId });
    const facts = extractSceneCastFacts(input.currentImageCaption ?? input.input, {
      role:"user", baseNames:input.baseNames, hints:input.hints,
    });
    return makeTurn([{sourceId:input.currentId, role:"user", facts}], input.input, input.currentId, false);
  }
}

/** 人物在正文中有名有据地出场，也随实际落库的回复记档。 */
export async function recordSceneCastReply(input: Scope & {
  messageId: number; content: string; baseNames: readonly string[]; knownNames: readonly string[];
}) {
  try {
    const db = await getDb();
    if (!db) return;
    const body = input.content.split("[[SCENE_PROMPT]]", 1)[0];
    const facts = extractSceneCastFacts(body, { role:"assistant", baseNames:input.baseNames, knownNames:input.knownNames });
    await writeObservations(db, input, input.messageId, await getBoundary(input), [{ id:input.messageId, hash:hash(input.content), facts }]);
  } catch {
    console.warn("[SceneCast] reply indexing deferred", { sceneId:input.sceneId, messageId:input.messageId });
  }
}
