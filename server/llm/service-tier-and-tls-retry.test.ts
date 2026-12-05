import { afterEach, describe, expect, it, vi } from "vitest";
import { normalizeLlmServiceTier, supportsRelayServiceTier } from "../../shared/llm-service-tier";
import { isPreTlsConnectionReset, OpenAIProvider } from "./providers/openai";
import { ClaudeProvider } from "./providers/claude";

afterEach(() => {
  vi.unstubAllGlobals();
});

describe("通用中转站速度档位与 TLS 握手前重连", () => {
  it("normalizeLlmServiceTier 规范化档位且不绑定私有域名", () => {
    expect(normalizeLlmServiceTier("fast")).toBe("fast");
    expect(normalizeLlmServiceTier("ULTRAFAST")).toBe("ultrafast");
    expect(normalizeLlmServiceTier("default")).toBe("default");
    expect(normalizeLlmServiceTier("auto")).toBeNull();
    expect(normalizeLlmServiceTier("")).toBeNull();
    expect(normalizeLlmServiceTier("unknown")).toBeNull();
    expect(supportsRelayServiceTier("OpenAI")).toBe(true);
    expect(supportsRelayServiceTier("CustomRelay")).toBe(true);
    expect(supportsRelayServiceTier("Claude")).toBe(false);
    expect(supportsRelayServiceTier("Ollama")).toBe(false);
  });

  it("OpenAI 兼容提供方在设置 serviceTier 时发送 service_tier，未设置时不发送", async () => {
    const bodies: Array<Record<string, unknown>> = [];
    vi.stubGlobal("fetch", vi.fn(async (_url: string, init?: RequestInit) => {
      bodies.push(JSON.parse(String(init?.body ?? "{}")));
      return new Response(JSON.stringify({ choices: [{ message: { content: "ok" } }] }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }));

    const fastProvider = new OpenAIProvider("OpenAI", "test-key", "https://relay.example.test/v1", "gpt-5", undefined, 1, undefined, {
      serviceTier: "fast",
    });
    await fastProvider.invoke([{ role: "user", content: "hi" }]);

    const plainProvider = new OpenAIProvider("OpenAI", "test-key", "https://relay.example.test/v1", "gpt-5", undefined, 1);
    await plainProvider.invoke([{ role: "user", content: "hi" }]);

    expect(bodies[0]?.service_tier).toBe("fast");
    expect(bodies[1]?.service_tier).toBeUndefined();
  });

  it("TLS 握手完成前 ECONNRESET 时安全重连一次，并严格保持 redirect=error", async () => {
    const preTlsErr = Object.assign(new TypeError("fetch failed"), {
      cause: Object.assign(new Error("Client network socket disconnected before secure TLS connection was established"), {
        code: "ECONNRESET",
      }),
    });
    expect(isPreTlsConnectionReset(preTlsErr)).toBe(true);
    expect(isPreTlsConnectionReset(Object.assign(new Error("socket hang up"), { code: "ECONNRESET" }))).toBe(false);

    let calls = 0;
    const redirects: Array<RequestRedirect | undefined> = [];
    vi.stubGlobal("fetch", vi.fn(async (_url: string, init?: RequestInit) => {
      calls++;
      redirects.push(init?.redirect);
      if (calls === 1) throw preTlsErr;
      return new Response(JSON.stringify({ choices: [{ message: { content: "recovered" } }] }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }));

    const provider = new OpenAIProvider("OpenAI", "test-key", "https://relay.example.test/v1", "gpt-5", undefined, 1);
    const reply = await provider.invoke([{ role: "user", content: "ping" }]);
    expect(reply).toBe("recovered");
    expect(calls).toBe(2);
    expect(redirects).toEqual(["error", "error"]);
  });

  it("Claude 提供方同样支持 TLS 握手前单次重连并保持 redirect=error", async () => {
    const preTlsErr = Object.assign(new TypeError("fetch failed"), {
      cause: Object.assign(new Error("Client network socket disconnected before secure TLS connection was established"), {
        code: "ECONNRESET",
      }),
    });
    let calls = 0;
    vi.stubGlobal("fetch", vi.fn(async (_url: string, init?: RequestInit) => {
      calls++;
      expect(init?.redirect).toBe("error");
      if (calls === 1) throw preTlsErr;
      return new Response(JSON.stringify({ content: [{ type: "text", text: "claude-ok" }] }), {
        status: 200,
        headers: { "Content-Type": "application/json" },
      });
    }));

    const claude = new ClaudeProvider("test-key", "claude-sonnet-4-6", "https://relay.example.test");
    const reply = await claude.invoke([{ role: "user", content: "ping" }]);
    expect(reply).toBe("claude-ok");
    expect(calls).toBe(2);
  });
});
