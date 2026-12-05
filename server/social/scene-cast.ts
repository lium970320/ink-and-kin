import { LIKELY_NAME, AMBIGUOUS_NAME, REPEATED_NICKNAME, REPEATED_ADVERB } from "../../shared/scene-character-name";
import { parseSceneSpeech } from "../../shared/scene-speech";
import { stripSceneCastConfirmation } from "./scene-cast-confirmation";

export type SceneCastFact = {
  name: string;
  kind: "presence" | "identity" | "relationship" | "detail";
  key: string;
  text: string;
};

export type SceneCastRecord = {
  sourceId: number;
  role: "user" | "assistant";
  facts: SceneCastFact[];
};

const MAX_FACT_TEXT = 150;
const MAX_EXTRACTED_FACTS = 40;
const MAX_INSTRUCTION_CHARS = 2_400;
const NAME_TOKEN = "[\\p{Script=Han}·]{2,5}?|[A-Z][a-z]+(?:-[A-Z][a-z]+)?";
const NAME_SHAPE = new RegExp(String.raw`^(?:[\p{Script=Han}·]{1,6}|[A-Za-z]+(?:[- ][A-Za-z]+){0,2})$`, "u");
const ACTION_FRAGMENT = /(?:然后|接着|看着|认为|问道|而且|已经|一起|就是|感觉|决定|觉得|可能|准备|新人物|新角色|提议|安排|进入|走进|场景|说话)/;

const GROUP_SEPARATOR = "\\s*(?:以及|和|与|跟|及|、)\\s*";
const GROUP_SEPARATORS = new RegExp(GROUP_SEPARATOR, "gu");
const NAME_ACTION_TAIL = /^(?:还|又|也|刚|仍|正|便|才|都|就|且|曾|并|已|先|再|抬|举|转|低|回|仰|挪|摸|伸|推|接|扑|敲|望|看|笑|叹|放|坐|站|躺|靠|走|轻轻|慢慢|悄悄|默默|静静|缓缓|渐渐)/;
const MAYBE_SPACES = "[\\s，,]*";
const SUBJECT_PREFIX = /^(?:\s*(?:补充设定|已有设定|正式设定|设定|补充|纠正|更正|澄清|明确一下|说清楚|我再说一遍|记住|请?(?:继续写|接着写|接下来写|续写)|先让|请让|让|写|安排|又|随后|这时候|这时|一会儿|只见|旁白[:：])\s*[:：]?\s*)+/;
const UNCERTAIN_START = /^(?:(?:请问|想问|不妨|不如|要不(?:要)?|可不可以|能否|能不能|考虑|试想|是否|假如|假设|如果|万一|说不定|也许|或许|可能|据说|听说|计划|打算|准备|不确定|我猜|猜测|好像|想象|我以为|我在想)(?:一下|下)?|(?:有一[个位])?新(?:人物|角色).{0,12}(?:可不可以|怎么样|要不要))/;
const HEDGED_CLAUSE = /(?:是否|应不应该|说不定|据说|听说|好像|不确定|不清楚|怀疑|猜测|想知道|问(?:道|了|起)|想问|也许|或许|可能|以为|看起来|打算|考虑|准备|建议)/;
const QUESTIONS = /[?？]|(?:吗|么|呢|如何|是不是|认不认识|是谁|什么关系|叫什么)\s*[。！!]?\s*$/;
const QUOTED_SPEECH = /“[^”\r\n]*”|「[^」\r\n]*」|『[^』\r\n]*』|"[^"\r\n]*"/g;
const STATEMENTS = /[^。！？!?；;\r\n]+[。！？!?；;]?/g;
const ASSISTANT_CAST_QUESTION = /^(?:[【\s]*(?:(?:我想|我需要|请你帮我)?(?:先|再)?确认(?:一下|一件事)?\s*[:：，,]|(?:你|您)(?:想|是想|希望|需要|是要)让我(?:写|设定|把|确认|继续)|(?:你|您)(?:想|希望|需要|要)(?:我)?(?:确认|接着写)|[^：:，,。！？!?]{1,28}(?:是不是|是否)同一个人))/;

const PRESENCE = "正式登场|首次登场|新登场|登场|出场|现身|来到|到场|进门|进来|走进|走到|推门|敲门|抬起身|转过身|起身|站在|坐在|跟着走|在场";
const POSITIVE_COPULA = "确实是|其实是|原来是|仍然是|就是|也算是|成了|担任|已经是|是|为";
const NEGATIVE_COPULA = "并不是|从来不是|不是|并非|从未是|绝不是|不再是";
const COPULA = `(?:${NEGATIVE_COPULA}|${POSITIVE_COPULA})`;
const JOB = new RegExp(String.raw`(?:医生|护士|药师|兽医|牙医|教师|教员|老师|校长|学生|研究员|工程师|修复师|设计师|律师|商人|商贩|贩子|书商|厨师|厨子|掌柜|老板|店主|店员|船长|水手|邮差|警察|记者|摄影师|向导|木匠|钟表匠|画家|农民|编剧|演员|导游|编辑|翻译|学徒|守卫|保安|职工|技工|木工|账房|司机|售票员|管理员|馆员|馆长|修车工|看门人|图书馆员|开锁匠|[\p{Script=Han}]{1,6}(?:员|匠|师|官|工|手|商|长))$`, "u");
const SOCIAL_IDENTITY = /(?:师父|师傅|弟子|徒弟|师兄|师弟|师姐|师妹|店主|客人|顾客|访客|过客|住客|新人|新来的|学生|负责人|主人|继任者|组织者|旁听生|邻居|邻舍|[堂表][哥兄弟姐妹]|哥哥|姐姐|弟弟|妹妹|父亲|母亲|朋友|亲属|同事|同学|恋人)$/;
const BETWEEN_RELATION = "师徒|老友|挚友|好友|朋友|同学|同事|同伴|同伙|邻居|邻里|夫妻|伴侣|恋人|家人|亲戚|兄弟|兄妹|姐妹|发小|故交|熟人|陌生人|搭档|亲属";
const POSSESSIVE_RELATION = "师父|师傅|徒弟|弟子|师兄|师弟|师姐|师妹|学生|老师|朋友|发小|同事|同学|邻居|同伴|熟人|搭档|配偶|恋人|爱人|丈夫|妻子|父亲|母亲|哥哥|姐姐|弟弟|妹妹|叔叔|阿姨|亲戚|亲属|[堂表][哥兄弟姐妹]";
const RELATION_ACTION = "谈恋爱|正在交往|开始交往|成为恋人|成为朋友|结婚|相恋|分手";
const PAIR_REFERENCE = "两个人|两人|这两个人|这两人|他俩|她俩|他们|她们";
const PAIR_TIME = "白天|晚上|夜里|早上|清晨|上午|中午|下午|傍晚|之后|之前|过去|以前|那时|当天|那天|刚才|后来";
const LIVELIHOOD = "(?:(?:靠|以)[^。！!；;，,]{2,36}(?:为生|为业|谋生)|(?:在[^。！!；;，,]{1,16})?开(?:着|了)?(?:书店|饭店|门店|花店|茶馆|旅店|商铺|店铺))";
const HINTED_JOB = /(?:职业|工作|职务|为生|为业|谋生|匠|师|员|手|工|商|家|专员|经纪人|经营者|工作人员|修理人|记录人|从业者|守护者|拓印人|做账的|制作的)$/;
const HINTED_ROLE = /(?:身份|角色|负责人|继任者|创始人|成员|监护人|见证人|客人|访客|受托人|委托人)$/;
const RELATION_DESCRIPTION = /(?:朋友|近邻|同僚|伙伴|搭档|搭子|战友|合伙人|监护人|恩人|亲属|[堂表][哥兄弟姐妹]|师父|师傅|徒弟|同门|前任|恋人|伴侣|家人|导师|(?:师徒|亲缘|上下级|合作|雇佣|委托)关系)$/;
const CONNECTION_VERB = "已经认识|以前认识|早就认识|原本认识|刚刚认识|从未认识|并不认识|不认识|认识了|认识|已经见过|早就见过|曾经见过|从未见过|没有见过|没见过|见过|结识了|结识|第一次遇见|曾经遇见|遇见|互相认识|相识了|相识|见过面|打过照面";
const OPPOSITE_PARTY = "师父|师傅|徒弟|老师|掌柜|老板|店主|队长|馆长|哥哥|姐姐|叔叔|阿姨|我|你|用户";
const ATTRIBUTE = "职业|行当|工作|身份|角色|年龄|年纪|身高|籍贯|住址|住处|口音|性格|外貌|嗓音|爱好|习惯|专长|特长|擅长|喜欢|偏好|常穿|随身带|住在|家住|知道|知晓|不清楚";
const KINDS = new Set(["presence", "identity", "relationship", "detail"]);
const DETAIL_KEYS: Record<string, string> = {
  工作: "职业", 行当: "职业", 角色: "身份", 年纪: "年龄", 家住: "住处", 住在: "住处",
  住址: "住处", 专长: "特长", 擅长: "特长", 爱好: "偏好", 喜欢: "偏好", 知晓: "知道",
};
const DELIBERATION = /(?:考虑|要不要|可不可以|能不能|能否|是否|建议).{0,20}(?:采用|选用|新增|增加|加入|添加|引入|加进|加(?:一)?[个位]|出场|登场|选一[个位]|换一[个位])|(?:角色|人物|配角).{0,20}(?:二选一|要不要选|选一[个位]|哪个更合适|选哪[个边位]|哪个好)|(?:新增|加入|添加|引入|构思|备选|设定成).{0,22}(?:或者|还是)/;
const PARTY_TITLE = new RegExp(`^(?:${OPPOSITE_PARTY})$`, "u");

function escapeRegExp(value: string): string {
  return value.replace(/[.*+?^${}()|[\]\\]/g, "\\$&");
}

function validName(value: string): boolean {
  return value.length <= 40 && NAME_SHAPE.test(value)
    && !ACTION_FRAGMENT.test(value)
    && !/^(?:我|你|他|她|它|咱|用户|主角|人物|配角|角色|那人|来人|某人|大家|对方|某位|一人|两人|众人|一个|一位|有人|曾经|认识|相识|猜想|传闻|名字|名称|姓名|这里|那里|那是|这位|这人|那个|那些|这几位|此人|这样|这次|真的|其实|如果|但是|他们|她们|师傅|师父|徒弟|掌柜|店主|队长|馆长|哥哥|姐姐|叔叔|朋友)$/.test(value);
}

export function normalizeSceneCastFacts(input: unknown): SceneCastFact[] {
  if (!Array.isArray(input)) return [];
  return input.slice(0, MAX_EXTRACTED_FACTS).flatMap(value => {
    if (!value || typeof value !== "object") return [];
    const { name, kind, key, text } = value as Partial<SceneCastFact>;
    if (typeof name !== "string" || !validName(name)
      || typeof kind !== "string" || !KINDS.has(kind)
      || typeof key !== "string" || !key.trim() || key.length > 40
      || typeof text !== "string" || !text.includes(name) || text.length > MAX_FACT_TEXT) return [];
    if (kind === "relationship" && (key === name || !text.includes(key))) return [];
    return [{ name, kind, key, text }];
  });
}

export function isSceneCastDeliberation(input: string): boolean {
  return DELIBERATION.test(input.trim().slice(0, 2_000));
}

function sceneCastVisibleText(content: string): string {
  return content.split("[[SCENE_PROMPT]]", 1)[0].slice(0, 24_000);
}

/** 从原文提取时保留引号、旁白标记和有署名的故事台词。 */
function getSceneCastEvidenceText(content: string, role: SceneCastRecord["role"]): string {
  const visible = sceneCastVisibleText(content);
  if (role !== "assistant") return visible;
  return stripSceneCastConfirmation(visible).replace(STATEMENTS, statement =>
    ASSISTANT_CAST_QUESTION.test(statement) ? statement.replace(/[^【】\s]/g, " ") : statement,
  );
}

/** 调用方已校验原文哈希。只额外筛除被确认为题外追问的助手证据。 */
export function filterIndexedSceneCastFacts(content: string, role: SceneCastRecord["role"], facts: SceneCastFact[]): SceneCastFact[] {
  if (role !== "assistant") return facts;
  const text = getSceneCastEvidenceText(content, role);
  if (text === sceneCastVisibleText(content)) return facts;
  const namesPresent = new Set(extractSceneCastFacts(text, { role, knownNames: facts.map(fact => fact.name) })
    .filter(fact => fact.kind === "presence").map(fact => fact.name));
  return facts.filter(fact => text.includes(fact.text) || (fact.kind === "presence" && namesPresent.has(fact.name)));
}

function readHints(hints: unknown): SceneCastFact[] {
  const list = Array.isArray(hints)
    ? hints
    : hints && typeof hints === "object" && "facts" in hints && Array.isArray(hints.facts)
      ? hints.facts
      : [];
  return normalizeSceneCastFacts(list);
}

function identityKey(descriptor: string): string {
  return SOCIAL_IDENTITY.test(descriptor) ? "身份" : "职业";
}

function relationDimension(text: string): string {
  if (/师徒|师[父傅兄弟姐妹]|徒弟|弟子|老师|学生/.test(text)) return "师徒";
  if (/同事|同僚/.test(text)) return "同事";
  if (/同学|同窗/.test(text)) return "同学";
  if (/邻居|邻里/.test(text)) return "邻里";
  if (/夫妻|配偶|妻子|丈夫|伴侣|恋人|爱人|谈恋爱|相恋|交往|结婚|分手|前任/.test(text)) return "伴侣";
  if (/亲属|亲戚|家人|兄弟|姐妹|兄妹|母亲|父亲|叔叔|阿姨|哥哥|姐姐|弟弟|妹妹|[堂表][哥兄弟姐妹]/.test(text)) return "亲属";
  if (/朋友|好友|发小|老友|挚友|故交/.test(text)) return "朋友";
  if (/搭档|同伴|同伙/.test(text)) return "搭档";
  return "相识";
}

function compileCastPatterns(trustedNames: string[]) {
  const names = trustedNames.sort((left, right) => right.length - left.length).map(escapeRegExp);
  const name = `(?:${[...names, NAME_TOKEN].join("|")})`;
  const group = `(${name}(?:${GROUP_SEPARATOR}${name}){0,5})`;
  const party = `(?:${OPPOSITE_PARTY}|${name})`;
  const pairedVerb = `相识|认识(?:了)?|见过(?:面|一面)?|打过照面|${RELATION_ACTION}|${COPULA}\\s*(?:${BETWEEN_RELATION})`;
  const boundary = "(?=$|[，,。！!；;、\\s]|，?而)";
  return {
    introduce: new RegExp(`^(?:(?:(?:有|增加|添加|引入|加入|新增)?(?:一?[个位])?(?:新(?:人物|角色)|配角)|新来的(?:女孩|男孩|姑娘|女子|男子|人)|角色|人物|姓名|名字)\\s*(?:名叫|名字叫|姓名是|叫(?:做|作)?|[:：])\\s*|(?:(?:新增|添加|加入|引入|来|有|加)(?:一?[个位])?(?:新)?(?:人物|角色|配角))\\s*|(?:叫(?:做|作)?|名叫)\\s*)(${name})(?=$|[。！!；;、\\s]|(?:登场|出场|是|\\())`, "u"),
    addNamedPerson: new RegExp(`^(?:新增|添加|加入|引入|加)(?:一?[个位])?叫(?:作|做)?(${name})的(?:人|角色|配角)(?=$|[。！!；;、\\s])`, "u"),
    namedEntrance: new RegExp(`^\\s*(?:${PRESENCE}|${COPULA})`, "u"),
    roleAfterName: new RegExp(`^${COPULA}([^,，。；;]{1,24})`, "u"),
    belongings: new RegExp(`^${group}${MAYBE_SPACES}${COPULA}\\s*(${party})\\s*的\\s*(?:老|新)?(?:${POSSESSIVE_RELATION})${boundary}`, "u"),
    paired: new RegExp(`^${group}\\s*(?:[，,]\\s*(?:${PAIR_REFERENCE})\\s*)?${MAYBE_SPACES}(?:(?:${PAIR_TIME}|彼此|互相|早已|早就|已经|本来|原本|从来|不曾|从未|没有|没|并不|不|正在|继续)\\s*){0,4}(?:${pairedVerb})${boundary}`, "u"),
    linked: new RegExp(`^${group}${MAYBE_SPACES}(?:(?:都|也|早就|早已|已经|曾经|原本)\\s*){0,3}(?:${CONNECTION_VERB})\\s*(${party}(?:${GROUP_SEPARATOR}${party}){0,5})(?=$|[，,。！!；;、\\s]|[也都])`, "u"),
    attribute: new RegExp(`^${group}\\s*(?:的)?\\s*(${ATTRIBUTE})\\s*(?:${COPULA}|[:：])?\\s*(\\S.{0,58})$`, "u"),
    directIdentity: new RegExp(`^${group}\\s*(?:同时|现在|原来|其实|目前|都)?\\s*${COPULA}\\s*([^。！!；;]{1,24})[。！!；;]?$`, "u"),
    livelihood: new RegExp(`^${group}\\s*((?:一直|平时|现在)?${LIVELIHOOD})[。！!；;]?$`, "u"),
    entrance: new RegExp(`^${group}\\s*(?:(?:都|已经|刚刚|正式|才|又|还|仍|轻轻|慢慢|悄悄|默默|静静|缓缓)\\s*){0,2}(?:${PRESENCE})(?!吗|么|呢)`, "u"),
    remainingRelation: new RegExp(`^(?:(?:以前|早已|早就|已经)\\s*){0,2}(?:和|跟|与)\\s*(${party})\\s*(?:(?:早已|早就|已经)\\s*){0,2}(?:${pairedVerb})[。！!；;]?$`, "u"),
    remainingBelongings: new RegExp(`^${COPULA}\\s*(${party})的(?:老|新)?(?:${POSSESSIVE_RELATION})[。！!；;]?$`, "u"),
    remainingAttribute: new RegExp(`^(?:的)?(${ATTRIBUTE})\\s*(?:${COPULA}|[:：])?\\s*(\\S.{0,42})$`, "u"),
    remainingIdentity: new RegExp(`^${COPULA}\\s*([^。！!；;]{1,24})[。！!；;]?$`, "u"),
    remainingLivelihood: new RegExp(`^(?:一直|平时|现在)?${LIVELIHOOD}[。！!；;]?$`, "u"),
    hintedPossessive: new RegExp(`^${group}\\s*${COPULA}\\s*(${party})\\s*的\\s*([^。！!；;]{2,24})[。！!；;]?$`, "u"),
    hintedPaired: new RegExp(`^${group}\\s*${COPULA}\\s*([^。！!；;]{2,24})[。！!；;]?$`, "u"),
  };
}

export function extractSceneCastFacts(
  content: string,
  options: {
    role: "user" | "assistant";
    baseNames?: readonly string[];
    knownNames?: readonly string[];
    hints?: unknown;
  },
): SceneCastFact[] {
  const facts: SceneCastFact[] = [];
  const baseNames = new Set((options.baseNames ?? []).map(name => name.trim()).filter(Boolean));
  const names = new Set((options.knownNames ?? []).concat(Array.from(baseNames)).map(name => name.trim()).filter(validName));
  // 单字姓只能作为已知姓名的关系端点，始终保留原称呼，不绑定到某个同姓角色。
  const surnameReferences = new Set(Array.from(names)
    .filter(name => name.length > 1)
    .map(name => name[0])
    .filter(surname => !/^[小老阿]$/.test(surname) && LIKELY_NAME.test(`${surname}某`)));
  const hints = readHints(options.hints);
  const hintNames = new Set(hints.map(hint => hint.name));
  const hintsByText = new Map<string, SceneCastFact[]>();
  if (options.role === "user") {
    for (const hint of hints) {
      const candidates = hintsByText.get(hint.text) ?? [];
      candidates.push(hint);
      hintsByText.set(hint.text, candidates);
    }
  }
  const castParticipant = (name: string) => acceptName(name) || surnameReferences.has(name);
  const recognizedParty = (name: string) => castParticipant(name) || PARTY_TITLE.test(name);
  const buildPatterns = () => compileCastPatterns(Array.from(new Set(
    Array.from(surnameReferences).concat(Array.from(names), Array.from(hintNames)),
  )).slice(0, 200));
  let patterns = buildPatterns();
  let namesNeedRecompile = false;
  const source = getSceneCastEvidenceText(content, options.role);
  const narrative = source.replace(QUOTED_SPEECH, speech => " ".repeat(speech.length)).replace(/[【】]/g, " ");
  const narrationRanges = options.role === "assistant"
    ? Array.from(source.matchAll(/【[^】]*】/g), match => [match.index, match.index + match[0].length])
    : [];

  function acceptName(name: string): boolean {
    if (!validName(name)) return false;
    if (names.has(name)) return true;
    if (AMBIGUOUS_NAME.test(name) || REPEATED_ADVERB.test(name)) return false;
    for (let end = 2; end < name.length; end += 1) {
      const prefix = name.slice(0, end);
      if (NAME_ACTION_TAIL.test(name.slice(end)) && (names.has(prefix) || hintNames.has(prefix) || (/^[小老阿]/.test(prefix) && LIKELY_NAME.test(prefix)))) {
        return false;
      }
    }
    return hintNames.has(name) || LIKELY_NAME.test(name) || REPEATED_NICKNAME.test(name);
  }

  function splitGroup(value: string): string[] {
    const group = value.trim();
    if (!group || names.has(group) || hintNames.has(group)) return [group];
    for (const separator of Array.from(group.matchAll(GROUP_SEPARATORS))) {
      const before = group.slice(0, separator.index).trim();
      if (!recognizedParty(before)) continue;
      const after = splitGroup(group.slice(separator.index + separator[0].length));
      if (after.every(recognizedParty)) return [before, ...after];
    }
    return [group];
  }

  function save(name: string, kind: SceneCastFact["kind"], key: string, text: string): void {
    if (!name || baseNames.has(name) || surnameReferences.has(name) || !text.includes(name) || text.length > MAX_FACT_TEXT) return;
    if (kind === "relationship" && (!key || key === name || !text.includes(key))) return;
    if (facts.length >= MAX_EXTRACTED_FACTS) return;
    if (facts.some(fact => fact.name === name && fact.kind === kind && fact.key === key && fact.text === text)) return;
    if (!names.has(name)) {
      names.add(name);
      // 大多新姓名已被通用姓名语法覆盖。只为词法规则覆盖不到的称呼重新编译。
      if (name.length === 1 || name.includes(" ") || name.length > 5) namesNeedRecompile = true;
    }
    facts.push({ name, kind, key, text });
  }

  let previousIntroduction: { name: string; start: number } | null = null;
  for (const statement of Array.from(narrative.matchAll(STATEMENTS))) {
    const line = statement[0].trim();
    const original = source.slice(statement.index, statement.index + statement[0].length);
    let explicitSubject: { name: string; start: number } | null = /^(?:他|她|其)(?=是|并|不是|在|的|靠|以|与|和|跟|早|已经)/.test(line)
      && !/[“”「」『』"]/.test(original)
      ? previousIntroduction : null;
    previousIntroduction = null;
    if (!line || UNCERTAIN_START.test(line)) continue;
    const clean = statement[0];
    const clauses = Array.from(clean.matchAll(/[^,，]+/g));

    for (const clause of clauses) {
      if (namesNeedRecompile) {
        patterns = buildPatterns();
        namesNeedRecompile = false;
      }
      const fragment = clause[0].trim().replace(SUBJECT_PREFIX, "").trim();
      if (!fragment || QUESTIONS.test(fragment) || HEDGED_CLAUSE.test(fragment)) {
        explicitSubject = null;
        continue;
      }
      const offset = clause.index + Math.max(0, clause[0].indexOf(fragment));
      const body = clean.slice(offset).trimEnd();
      const end = clause.index + clause[0].length;
      const absoluteOffset = statement.index + offset;
      const narrator = options.role === "user"
        || narrationRanges.some(([start, end]) => absoluteOffset > start && absoluteOffset < end)
        || /^(?:旁白[:：]|随后|这时|只见)/.test(clause[0].trim());
      const previousSubject = explicitSubject;
      explicitSubject = null;
      const evidence = (start: number, endAt: number) => original.slice(start, endAt).trim();
      const explicitName = fragment.match(patterns.addNamedPerson) ?? fragment.match(patterns.introduce);
      if (narrator && explicitName && validName(explicitName[1])) {
        const name = explicitName[1];
        if (/^(?:叫|名叫)/.test(fragment) && !/(?:新人物|新角色|配角)\s*[,，]\s*$/.test(clean.slice(0, offset))) continue;
        if (options.role === "assistant" && !patterns.namedEntrance.test(fragment.slice(explicitName[0].length))) continue;
        save(name, "presence", "登场", evidence(offset, end));
        explicitSubject = { name, start: absoluteOffset };
        if (options.role === "user" && clauses.length === 1 && /^[。！!；;\s]*$/.test(fragment.slice(explicitName[0].length))
          && !/[“”「」『』"]/.test(original)) {
          previousIntroduction = explicitSubject;
        }
        const namedIdentity = body.slice(explicitName[0].length).match(patterns.roleAfterName);
        if (namedIdentity && (JOB.test(namedIdentity[1]) || SOCIAL_IDENTITY.test(namedIdentity[1]))) {
          save(name, "identity", identityKey(namedIdentity[1]), evidence(offset, end));
        }
        continue;
      }

      const belongings = body.match(patterns.belongings);
      const paired = body.match(patterns.paired);
      const linked = body.match(patterns.linked);
      const pairedNames = paired ? splitGroup(paired[1]) : [];
      const relation = belongings ?? (pairedNames.length === 2 && pairedNames.every(castParticipant) ? paired : null) ?? linked;
      if (narrator && relation) {
        const subjects = splitGroup(relation[1]).filter(castParticipant);
        const others = relation === paired
          ? subjects.slice(1)
          : splitGroup(relation[2]).filter(recognizedParty);
        const proofStart = clause.index + (original.slice(clause.index).match(/^[\s【]*/)?.[0].length ?? 0);
        const matchEnd = offset + relation[0].length;
        const proofEnd = relation === paired ? matchEnd + (/^[。！!；;]/.test(original.slice(matchEnd)) ? 1 : 0) : Math.max(end, matchEnd);
        const proof = evidence(proofStart, Math.min(proofStart + MAX_FACT_TEXT, proofEnd));
        for (const left of relation === paired ? subjects.slice(0, 1) : subjects) {
          for (const right of others) {
            save(left, "relationship", right, proof);
            if (acceptName(right)) save(right, "relationship", left, proof);
          }
        }
        if (subjects.length > 0 && others.length > 0) {
          if (subjects.length === 1) explicitSubject = { name: subjects[0], start: absoluteOffset };
          continue;
        }
      }

      const proof = evidence(offset, Math.min(end, offset + MAX_FACT_TEXT));
      const originalTexts = hintsByText.size > 0 ? [proof, evidence(clause.index, end)] : [];
      const exactTexts = new Set(originalTexts.concat(originalTexts.map(text => text.replace(/[。！!；;】]+$/, ""))));
      const exactHints = Array.from(exactTexts).flatMap(text => hintsByText.get(text) ?? []);
      // 反思只补充已在本句以姓名、对应关系对象和明确谓词出现的证据。
      for (const hint of exactHints) {
        if (hint.kind !== "relationship") continue;
        const possessive = fragment.match(patterns.hintedPossessive);
        const paired = fragment.match(patterns.hintedPaired);
        const relationText = possessive?.[3] ?? paired?.[2];
        if (!relationText || !RELATION_DESCRIPTION.test(relationText.trim())) continue;
        const people = possessive ? splitGroup(possessive[1]).concat(possessive[2]) : splitGroup(paired![1]);
        if (people.length === 2 && people.includes(hint.name) && people.includes(hint.key)) {
          save(hint.name, "relationship", hint.key, hint.text);
          if (acceptName(hint.key)) save(hint.key, "relationship", hint.name, hint.text);
        }
      }

      const attribute = fragment.match(patterns.attribute);
      const directIdentity = fragment.match(patterns.directIdentity);
      const livelihood = fragment.match(patterns.livelihood);
      const entrance = fragment.match(patterns.entrance);
      const subjectMatch = attribute ?? directIdentity ?? livelihood ?? entrance;
      if (subjectMatch && (narrator || entrance)) {
        const subjects = splitGroup(subjectMatch[1]).filter(acceptName);
        if (subjects.length === 1) explicitSubject = { name: subjects[0], start: absoluteOffset };
        for (const name of subjects) {
          if (narrator && attribute) {
            const field = attribute[2];
            const value = attribute[3].replace(/[。！!；;]+$/, "").trim();
            const key = DETAIL_KEYS[field] ?? field;
            const isIdentity = key === "职业" || key === "身份";
            if (value && value.length <= 45 && !/^(?:的|谁|为什么|怎么|什么)/.test(value)) {
              save(name, isIdentity ? "identity" : "detail", key, proof);
            }
          } else if (narrator && directIdentity && (JOB.test(directIdentity[2]) || SOCIAL_IDENTITY.test(directIdentity[2]))) {
            save(name, "identity", identityKey(directIdentity[2]), proof);
          } else if (narrator && livelihood) {
            save(name, "identity", "职业", proof);
          } else if (narrator && directIdentity) {
            const descriptor = directIdentity[2].trim();
            for (const hint of exactHints) {
              if (hint.kind !== "identity" || hint.name !== name || /的(?:朋友|徒弟|家人|职业)|(?:同时|另有|另外|而且).*(?:是|做)/.test(descriptor)) continue;
              if ((hint.key === "职业" && HINTED_JOB.test(descriptor)) || (hint.key === "身份" && HINTED_ROLE.test(descriptor))) {
                save(name, "identity", hint.key, hint.text);
              }
            }
          } else if (entrance) {
            save(name, "presence", "登场", proof);
          }
        }
        if (subjects.length > 0) continue;
      }

      if (!narrator || !previousSubject) continue;
      const continuation = fragment.replace(/^(?:他|她|其|而)\s*/, "");
      const continuanceProof = source.slice(previousSubject.start, statement.index + end).trim();
      const knownRelation = continuation.match(patterns.remainingBelongings) ?? continuation.match(patterns.remainingRelation);
      const remainingAttribute = continuation.match(patterns.remainingAttribute);
      const remainingIdentity = continuation.match(patterns.remainingIdentity);
      if (knownRelation && castParticipant(knownRelation[1])) {
        const other = knownRelation[1];
        save(previousSubject.name, "relationship", other, continuanceProof);
        save(other, "relationship", previousSubject.name, continuanceProof);
      } else if (remainingAttribute) {
        const key = DETAIL_KEYS[remainingAttribute[1]] ?? remainingAttribute[1];
        save(previousSubject.name, key === "职业" || key === "身份" ? "identity" : "detail", key, continuanceProof);
      } else if (remainingIdentity && (JOB.test(remainingIdentity[1]) || SOCIAL_IDENTITY.test(remainingIdentity[1]))) {
        save(previousSubject.name, "identity", identityKey(remainingIdentity[1]), continuanceProof);
      } else if (patterns.remainingLivelihood.test(continuation)) {
        save(previousSubject.name, "identity", "职业", continuanceProof);
      } else {
        continue;
      }
      explicitSubject = previousSubject;
    }
  }

  // 正式署名能证明这个角色已经开口。台词内容可能是玩笑或转述，只从署名登记登场。
  if (options.role === "assistant" && /[：:]/.test(source)) {
    const seen = new Set(facts.map(fact => fact.name));
    for (const part of parseSceneSpeech(source, Array.from(names))) {
      if (!part.speaker || seen.has(part.speaker) || baseNames.has(part.speaker) || !validName(part.speaker)) continue;
      const prefix = source.match(new RegExp(`(?:^|\\n)\\s*(${escapeRegExp(part.speaker)}[：:])`))?.[1];
      if (prefix) {
        save(part.speaker, "presence", "登场", prefix);
        seen.add(part.speaker);
      }
    }
  }
  return facts;
}

export function buildSceneCastInstruction(
  records: readonly SceneCastRecord[],
  focus: string,
  options: { forMemory?: boolean } = {},
): string {
  return buildSceneCastInstructionDetails(records, focus, options).instruction;
}

export function buildSceneCastInstructionDetails(
  records: readonly SceneCastRecord[],
  focus: string,
  options: { forMemory?: boolean } = {},
): { instruction: string; names: string[] } {
  const byName = new Map<string, Map<string, SceneCastFact & Pick<SceneCastRecord, "sourceId" | "role">>>();
  for (const record of records) {
    if (!Number.isSafeInteger(record.sourceId) || record.sourceId <= 0) continue;
    for (const fact of record.facts) {
      if (!validName(fact.name) || !fact.key || !fact.text.includes(fact.name)) continue;
      if (fact.kind === "relationship" && !fact.text.includes(fact.key)) continue;
      const profile = byName.get(fact.name) ?? new Map();
      const dimension = fact.kind === "relationship" ? relationDimension(fact.text) : "";
      const key = `${fact.kind}:${fact.key}:${dimension}`;
      const previous = profile.get(key);
      if (!previous
        || (record.role === "user" && previous.role !== "user")
        || (previous.role === record.role && record.sourceId >= previous.sourceId)) {
        profile.set(key, { ...fact, sourceId: record.sourceId, role: record.role });
      }
      byName.set(fact.name, profile);
    }
  }
  if (!byName.size) return { instruction: "", names: [] };

  const deniedRoles = Array.from(byName).flatMap(([name, profile]) =>
    Array.from(profile.values()).flatMap(fact => {
      if (fact.role !== "user" || fact.kind !== "identity" || !fact.text.startsWith(name)) return [];
      const denial = fact.text.slice(name.length).match(/^(?:的身份)?(?:并不是|从来不是|不是|并非|绝不是|不再是)(?:是)?([^，,。！!；;]{1,24})/);
      return denial ? [{ name, descriptor: denial[1].trim(), sourceId: fact.sourceId }] : [];
    }),
  );
  const soughtRole = focus.match(new RegExp(String.raw`(?:谁是|哪个是|哪位是|那位|那个)([\p{Script=Han}]{2,10})(?:[？?。]|$)`, "u"))?.[1];
  const profiles = Array.from(byName).map(([name, profile]) => {
    const facts = Array.from(profile.values()).filter(fact => !deniedRoles.some(denial => contradictsRoleDenial(fact, denial)));
    const direct = focus.includes(name);
    const related = facts.some(fact => fact.kind === "relationship" && !/^(?:我|你|他|她|用户)$/.test(fact.key)
      && (fact.key.length > 1 ? focus.includes(fact.key)
        : new RegExp(`${escapeRegExp(fact.key)}(?=$|[，、。？！?！\\s]|和|与|跟|的|认识|是谁|是|呢|在|怎么)`).test(focus)));
    const matchesRole = Boolean(soughtRole && facts.some(fact => fact.kind === "identity" && fact.text.includes(soughtRole)));
    const latest = Math.max(...facts.map(fact => fact.sourceId));
    return { name, facts, score: direct ? 2 : related || matchesRole ? 1 : 0, latest };
  }).sort((left, right) => right.score - left.score || right.latest - left.latest);

  const lines = [
    "【当前场景人物档案】",
    options.forMemory
      ? "以下是本场景原文支持的人物档案，用第三人称保留有证据的人名、身份、关系和用户纠正。场景背景只是初始设定，剧情中可以有其他人物。区分档案里的姓名，只有原文明确指认时才视为同一人。保留原称呼及认识和知情的方向，未交代的信息继续未知。"
      : "以下是本场景已保存的剧情证据。按名字区分人物，不把配角自动等同于主角、其他配角或原著人物。只有简称时保留原称呼，不自动对应某个全名。沿用已有身份、关系、见面和知情状态。认识和知情有方向，单方面知道的事不自动反推。纠正依照用户明确说明，未交代的关系或知情状态继续未知。",
  ];
  const names: string[] = [];
  let remaining = MAX_INSTRUCTION_CHARS - lines.join("\n").length;
  for (const profile of profiles.slice(0, 10)) {
    const priority = (kind: SceneCastFact["kind"]) => kind === "presence" ? 0 : kind === "detail" ? 1 : 2;
    const facts = profile.facts.sort((left, right) =>
      Number(right.role === "user") - Number(left.role === "user")
      || priority(right.kind) - priority(left.kind)
      || right.sourceId - left.sourceId,
    ).slice(0, 6);
    const entries = Array.from(new Set(facts.map(fact =>
      `${fact.text.slice(0, MAX_FACT_TEXT)}（${fact.role === "user" ? "用户明确说明" : "已发生的叙述"} #${fact.sourceId}）`,
    )));
    if (!entries.length) continue;
    const line = `- ${profile.name}：${entries.join("；")}`;
    if (line.length + 1 > remaining) continue;
    lines.push(line);
    names.push(profile.name);
    remaining -= line.length + 1;
  }
  return { instruction: names.length ? lines.join("\n") : "", names };
}

const ROLE_SYNONYMS = [
  ["师父", "师傅"], ["徒弟", "弟子"], ["父亲", "爸爸"], ["母亲", "妈妈"], ["恋人", "爱人", "伴侣"],
];
const COMPLEMENTARY_ROLES: ReadonlyArray<readonly [string[], string[]]> = [
  [["师父", "师傅", "导师"], ["徒弟", "弟子", "学生"]],
  [["父亲", "爸爸", "母亲", "妈妈"], ["儿子", "女儿"]],
  [["哥哥", "姐姐"], ["弟弟", "妹妹"]],
  [["丈夫"], ["妻子"]],
];
const POSITIVE_ROLE = new RegExp(`^(?:${POSITIVE_COPULA})`, "u");

function contradictsRoleDenial(
  fact: SceneCastFact & Pick<SceneCastRecord, "sourceId" | "role">,
  denial: { name: string; descriptor: string; sourceId: number },
): boolean {
  if ((fact.role === "user" && fact.sourceId >= denial.sourceId)
    || (fact.kind !== "relationship" && fact.kind !== "identity")
    || (fact.name !== denial.name && fact.key !== denial.name)) return false;
  const otherName = fact.name === denial.name ? fact.key : fact.name;
  const claim = fact.text.replace(/^【\s*/, "").replace(SUBJECT_PREFIX, "").trim();
  const denied = ROLE_SYNONYMS.find(roles => roles.includes(denial.descriptor)) ?? [denial.descriptor];
  if (claim.startsWith(denial.name)) {
    const predicate = claim.slice(denial.name.length).match(POSITIVE_ROLE);
    if (!predicate) return false;
    const rest = claim.slice(denial.name.length + predicate[0].length).split(/[，,。！!；;]/, 1)[0].trim();
    const relationshipPrefix = `${otherName}的`;
    return denied.includes(rest.startsWith(relationshipPrefix) ? rest.slice(relationshipPrefix.length) : rest);
  }
  if (fact.kind !== "relationship" || !claim.startsWith(otherName)) return false;
  const predicate = claim.slice(otherName.length).match(POSITIVE_ROLE);
  if (!predicate) return false;
  const rest = claim.slice(otherName.length + predicate[0].length).split(/[，,。！!；;]/, 1)[0].trim();
  const prefix = `${denial.name}的`;
  if (!rest.startsWith(prefix)) return false;
  const opposite = COMPLEMENTARY_ROLES.find(([left, right]) => left.includes(denial.descriptor) || right.includes(denial.descriptor));
  if (!opposite) return false;
  const related = opposite[opposite[0].includes(denial.descriptor) ? 1 : 0];
  return related.includes(rest.slice(prefix.length));
}
