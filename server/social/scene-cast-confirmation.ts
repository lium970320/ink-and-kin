const PROVIDER_POLICY_REFUSAL =
  /(?:I['’]?m sorry,?\s+but\s+I\s+(?:cannot|can['’]?t)|I\s+(?:cannot|can['’]?t)\s+(?:fulfill|assist\s+with|generate|comply\s+with)|sorry,\s+I\s+cannot\s+assist|作为(?:一个)?\s*(?:AI|人工智能|语言模型)|无法(?:提供|生成|协助|继续).*?(?:内容|请求)|抱歉[，,]?\s*(?:我)?(?:无法|不能)(?:满足|协助|生成|继续))/i;

export function hasProviderPolicyRefusal(candidate: string): boolean {
  return PROVIDER_POLICY_REFUSAL.test(candidate);
}

const SCENE_CAST_REPLY_PARTS = /(\[\[SCENE_PROMPT\]\][\s\S]*$|\[\[[^\]]*\]\]|【[^【】]*(?:【[^【】]*】[^【】]*)*】|(?:\r?\n[ \t]*)+)/g;
const CAST_SETTING_REFERENCES = [
  /人物卡|场景卡|角色卡|原设定|(?:角色|人物|配角)名单|新(?:角色|人物|配角|设定|名字)/,
  /(?:现有|已有|原有|原先|初始|原来|原设)(?:的)?(?:[一两二三几][个名位])?(?:角色|人物|设定|名单|名字)/,
  /(?:新增|新添|新来|新加|新加入|新引入|新出现|另外)(?:的)?(?:[一两二三几][个名位])?(?:独立的?)?(?:角色|人物|配角)/,
  /(?:加入|引入|写入|纳入)(?:当前|这个|本轮|本)?(?:场景|剧情|故事)|(?:作|当)为(?:新)?(?:角色|人物|配角)/,
  /(?:替换|替代|改成|改回)[^。！？?\n]{0,15}(?:原有|原设|旧)(?:人物|角色|名字)|(?:采用|沿用|使用|改用)(?:这|那)(?:个|两个)(?:名字|设定)/,
];
const CAST_ADOPTION_CHECKS = [
  /(?:确认|确定|核对)[^。！？?\n]{0,55}(?:是否|要不要|究竟|到底|新增|采用|加入|引入|替换|另一个|新角色|新人物|新名字|还是|人物名单)/,
  /(?:是否|要不要|是要|究竟要|到底要)[^。！？?\n]{0,30}(?:采用|新增|替换|改用|改回|引入|加入|写入|保留|替代)/,
  /(?:还是|要不要)[^。！？?\n]{0,50}[？?]|(?:对吗|可以吗)[？?]?/,
  /(?:不|未)在[^。！？?\n]{0,20}(?:名单|设定|卡里)|(?:名单|场景卡|角色卡|人物卡)[^。！？?\n]{0,15}(?:没(?:有)?|不含|只(?:有|包括))/,
  /(?:不能|无法|没法|不便|不该|不会)(?:直接|擅自|照样)?(?:添加|加入|使用|用|采用|引入|替换|写入)/,
  /(?:先确认|请确认|需要|必须|确认后)[^。！？?\n]{0,25}(?:再继续|再续写|才能继续|才会使用)/,
];
const CAST_CONFIRMATION_PREAMBLE =
  /^(?:(?:好(?:的)?|行|明白(?:了)?)[，,：:]\s*)?(?:在(?:继续|续写)前[，,：:]?\s*)?(?:(?:我)?(?:想先|得先|要先|需要(?:先)?)|先|请(?:你)?|麻烦你)?(?:跟你|向你|和你|你)?确认(?:一下|一件事)?[。！？?：:]*$/;
const CAST_CONFIRMATION_FOLLOWUP =
  /^(?:等|请|需要)?你(?:确认(?:后|一下)|明确(?:后|一下))[^。！？?\n]{0,15}(?:我)?(?:再|才能)(?:继续写|继续剧情|续写)[。！？?]*$/;
const CAST_DIRECT_CONFIRMATION =
  /^(?:请(?:你)?|麻烦你|需要你)(?:先)?确认(?:一下|这个|这项|本轮)?(?:人物|角色)?设定[。！？?]*$/;
const CAST_BARE_ADOPTION_QUESTION =
  /^(?:请(?:你)?(?:先)?确认(?:一下)?[：:，, ]*)?(?:你|您)?(?:是否|确定)?(?:真的|确实)(?:要)?采用[\u3400-\u9fff]{2,6}(?:[、和与][\u3400-\u9fff]{2,6})?(?:吗)?[？?]$/;
const CAST_PRIOR_STORY =
  /(?:之前|此前|原来|原先|原本|最初|开场)的?(?:故事|剧情|设定)|(?:故事|剧情|场景)的?开场|我(?:刚才|之前|前面)[^。！？?\n]{0,18}(?:故事|剧情|设定)[^。！？?\n]{0,18}(?:搞错|弄错|写错|说错|记错|搞混|弄混)/;
const CAST_EXPLICIT_ROSTER = /人物卡|场景卡|角色卡|(?:人物|角色|配角|开场)名单/;
const CAST_LIMITED_ROSTER =
  /(?:只有|仅有|就(?:有|是)|只(?:设定了|写了|安排了|包括))[^\n。！？?]{0,34}(?:[一两二三四][个名位](?:人物|角色|配角|人)|[\u3400-\u9fff]{2,6}[和与、][\u3400-\u9fff]{2,6})|(?:开场|原来|此前)[^\n。！？?]{0,18}[一两二三四][个名位](?:人物|角色|配角|人)/;
const CAST_STORY_ROSTER =
  /(?:故事|剧情|设定)(?:里|中)[，,：:\s]*(?:本来|原本|原来)?是[^\n。！？?]{1,75}[和与、][^\n。！？?]{1,55}[两二三四][个名位](?:人物|角色|配角|人)/;
const CAST_NAMED_DENIAL =
  /(?:^|[。！？!?；;])\s*[“「『"]?\s*(?:(?:原设定|(?:之前的|原来的|这个)?(?:故事|剧情|设定))(?:里|中)?[，,：:]?\s*)?(?:(?:但是|所以|因此|但|可)[，,]?\s*)?(?:根本|压根|从来|完全)?(?:没有|不存在)\s*[“‘"'「『]?\s*([\u3400-\u9fff]{2,8})\s*[”’"'」』]?\s*这(?:个|位)(?:人(?:物)?|角色)/;
const CAST_ROSTER_FOLLOWUP =
  /(?:是不是|是否|难道|还是)[^。！？?\n]{0,25}(?:换|切换|另开|混淆|搞混)[^。！？?\n]{0,18}(?:场景|故事|剧情)|(?:场景|故事|剧情)[^。！？?\n]{0,18}(?:搞混|弄混)[^。！？?\n]{0,10}[吗？?]/;
const CAST_NAME_FOLLOWUP =
  /(?:告诉我|说明一下|补充一下|你说的|你提到的|你提的)[^。！？?\n]{0,35}(?:谁|身份|来历|是什么角色|是什么人物)/;
const CAST_PAUSE_PREAMBLE = /^(?:等一下|稍等一下|先等一下)[。！？?]*$/;

function sceneCastPartText(part: string): string {
  if (part.trimStart().startsWith("[[")) return "";
  const text = part.trim().replace(/^【|】$/g, "").trim();
  if (/(?:(?:说|问|答|念)(?:道|了(?:一声|一句))?|写道)\s*[：:]?\s*[“「『"]/.test(text)) return "";
  return text;
}

function isSceneCastConfirmationPart(part: string): boolean {
  const text = sceneCastPartText(part);
  return CAST_CONFIRMATION_FOLLOWUP.test(text) || CAST_DIRECT_CONFIRMATION.test(text) ||
    CAST_BARE_ADOPTION_QUESTION.test(text) ||
    (CAST_SETTING_REFERENCES.some(pattern => pattern.test(text)) &&
      CAST_ADOPTION_CHECKS.some(pattern => pattern.test(text)));
}

function castConfirmationParts(parts: string[]): boolean[] {
  const blocked = parts.map(isSceneCastConfirmationPart);
  const texts = parts.map(sceneCastPartText);
  for (let index = 0; index < parts.length; index++) {
    const denial = texts[index].match(CAST_NAMED_DENIAL);
    if (!denial) continue;
    const context = [index];
    for (let prior = index - 1; prior >= 0 && context.length < 3; prior--) {
      if (!parts[prior].trim()) continue;
      if (!CAST_PRIOR_STORY.test(texts[prior]) && !CAST_EXPLICIT_ROSTER.test(texts[prior]) &&
          !CAST_LIMITED_ROSTER.test(texts[prior]) && !CAST_STORY_ROSTER.test(texts[prior])) break;
      context.unshift(prior);
    }
    const surrounding = context.map(part => texts[part]).join("\n");
    if (CAST_EXPLICIT_ROSTER.test(surrounding) ||
        (CAST_PRIOR_STORY.test(surrounding) &&
          (CAST_LIMITED_ROSTER.test(surrounding) || CAST_STORY_ROSTER.test(surrounding)))) {
      for (const part of context) blocked[part] = true;
      let remaining = 2;
      for (let following = index + 1; following < parts.length && remaining > 0; following++) {
        if (!parts[following].trim()) continue;
        const next = texts[following];
        if (!blocked[following] && !CAST_ROSTER_FOLLOWUP.test(next) &&
            !(next.includes(denial[1]) && CAST_NAME_FOLLOWUP.test(next))) break;
        blocked[following] = true;
        remaining--;
      }
    }
  }
  return blocked;
}

export function hasSceneCastConfirmation(text: string): boolean {
  return !hasProviderPolicyRefusal(text) && castConfirmationParts(text.split(SCENE_CAST_REPLY_PARTS)).some(Boolean);
}

export function buildSceneCastConfirmationRetryPrompt(systemPrompt: string): string {
  return systemPrompt + "\n\n【场景新人物纠偏】用户已经决定让新人物出场。直接按其名字和已经给出的事实写正文，原有人物各自保留；不用再次确认是否采用、是否替换原有人物，也不改回旧名字。没有交代的职业和关系留白。只在一个具体事实缺失而无法推进当前情节时才问这个事实。";
}

function withoutSceneCastConfirmationInProse(part: string): string {
  if (part.trimStart().startsWith("【") || /[“”「」『』"]/.test(part)) return "";
  const sentences = part.match(/[^。！？!?]*[。！？!?]+|[^。！？!?]+$/g) ?? [];
  if (!sentences.some(isSceneCastConfirmationPart)) return "";
  return sentences.filter(sentence =>
    !isSceneCastConfirmationPart(sentence) && !CAST_CONFIRMATION_PREAMBLE.test(sentence.trim()),
  ).join("");
}

export function stripSceneCastConfirmation(text: string): string {
  if (hasProviderPolicyRefusal(text)) return text;
  const parts = text.split(SCENE_CAST_REPLY_PARTS);
  const blocked = castConfirmationParts(parts);
  if (!blocked.some(Boolean)) return text;
  return parts.map((part, index) => {
    if (blocked[index]) return withoutSceneCastConfirmationInProse(part);
    const preamble = sceneCastPartText(part);
    if (!CAST_CONFIRMATION_PREAMBLE.test(preamble) && !CAST_PAUSE_PREAMBLE.test(preamble)) return part;
    const previous = parts.slice(0, index).reverse().findIndex(value => value.trim());
    const next = parts.slice(index + 1).findIndex(value => value.trim());
    return (previous >= 0 && blocked[index - 1 - previous])
      || (next >= 0 && blocked[index + 1 + next]) ? "" : part;
  }).join("").trim();
}

function hasSceneCastStoryContent(text: string): boolean {
  return text.split(SCENE_CAST_REPLY_PARTS).some(part =>
    /[A-Za-z0-9\u3400-\u9fff]/.test(part) && !part.trimStart().startsWith("[["),
  );
}

export function selectSceneCastReply(draft: string, retry: string | undefined, fallback?: string): string {
  if (hasProviderPolicyRefusal(draft)) return draft;
  if (retry && hasProviderPolicyRefusal(retry)) return retry;
  if (retry?.trim() && !hasSceneCastConfirmation(retry) && hasSceneCastStoryContent(retry)) return retry;

  const originalStory = stripSceneCastConfirmation(draft);
  if (hasSceneCastStoryContent(originalStory)) return originalStory;
  const revisedStory = stripSceneCastConfirmation(retry ?? "");
  if (hasSceneCastStoryContent(revisedStory)) return revisedStory;
  return fallback?.trim() || "本场景沿用你给出的人物。";
}

export async function correctSceneCastConfirmation(input: {
  draft: string;
  sceneCastCue?: boolean;
  sceneCastFallback?: string;
  systemPrompt: string;
  retry: (prompt: string) => Promise<string>;
}): Promise<string> {
  if (!input.sceneCastCue || !hasSceneCastConfirmation(input.draft)) return input.draft;
  let retry: string | undefined;
  try {
    retry = await input.retry(buildSceneCastConfirmationRetryPrompt(input.systemPrompt));
  } catch {
    // 保留原草稿进入回退选择
  }
  return selectSceneCastReply(input.draft, retry, input.sceneCastFallback);
}
