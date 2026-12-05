import { describe, expect, it } from "vitest";
import { parseSceneSpeech, getSceneUserName } from "../../shared/scene-speech";
import { cleanAssistantReply } from "../_core/reply-utils";
import { buildSystemPrompt } from "../_core/persona-utils";
import { extractSceneCastFacts } from "./scene-cast";

const cast = ["林舟", "苏禾"];
const lines = (s: string, known = cast) => parseSceneSpeech(s, known).map(part => [part.speaker ?? part.kind, part.text]);

describe("场景对白的实际说话人", () => {
  it("旧回复开头的模型分析不变成未署名台词，正文引用不被清掉", () => {
    expect(lines('<thinking>Draft: a line\ncontinued</thinking>\n林舟：回来了。')).toEqual([["林舟", "回来了。"]]);
    expect(lines('<analysis>unfinished notes')).toEqual([]);
    expect(lines('<analysis-note>说明</analysis-note>\n阿青：走吧。').at(-1)).toEqual(["阿青", "走吧。"]);
    expect(lines('阿青：纸上写着 <thinking>示例</thinking>。')).toEqual([["阿青", '纸上写着 <thinking>示例</thinking>。']]);
  });
  it("同一具名发言的换行段落延续说话人，旁白或新姓名结束延续", () => {
    expect(lines("阿青：先把雨伞拿上。\n\n外面还在下雨。\n苏禾：好。\n我马上来。\n【门开了。】\n有人吗？")).toEqual([
      ["阿青", "先把雨伞拿上。"], ["阿青", "外面还在下雨。"], ["苏禾", "好。"], ["苏禾", "我马上来。"],
      ["narration", "【门开了。】"], ["unattributed", "有人吗？"],
    ]);
  });
  it("识别自然发声体态但不把听者和未开口的人认作说话人", () => {
    for (const action of ["阿青轻声低语", "阿青呢喃着", "阿青继续说道", "阿青一声声喊着", "阿青的声音平静", "阿青忍不住问"]) {
      expect(lines("【" + action + "】回来吧。").at(-1)).toEqual(["阿青", "回来吧。"]);
    }
    expect(lines("回来呀……\n【苏禾一声声喊着，声音抖得不成样子。】\n林舟：听见了。")[0]).toEqual(["苏禾", "回来呀……"]);
    expect(lines("去吗？\n【阿青一遍遍喊着。】\n开门！").filter(([k]) => k !== "narration")).toEqual([["unattributed", "去吗？"], ["阿青", "开门！"]]);
    expect(lines("去吗？\n【阿青一遍遍喊着。】\n阿青：开门！")[0]).toEqual(["unattributed", "去吗？"]);
    expect(lines("【阿青说。】\n我来。\n她拉好窗帘。\n你留下吗？").slice(-2).map(([k]) => k)).toEqual(["unattributed", "unattributed"]);
    for (const action of ["阿青听见苏禾一声声喊着", "阿青没有继续说", "阿青并未开口", "他一声声喊着"]) {
      expect(lines("回来吧。\n【" + action + "】")[0]).toEqual(["unattributed", "回来吧。"]);
    }
  });
  it("同条回复的三位说话人分别署名，完整旁白独立，发言人和被叫到的人分开", () => {
    expect(lines("【门外响了两声。】\n林舟：阿青，你拿着。\n阿青：好。\n苏禾：我来帮忙。")).toEqual([
      ["narration", "【门外响了两声。】"], ["林舟", "阿青，你拿着。"], ["阿青", "好。"], ["苏禾", "我来帮忙。"],
    ]);
  });
  it("姓名从当前人物卡读取，其他卡也支持不同用户角色名和新角色", () => {
    expect(getSceneUserName({ profileSections: { life: { partnerName: "阿荷" } } })).toBe("阿荷");
    expect(getSceneUserName(null)).toBe("你");
    expect(lines("阿荷：师傅，坐。\nMira Chen：谢谢。\n陆淮：我来。", ["Mira Chen", "阿荷"])).toEqual([
      ["阿荷", "师傅，坐。"], ["Mira Chen", "谢谢。"], ["陆淮", "我来。"],
    ]);
  });
  it("旧旁白中的发声动作可以归给紧随的无引号对白，目光和称呼不足以认定说话人", () => {
    expect(lines("【阿青看着林舟，低声说。】\n你到了。\n【苏禾看向林舟。】\n你听见了吗？")).toEqual([
      ["narration", "【阿青看着林舟，低声说。】"], ["阿青", "你到了。"],
      ["narration", "【苏禾看向林舟。】"], ["unattributed", "你听见了吗？"],
    ]);
    expect(lines("【他看着阿青说】慢一点。").at(-1)).toEqual(["unattributed", "慢一点。"]);
    for (const action of ["最后只说", "小声问", "不知道该怎么说", "一边说", "断断续续地说"]) {
      expect(lines("【" + action + "】可以。").at(-1)).toEqual(["unattributed", "可以。"]);
    }
    for (const action of ["阿青轻轻应了一声", "阿青看着他，声音很轻", "阿青看着他，犹豫了一下，又问", "阿青的声音有些发颤"]) {
      expect(lines("【" + action + "】可以。").at(-1)).toEqual(["阿青", "可以。"]);
    }
    expect(lines("【阿青听出他声音里的紧张】慢点。").at(-1)).toEqual(["unattributed", "慢点。"]);
  });
  it("自然引语前后署名、同一行换人以及括号内实际说话的旧回复", () => {
    expect(lines("阿青问：“去吗？”苏禾回答：“好。”").filter(([k]) => k !== "narration")).toEqual([["阿青", "“去吗？”"], ["苏禾", "“好。”"]]);
    expect(lines("“去吗？”林舟问。")).toEqual([["林舟", "“去吗？”"], ["narration", "林舟问。"]]);
    expect(lines("【阿青问：“去吗？”】").filter(([k]) => k !== "narration")).toEqual([["阿青", "“去吗？”"]]);
    expect(lines("【墙上写着“请敲门”。】")).toEqual([["narration", "【墙上写着“请敲门”。】"]]);
  });
  it("无引号旧台词支持紧邻后置的具名发声和声音主体", () => {
    const raw = "【苏禾攥着棋子，手指贴着棋盘。】\n求饶了？\n【声音沙，低，从喉咙里压出来，带着哑意。林舟把脸从围巾里抬起来，望着棋盘。】";
    expect(lines(raw).filter(([kind]) => kind !== "narration")).toEqual([["林舟", "求饶了？"]]);
    expect(lines("去吗？\n【阿青问，随后拿起雨伞。】")[0]).toEqual(["阿青", "去吗？"]);
    expect(lines("“我来。”\n【阿青的声音沙哑。】")[0]).toEqual(["阿青", "“我来。”"]);
  });
  it("后置线索只认领紧邻一句，明确标签和前置发声优先", () => {
    expect(lines("去吗？\n可以。\n【阿青说。】").slice(0, 2)).toEqual([["unattributed", "去吗？"], ["阿青", "可以。"]]);
    expect(lines("苏禾：我来。\n【阿青问。】")[0]).toEqual(["苏禾", "我来。"]);
    expect(lines("【苏禾说。】我来。\n【阿青问。】")[1]).toEqual(["苏禾", "我来。"]);
    expect(lines("去吗？好。\n【阿青说。】")[0]).toEqual(["unattributed", "去吗？好。"]);
    expect(lines("你还好吗？\n【阿青低声回答。】\n没事。").filter(([kind]) => kind !== "narration")).toEqual([
      ["unattributed", "你还好吗？"], ["阿青", "没事。"],
    ]);
    expect(lines("你还好吗？\n【阿青回答。\n“没事。”】")[0]).toEqual(["unattributed", "你还好吗？"]);
    expect(lines("你还好吗？\n【阿青低声回答。】\n【阿青】：没事。").filter(([kind]) => kind !== "narration")).toEqual([
      ["unattributed", "你还好吗？"], ["阿青", "没事。"],
    ]);
  });
  it("后置纯动作、听者、转述和不明声音仍不能代替说话人证据", () => {
    for (const narration of [
      "林舟看向阿青。", "阿青听见林舟说。", "墙上写着“阿青说”。",
      "声音从门外传来。林舟把脸抬起来。", "声音很低。苏禾听着林舟的话。",
      "声音很低。他把脸抬起来。", "声音沙哑。阿青看向林舟。",
      "声音压得很低。阿青抬起头听着，始终没有开口。",
      "声音很低。阿青把脸转向门外的说话人。",
      "声音很低。阿青把脸从围巾里抬起来，但没有开口。",
      "声音很低。阿青把脸从围巾里抬起来，听着门外的声音。",
    ]) expect(lines("来了吗？\n【" + narration + "】")[0]).toEqual(["unattributed", "来了吗？"]);
  });
  it("同一行多位署名，不把对白内引用的姓名、冒号或方括号另分给第三人", () => {
    expect(lines("阿青：“纸上是‘苏禾：晚到’和【三点见】。”林舟：收到。")).toEqual([
      ["阿青", "“纸上是‘苏禾：晚到’和【三点见】。”"], ["林舟", "收到。"],
    ]);
    expect(lines("阿青：好了。苏禾：等我。")).toEqual([["阿青", "好了。"], ["苏禾", "等我。"]]);
  });
  it("换行的明确署名可用，提示、拟声、不明旧对白都不会变成人物名", () => {
    expect(lines("【阿青】：回来啦。\n苏禾：\n等我。")).toEqual([["阿青", "回来啦。"], ["苏禾", "等我。"]]);
    expect(lines("阿青，你回来了？\n地点：木工坊。")).toEqual([["unattributed", "阿青，你回来了？"], ["unattributed", "地点：木工坊。"]]);
    expect(lines("【风声里有【一阵脚步】。】\n[[SCENE_PROMPT]]阿青：后端附加描述")).toEqual([["narration", "【风声里有【一阵脚步】。】"]]);
    const partial = "【".repeat(4000);
    expect(lines(partial + "\n阿禾：我到了。")).toEqual([["unattributed",partial],["阿禾","我到了。"]]);
  });
  it("交付清洗保留首行真实姓名、引语和段落；普通私聊沿用原清洗", () => {
    const raw = "苏禾：我去。\n【门开了。】\n阿青：“我也去。”\n林舟：等我。";
    expect(cleanAssistantReply(raw, "", { immersiveMode: true })).toBe(raw);
    expect(cleanAssistantReply("助手：我去。")).toBe("我去。");
  });
  it("新署名只给配角登记有据可查的出场，角色在台词里声称的关系不能当作用户设定", () => {
    const facts = extractSceneCastFacts("林舟：还有谁在？\n阿禾：我开玩笑说自己是苏禾的老师。", { role: "assistant", baseNames: cast });
    expect(facts).toEqual([{name:"阿禾", kind:"presence", key:"登场", text:"阿禾："}]);
    expect(lines("林舟：“栏里写着：\n苏禾：请假。”\n阿禾：我看到了。").map(([name]) => name)).toEqual(["林舟", "阿禾"]);
  });
  it("互动场景的生成提示使用所选人物与用户的姓名，日常没有分角色气泡要求", () => {
    const persona = { name: "林岚", personaData: {profileSections:{life:{partnerName:"阿荷"}}} };
    const prompt = buildSystemPrompt(persona, { immersiveMode: true, sceneSpeakerLabels: true });
    expect(prompt).toContain("林岚开口署“林岚：”");
    expect(prompt).toContain("阿荷开口署“阿荷：”");
    expect(prompt).not.toContain("剧本式“林岚：”前缀");
    expect(prompt).toContain("台词后补声音或动作描写不能替代姓名标签");
    expect(buildSystemPrompt(persona)).not.toContain("每次发言单独起一行");
    expect(buildSystemPrompt(persona)).not.toContain("【场景台词署名检查】");
  });
});
