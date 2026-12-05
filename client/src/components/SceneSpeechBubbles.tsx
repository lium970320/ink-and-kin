import { memo } from "react";
import { Streamdown } from "streamdown";
import { parseSceneSpeech, type SceneSpeechPart } from "@shared/scene-speech";

type SceneSpeechBubblesProps = {
  content: string;
  sourceRole: "user" | "assistant";
  personaName: string;
  personaAvatarUrl?: string | null;
  userName: string;
  streaming?: boolean;
};

const avatarClassName = "mt-0.5 size-9.5 shrink-0 rounded-2xl object-cover ring-1 ring-border/75 shadow-2xs sm:size-10.5";

/** 对白归属只影响显示，整条原消息仍保留原来的角色、内容和编号。 */
export const SceneSpeechBubbles = memo(function SceneSpeechBubbles({
  content,
  sourceRole,
  personaName,
  personaAvatarUrl,
  userName,
  streaming = false,
}: SceneSpeechBubblesProps) {
  const isUser = sourceRole === "user";
  const parsed: SceneSpeechPart[] = isUser
    ? [{ kind: "dialogue", speaker: userName, text: content }]
    : parseSceneSpeech(content, [personaName, userName]);
  if (!parsed.length && !streaming) return null;
  const parts: SceneSpeechPart[] = parsed.length ? parsed : [{ kind: "unattributed", text: "" }];

  return (
    <div className="flex min-w-0 flex-col gap-3">
      {parts.map((part, index) => {
        const credited = part.kind === "dialogue" ? part.speaker : undefined;
        const fromCard = !isUser && credited !== undefined && credited.trim().toLowerCase() === personaName.trim().toLowerCase();
        const speaker = fromCard ? personaName : credited;
        const side = isUser ? "right" : fromCard ? "left" : speaker ? "right" : "center";
        const isStreamingTail = streaming && index === parts.length - 1;
        return (
          <div
            key={index}
            data-scene-part={part.kind}
            data-scene-side={side}
            data-scene-speaker={speaker}
            className={side === "left" ? "flex justify-start gap-2.5 sm:gap-3.5" : side === "right" ? "flex justify-end" : "flex justify-center"}
          >
            {side === "left" && (personaAvatarUrl?.trim()
              ? <img src={personaAvatarUrl} alt={personaName} className={avatarClassName} loading="lazy" />
              : <span aria-hidden="true" className={avatarClassName + " flex items-center justify-center bg-primary/15 font-semibold text-primary"}>{personaName.slice(0, 1)}</span>)}
            <div className={"flex min-w-0 max-w-[86%] flex-col gap-1 sm:max-w-[78%] " + (
              side === "left" ? "items-start" : side === "right" ? "items-end" : "items-center"
            )}>
              {speaker && <span className="max-w-full break-words px-1.5 text-xs font-medium text-muted-foreground">{speaker}</span>}
              <div className={"min-w-0 max-w-full break-words px-4.5 py-3 text-[14px] leading-[1.75] sm:px-5 sm:py-3.5 sm:text-[14.5px] " + (
                side === "left" ? "bubble-ai" : side === "right" ? "bubble-user" : "rounded-2xl border border-border/60 bg-muted/45 text-foreground/85"
              )}>
                {isStreamingTail && !part.text ? (
                  <div className="flex items-center gap-2 px-0.5 py-1 text-muted-foreground">
                    <span aria-hidden="true" className="inline-flex items-center gap-1">
                      <span className="typing-dot" /><span className="typing-dot" /><span className="typing-dot" />
                    </span>
                    <span className="text-xs">正在回应…</span>
                  </div>
                ) : isUser || streaming ? (
                  <span className="whitespace-pre-wrap">
                    {part.text}
                    {isStreamingTail && <span aria-hidden="true" className="ml-1 inline-block h-4 w-1.5 animate-pulse rounded-sm bg-primary/70 align-middle" />}
                  </span>
                ) : (
                  <div className="prose prose-sm dark:prose-invert max-w-none break-words leading-[1.75] tracking-normal [&>p]:my-2 [&>p:first-child]:mt-0 [&>p:last-child]:mb-0">
                    <Streamdown>{part.text}</Streamdown>
                  </div>
                )}
              </div>
            </div>
          </div>
        );
      })}
    </div>
  );
});
