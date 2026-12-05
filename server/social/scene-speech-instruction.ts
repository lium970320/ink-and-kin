/** 同一次正文请求的末尾格式约束，不触发额外模型调用。 */
export function buildSceneSpeechOutputContract(personaName: string, userName: string, castNames: readonly string[] = []): string {
  const name = (value: string) => value.replace(/[\r\n：:【】]/g, " ").trim().slice(0, 64);
  const persona = name(personaName);
  const user = name(userName);
  const names = Array.from(new Set([persona, user, ...castNames.map(name)].filter(Boolean))).slice(0, 24);
  return [
    "【本次正文输出格式：发送前一次检查】",
    `已知姓名：${names.join("、")}。这不是强制出场名单；谁实际开口，就使用谁的姓名。`,
    "每个【】之外的对白段落，都必须以“实际说话人姓名：”开头，包括单字、短句、连续发言和旁白之后的下一句。同一个人接着说也重复姓名，不留任何裸台词。",
    `署名用稳定姓名，不能用“我、你、他、她、对方、主角”等代词或泛称替代。句中对别人的称呼不是说话人；${persona}对${user}说话仍署“${persona}：”。配角使用该配角的实际名字，不统一署成${persona}。`,
    "旁白和动作写成完整【】自然段；引述、回忆里的话不能冒充当前人物新开口。只在用户明确要求的范围内代写用户角色台词。",
    `格式示意（只学格式，不照搬剧情）：\n【${persona}把杯子放下。】\n${persona}：${user}，雨停了。\n【${persona}望了一眼窗外。】\n${persona}：现在可以走了。`,
    "历史回复即使漏了姓名，也只参考剧情，不沿用旧格式。输出前逐段核对：是谁说的、姓名是否一致、每段是否都有冒号署名。只输出检查后的剧情正文，不输出检查过程或 thinking/analysis 标签。",
  ].join("\n");
}
