import { mergeFragmentedSceneNarration } from "./scene-narration";
import { AMBIGUOUS_NAME, LIKELY_NAME, REPEATED_ADVERB, REPEATED_NICKNAME } from "./scene-character-name";

export type SceneSpeechPart = {
  kind: "dialogue" | "narration" | "unattributed";
  text: string;
  speaker?: string;
};

export const DEFAULT_SCENE_USER_NAME = "你";

export function getSceneUserName(data: unknown): string {
  const config = data as { profileSections?: { life?: { partnerName?: unknown } } } | null;
  const name = config?.profileSections?.life?.partnerName;
  return typeof name === "string" && name.trim() ? name.trim() : DEFAULT_SCENE_USER_NAME;
}

const QUOTES: Record<string, string> = { "“": "”", "‘": "’", "「": "」", "『": "』", "＂": "＂", '"': '"' };
const NAME_SHAPE = /^(?:[\u3400-\u9fff·]{1,8}|[A-Za-zÀ-ž][A-Za-zÀ-ž.'’ -]{0,32})$/;
const RESERVED = /^(?:我|你|您|他|她|它|你们|他们|她们|大家|两人|对方|那人|那位|有人|人物|角色|配角|台词|对白|旁白|动作|场景|场景描写|背景|备注|时间|地点|姓名|注意|提示|系统|系统提示|导演|内心|心声|心理|未署名|助手|用户|assistant|user|narrator|https?|ftp)$/i;
const NOT_A_NAME = /[的着了]|(?:^(?:随后|然后|只见|这时|刚才|似乎|想到|听到|听见|听说|我|你|她|他))|(?:望向|看着|看向|转向|听|问|说|答|叫|喊|开口|回应|接话|补充|嘀咕|回头|抬头|脸上|嘴唇|忍不住|正在|轻声|低声)/;
const SPEAK = "(?:开口(?:说(?:道)?|问(?:道)?)?|回答(?:道|着)?|答(?:道|了一句)?|说道|说(?:着|了(?:一句|一声|句|声))?|问(?:道|着|了(?:一句|声))?|接(?:话|口)(?:道)?|回(?:了?一句|应(?:道)?|道)|喊(?:道|着|了(?:一句|声))?|嘀咕(?:道|着)?|低语(?:道|着)?|呢喃(?:道|着)?|补充(?:道)?|应(?:了(?:一句|一声|声)|道)|叫(?:着|了?一声|道))";
const MANNER = "(?:(?:轻轻地?|慢慢地?|大声地?|小声地?|低声|轻声|沉声|柔声|朗声|高声|笑着|叹着气|犹豫地?|低低地?|缓缓地?|一遍遍地?|断断续续地?|一字一句地?|忽然|终于|又|才|先|接着|随口|认真地?|压低声音|抬头|转头|回头|忍不住|忙|连忙|低下头|(?:还)?在那边|看着[^，。；：]{1,10}|望向[^，。；：]{1,10}|(?:转身|转过头|转头|转向)?(?:对着|对|朝|向)[^，。；：]{1,10})\\s*)";
const SUBJECT = "([\\u3400-\\u9fff·]{1,8}?|[A-Za-zÀ-ž][A-Za-zÀ-ž.'’ -]{0,32}?)";
const SUBJECT_CUE = new RegExp("^" + SUBJECT + "\\s*" + MANNER + "{0,3}" + SPEAK + "(?:了一句|一声)?$");
const CONTINUED_SUBJECT_CUE = new RegExp("^" + SUBJECT + "\\s*(?:一声声|一遍遍|继续|接着|轻轻|低低)(?:地)?" + SPEAK + "$");
const CUE_ONLY = new RegExp("^" + MANNER + "{0,3}" + SPEAK + "$");
const ADDRESSEE = new RegExp("^" + SUBJECT + "\\s*(?:轻声|低声|开口)?问(?:了)?([\\u3400-\\u9fff·]{2,6})$");
const SUBJECT_ACTION = new RegExp("^(?:可是|但|可|而|随后|这时)?" + SUBJECT + "(?:转头看向|看向|望着|看着|转向|面对|抬起头|抬头|转过身|停下来|放下|站起|走到|走上前|摇摇头|点点头|抱着|低着头|还是低着头|突然凑到|凑到)");
const VOICE_TONE = "(?:声音|语气|嗓音)(?:很|又|更|有些|有点|发|低|轻|压|闷|微|带着|沙|哑|沉|随意|平静|温柔|急促|颤抖)[^，。；：]{0,14}";
const NAMED_VOICE = new RegExp("^" + SUBJECT + "的" + VOICE_TONE + "$");
const TONE_ONLY = new RegExp("^" + VOICE_TONE + "$");
const VOICE_OPENING = new RegExp("^" + VOICE_TONE);
const VOICE_SUBJECT_CONTINUATION = new RegExp("^" + SUBJECT + "把脸从[^。！？!?；;]{1,30}抬(?:起来|起)");
const PAUSE = /^(?:犹豫|迟疑|停顿|想)(?:了)?一下$/;
const LAST_PUNCT = /[\s：:。！？!?，,；;]+$/;
const SPOKEN_TITLE = /^(?:姑娘|男孩|女孩|店员|店主|老板娘?|师傅|师父|徒弟|妈妈|爸爸|哥哥|姐姐|弟弟|妹妹|老伴儿?|阿姨|医生|护士|侍者|队长|客人|老师)$/;

function isName(value: string, known: ReadonlySet<string>): boolean {
  if (!value || value.length > 64 || RESERVED.test(value)) return false;
  return known.has(value) || (NAME_SHAPE.test(value) && !NOT_A_NAME.test(value) && !/^(?:正在|终于|轻轻|慢慢|压低声音|低头|抬头|转身)$/.test(value));
}

function reportedName(value: string, known: ReadonlySet<string>): boolean {
  if (!isName(value, known)) return false;
  return known.has(value) || SPOKEN_TITLE.test(value) || (!AMBIGUOUS_NAME.test(value) &&
    (LIKELY_NAME.test(value) || (REPEATED_NICKNAME.test(value) && !REPEATED_ADVERB.test(value))));
}

/** 只从明确的发声动作取主体。凝视、称呼或一句话里出现某个名字不能确定说话人。 */
function cueSpeaker(text: string, known: ReadonlySet<string>): string | undefined {
  // 只沿当前句的语法主体承接，不从上一个独立句借名字。
  const sentence = text.trim().replace(LAST_PUNCT, "").split(/[。！？!?；;\n]/).at(-1) ?? "";
  const clauses = sentence.split(/[，,]/).map(s => s.trim()).filter(Boolean);
  const last = clauses.at(-1) ?? "";
  if (!last || last.length > 96 || !/[说问答喊应道口句声咕充话气语喃叫]/.test(last)) return;
  if (/(?:没有|并未|不曾|不能|无法|没|未|别|不肯|不愿|不再|并不|不)(?:继续|再|直接)?(?:说|问|喊|叫|开口|回答|低语|呢喃)/.test(last)) return;
  const subject = (last.match(CONTINUED_SUBJECT_CUE) ?? last.match(SUBJECT_CUE) ?? last.match(NAMED_VOICE))?.[1]?.trim();
  if (subject && reportedName(subject, known)) return subject;
  const question = last.match(ADDRESSEE);
  if (question && reportedName(question[1], known) && reportedName(question[2], known)) return question[1];
  if (CUE_ONLY.test(last) || TONE_ONLY.test(last)) {
    const prior = clauses.at(-2) ?? "";
    const earlier = (PAUSE.test(prior) ? clauses.at(-3) : prior)?.match(SUBJECT_ACTION)?.[1]?.trim();
    if (earlier && reportedName(earlier, known)) return earlier;
  }
  return undefined;
}

/** 旧正文也会先写台词，再在紧邻旁白里交代声音及其主体。 */
function postposedSpeaker(text: string, known: ReadonlySet<string>, hasFollowingSpeech: boolean, followingSpeaker?: string): string | undefined {
  // 旁白内已有引语，或明确描写听者/未开口者时，不反向认领台词。
  if (/[“”‘’「」『』＂"]|(?:听见|听到|听着|倾听|聆听|传来|回想|记起|说话人|声音的主人|声音来自)|(?:没有|没|未|不曾)(?:开口|说话|出声|发声)/.test(text)) return;
  const sentences = text.trim().split(/[。！？!?；;\n]/).map(value => value.trim()).filter(Boolean);
  const first = sentences[0] ?? "";
  if (!first) return;
  const named = cueSpeaker(first, known) ?? cueSpeaker(first.split(/[，,]/)[0], known);
  // 后面还有对白时，明确的“某人回答/说”优先作为后文引导，不能把前面的问句也归给答者。
  const retrospective = /(?:一声声|一遍遍)(?:地)?(?:喊|叫)着/.test(first);
  if (named) return hasFollowingSpeech && !(retrospective && followingSpeaker && followingSpeaker !== named) ? undefined : named;
  // “声音沙，低……。某人把脸抬起来……”是同段后置发声描写。
  // 只承接声音后紧随的具名抬脸构式，不把一般转头、看向、听声动作当成发声。
  if (!VOICE_OPENING.test(first)) return;
  const continuation = sentences[1] ?? "";
  const subject = continuation.match(VOICE_SUBJECT_CONTINUATION)?.[1]?.trim();
  return subject && reportedName(subject, known) ? subject : undefined;
}

function readLabel(text: string, known: ReadonlySet<string>) {
  const match = text.match(/^(?:\*\*)?([^：:\n【】“”‘「」『』＂"。！？!?，,；;]{1,64}?)(?:\*\*)?\s*[：:]\s*(?:\*\*)?/);
  if (!match) return;
  const name = match[1].trim();
  if (isName(name, known)) return { name, length: match[0].length };
}

/** 只记录闭合标记；流式回复中尚未配对的开头不会反复扫描余下的全文。 */
function quoteSpans(text: string): Map<number, number> {
  const ends = new Map<number, number>();
  const stack: number[] = [];
  for (let i = 0; i < text.length; i++) {
    const c = text[i];
    const last = stack.at(-1);
    if (last !== undefined && c === QUOTES[text[last]]) {
      ends.set(last, i + 1);
      stack.pop();
    } else if (QUOTES[c] && (last === undefined || c !== '"')) stack.push(i);
  }
  return ends;
}

function bracketSpans(text: string, quotes: Map<number, number>): Map<number, number> {
  const ends = new Map<number, number>();
  const stack: number[] = [];
  for (let i = 0; i < text.length; i++) {
    const quoted = quotes.get(i);
    if (quoted !== undefined) { i = quoted - 1; continue; }
    if (text[i] === "【") stack.push(i);
    if (text[i] === "】" && stack.length) ends.set(stack.pop()!, i + 1);
  }
  return ends;
}

function parseProse(text: string, known: Set<string>, suggested?: string): SceneSpeechPart[] {
  const parts: SceneSpeechPart[] = [];
  function add(kind: SceneSpeechPart["kind"], value: string, speaker?: string) {
    if (value.trim()) parts.push({ kind, text: value.trim(), ...(speaker ? { speaker } : {}) });
  }
  // 先划出有署名的回合，跳过引语内部的冒号。兼容多人台词挤在同一行。
  const labels: Array<{ at: number; length: number; name: string }> = [];
  const quotes = quoteSpans(text);
  for (let i = 0; i < text.length; i++) {
    if (i === 0 || /[。！？!?；;”’」』＂"]/.test(text[i - 1])) {
      const padded = text.slice(i).match(/^\s*/)?.[0].length ?? 0;
      const label = readLabel(text.slice(i + padded), known);
      if (label) {
        labels.push({ at: i + padded, ...label });
        known.add(label.name);
        i += padded + label.length - 1;
        continue;
      }
    }
    const end = quotes.get(i);
    if (end !== undefined) i = end - 1;
  }

  function legacy(value: string) {
    let start = 0;
    // value 可能是首个姓名标签之前的子串，位置必须相对于这个子串。
    const legacyQuotes = quoteSpans(value);
    for (let i = 0; i < value.length; i++) {
      const end = legacyQuotes.get(i);
      if (end === undefined || end > value.length) continue;
      const before = value.slice(start, i);
      const tail = value.slice(end);
      const afterTag = tail.match(/^[，,\s]*([^“”‘’「」『』＂"【】。！？!?；;，,：:\n]{1,45})(?:[。！？!?，,；;]|$)/);
      const beforeSpeaker = cueSpeaker(before, known);
      const afterSpeaker = afterTag ? cueSpeaker(afterTag[1], known) : undefined;
      const speaker = beforeSpeaker ?? (!before.trim() ? afterSpeaker ?? suggested : undefined);
      if (speaker) {
        add("narration", before);
        add("dialogue", value.slice(i, end), speaker);
        start = end;
        if (!beforeSpeaker && afterSpeaker && afterTag) {
          add("narration", afterTag[0]);
          start += afterTag[0].length;
        }
        suggested = undefined;
        i = start - 1;
      } else {
        i = end - 1;
      }
    }
    const rest = value.slice(start);
    if (rest.trim()) {
      const cue = cueSpeaker(rest, known);
      add(cue ? "narration" : suggested ? "dialogue" : "unattributed", rest, cue ? undefined : suggested);
    }
  }

  legacy(text.slice(0, labels[0]?.at ?? text.length));
  labels.forEach((label, index) => add("dialogue",
    text.slice(label.at + label.length, labels[index + 1]?.at ?? text.length), label.name));
  return parts;
}

/** 按原文顺序生成展示片段。数据库消息和发送者不随气泡分段改变。 */
export function parseSceneSpeech(content: string, knownNames: readonly string[] = []): SceneSpeechPart[] {
  // 部分旧回复把分析块写进正文；它不是任何人物的台词。
  // 只处理开头的独立块，台词里的代码或引用保持原样。
  let display = content;
  for (;;) {
    const opening = display.match(/^\s*<(thinking|think|reasoning|analysis)(?=\s|>)[^<>]*>/i);
    if (!opening) break;
    const closing = new RegExp("<\\s*/\\s*" + opening[1] + "\\s*>", "i").exec(display.slice(opening[0].length));
    if (!closing) return [];
    display = display.slice(opening[0].length + closing.index + closing[0].length);
  }
  const raw = mergeFragmentedSceneNarration(display.split("[[SCENE_PROMPT]]", 1)[0]);
  const known = new Set(knownNames.filter(Boolean));
  const parts: SceneSpeechPart[] = [];
  let pending: string | undefined;
  function prose(value: string) {
    let explicitTurn: string | undefined;
    // 多行引语里的“某人：”仍属于整段引语，不能把被引用的人画成另一个说话人。
    const lines: string[] = [];
    const quotes = quoteSpans(value);
    let begin = 0;
    for (let i = 0; i < value.length; i++) {
      const end = quotes.get(i);
      if (end !== undefined) { i = end - 1; continue; }
      if (value[i] === "\n") {
        lines.push(value.slice(begin, i));
        begin = i + 1;
      }
    }
    lines.push(value.slice(begin));
    for (const rawLine of lines) {
      const line = rawLine.trim();
      if (!line) continue;
      const named = readLabel(line, known);
      if (named && !line.slice(named.length).trim()) {
        known.add(named.name);
        pending = named.name;
        explicitTurn = named.name;
        continue;
      }
      if (/^(?:旁白|动作|场景描写)[：:]/.test(line) || /^(?:（[^）]*）|\*[^*]+\*)$/.test(line)) {
        parts.push({ kind: "narration", text: line });
        pending = cueSpeaker(line.replace(/^(?:旁白|动作|场景描写)[：:]|^[（*]|[）*]$/g, ""), known);
        explicitTurn = undefined;
        continue;
      }
      const parsed = parseProse(line, known, explicitTurn ?? pending);
      parts.push(...parsed);
      // 同一正文块里，一个姓名标签可以引出多段话；空行不表示换人。
      // 遇到旁白时外层会重新计算线索，不能跨旁白盲目延续。
      explicitTurn = (named || explicitTurn) && parsed.at(-1)?.kind === "dialogue" ? parsed.at(-1)?.speaker : undefined;
      pending = cueSpeaker(line, known);
    }
  }
  let cursor = 0;
  const quotes = quoteSpans(raw);
  const brackets = bracketSpans(raw, quotes);
  for (let i = 0; i < raw.length; i++) {
    const end = brackets.get(i);
    if (end === undefined) continue;
    const beforeCount = parts.length;
    prose(raw.slice(cursor, i));
    const inside = raw.slice(i + 1, end - 1);
    const tag = raw.slice(end).match(/^[ \t]*[：:]/);
    if (tag && isName(inside.trim(), known)) {
      pending = inside.trim();
      known.add(pending);
      cursor = end + tag[0].length;
    } else {
      const preceding = parts.at(-1);
      if (parts.length > beforeCount && preceding?.kind === "unattributed") {
        const utterance = preceding.text.replace(/^[“‘「『＂"]|[”’」』＂"]$/g, "").replace(/[。！？!?…]+$/, "");
        const following = raw.slice(end).trimStart();
        const followingTag = following.match(/^【([^】\n]{1,64})】[ \t]*[：:]/)?.[1]?.trim();
        const followingSpeaker = followingTag && isName(followingTag, known) ? followingTag : readLabel(following, known)?.name;
        const speaker = /[。！？!?]/.test(utterance) ? undefined
          : postposedSpeaker(inside, known, Boolean(following && (!following.startsWith("【") ||
            (followingTag && isName(followingTag, known)))), followingSpeaker);
        if (speaker) {
          preceding.kind = "dialogue";
          preceding.speaker = speaker;
        }
      }
      const embedded = /[“‘「『＂"]/.test(inside) ? parseProse(inside, known) : [];
      if (embedded.some(part => part.kind === "dialogue")) {
        for (const part of embedded) parts.push(part.kind === "dialogue" ? part : { kind: "narration", text: part.text });
      } else parts.push({ kind: "narration", text: raw.slice(i, end) });
      pending = cueSpeaker(inside, known);
      cursor = end;
    }
    i = cursor - 1;
  }
  prose(raw.slice(cursor));
  return parts;
}
