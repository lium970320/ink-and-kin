const MIN_FRAGMENTS = 3;
const MAX_FRAGMENT_LENGTH = 24;
const VERY_SHORT_SENTENCE_LENGTH = 12;
const TARGET_PARAGRAPH_LENGTH = 84;
const MAX_PARAGRAPH_LENGTH = 150;

// 生图附带段在正文末尾，其内容与其他通道标记、引号台词都不属于可归并的旁白。
const SCENE_TOKENS = /\[\[SCENE_PROMPT\]\][\s\S]*$|\[\[[^\]]*\]\]|“[^”]*”|‘[^’]*’|「[^」]*」|『[^』]*』|＂[^＂]*＂|"[^"\r\n]*"|【|】/g;
const NON_NARRATION_LABEL = /^(?:旁白|动作|台词|对白|场景|系统|导演|地点|时间|开始|开场|结束|切换)$|^(?:系统(?:提示|通知)|导演(?:指令|提示))/;
const SCENE_TRANSITION = /^(?:镜头一转|画面一转|切到|转场|场景切换|与此同时|另一边|另一头|另一处|次日|翌日|第二天|当天晚些时候|当天晚上|那天晚上|翌晨|隔天|后来|片刻之后|过了(?:一|几)[会阵]|[一二三四五六七八九十百几数两半\d]+(?:分钟|刻钟|小时|天|周|个月|年)(?:后|过去))/;
const SENTENCE_END = /[。！？!?…．.]$/;
const PUNCTUATION_BOUNDARY = /[，,、；;。！？!?…．.：:—]/;
const INCOMPLETE_FRAGMENT_END = /[着的地得把被将朝向于从在用给和与及或]$/;
const CONTINUATION_START = /^[的地得了着过们]/;
const HAN_TEXT = new RegExp("\\p{Script=Han}", "u");
const MULTIPLE_SENTENCES = new RegExp("[。！？!?…．.][ \\t]*[\\p{L}\\p{N}]", "u");

type NarrationFragment = { start: number; end: number; text: string };

function isShortNarration(text: string): boolean {
  return text.length <= MAX_FRAGMENT_LENGTH &&
    HAN_TEXT.test(text) &&
    !/[【】\[\]\r\n：:“”‘’「」『』＂"]/.test(text) &&
    !NON_NARRATION_LABEL.test(text) &&
    !SCENE_TRANSITION.test(text) &&
    !MULTIPLE_SENTENCES.test(text);
}

function joinFragments(fragments: NarrationFragment[]): string {
  const paragraphs: string[] = [];
  let paragraph = "";
  let previous = "";
  function finishParagraph() {
    paragraphs.push(`【${paragraph}${PUNCTUATION_BOUNDARY.test(paragraph.slice(-1)) ? "" : "。"}】`);
    paragraph = "";
  }

  for (const { text } of fragments) {
    if (paragraph.length >= TARGET_PARAGRAPH_LENGTH &&
        (SENTENCE_END.test(paragraph) || paragraph.length + text.length + 1 > MAX_PARAGRAPH_LENGTH)) {
      finishParagraph();
    }
    if (!paragraph || PUNCTUATION_BOUNDARY.test(previous.slice(-1)) || PUNCTUATION_BOUNDARY.test(text[0]) ||
        previous.length <= 3 || INCOMPLETE_FRAGMENT_END.test(previous) || CONTINUATION_START.test(text)) {
      paragraph += text;
    } else {
      paragraph += `，${text}`;
    }
    previous = text;
  }
  finishParagraph();
  return paragraphs.join("\n\n");
}

/** 仅用于场景人物正文。整理连续的短旁白，不改对白、完整旁白及通道附带内容。 */
export function mergeFragmentedSceneNarration(text: string): string {
  const result: string[] = [];
  const run: NarrationFragment[] = [];
  let writtenThrough = 0;

  function finishRun() {
    if (run.length >= MIN_FRAGMENTS &&
        (run.some(fragment => !SENTENCE_END.test(fragment.text)) ||
          run.every(fragment => fragment.text.length <= VERY_SHORT_SENTENCE_LENGTH))) {
      result.push(text.slice(writtenThrough, run[0].start), joinFragments(run));
      writtenThrough = run[run.length - 1].end;
    }
    run.length = 0;
  }

  let depth = 0;
  let start = 0;
  for (const token of Array.from(text.matchAll(SCENE_TOKENS))) {
    if (token[0] === "【") {
      if (depth === 0) start = token.index;
      depth++;
    } else if (token[0] === "】" && depth > 0) {
      depth--;
      if (depth !== 0) continue;

      const end = token.index + 1;
      const inner = text.slice(start + 1, token.index).trim();
      const previous = run[run.length - 1];
      if (previous && text.slice(previous.end, start).trim()) finishRun();
      if (isShortNarration(inner)) run.push({ start, end, text: inner });
      else finishRun();
    }
  }
  finishRun();
  return result.length ? result.join("") + text.slice(writtenThrough) : text;
}
