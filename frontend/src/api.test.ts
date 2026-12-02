import { describe, it, expect, vi, afterEach } from "vitest";
import { api, summarize, Telemetry } from "./api";
afterEach(() => vi.unstubAllGlobals());
describe("API client", () => {
  it("sends bearer token and reports server errors", async () => {
    const fetchMock = vi.fn().mockResolvedValue(
      new Response(JSON.stringify({ error: "Invalid API key" }), {
        status: 403,
      }),
    );
    vi.stubGlobal("fetch", fetchMock);
    await expect(api("/api/test", "token")).rejects.toThrow("Invalid API key");
    expect(
      new Headers(fetchMock.mock.calls[0][1].headers).get("Authorization"),
    ).toBe("Bearer token");
  });
  it("handles empty successful responses", async () => {
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response(null, { status: 204 })),
    );
    await expect(api("/api/test")).resolves.toBeNull();
  });
  it("identifies which session received an authentication failure", async () => {
    const dispatchEvent = vi.fn();
    vi.stubGlobal("window", { dispatchEvent });
    vi.stubGlobal(
      "CustomEvent",
      class {
        constructor(
          public type: string,
          public options: { detail: string },
        ) {}
      },
    );
    vi.stubGlobal(
      "fetch",
      vi.fn().mockResolvedValue(new Response(null, { status: 401 })),
    );
    await expect(api("/api/test", "old-token")).rejects.toThrow();
    expect(dispatchEvent.mock.calls[0][0].options.detail).toBe("old-token");
  });
});
describe("telemetry", () => {
  it("counts recorded events by status without inventing requests", () => {
    const rows = ["ALLOWED", "THROTTLED", "RATE_LIMITED", "IP_BLOCKED"].map(
      (status, id) => ({ id, status, createdAt: "" }) as Telemetry,
    );
    expect(summarize(rows)).toEqual({
      total: 4,
      allowed: 2,
      limited: 2,
      other: 0,
    });
  });
});
