import { afterEach, describe, expect, it, vi } from "vitest";
import { sendPlaygroundBurst, PlaygroundResponse } from "./playground";

const request = {
  key: "secret",
  method: "GET",
  endpoint: "/weather",
  payload: "",
  count: 3,
};

afterEach(() => vi.unstubAllGlobals());

describe("playground bursts", () => {
  it("reports each response including rate limited requests", async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response("allowed", {
          status: 200,
          headers: { "X-RateLimit-Remaining": "0" },
        }),
      )
      .mockResolvedValueOnce(
        new Response("limited", {
          status: 429,
          headers: { "Retry-After": "3" },
        }),
      )
      .mockResolvedValueOnce(new Response("limited", { status: 429 }));
    vi.stubGlobal("fetch", fetchMock);
    let responses: PlaygroundResponse[] = [];
    await sendPlaygroundBurst(
      request,
      () => true,
      (next) => {
        responses = next;
      },
    );
    expect(fetchMock).toHaveBeenCalledTimes(3);
    expect(responses.map((response) => response.status)).toEqual([
      200, 429, 429,
    ]);
    expect(responses[1].headers["Retry-After"]).toBe("3");
  });

  it("stops and reports an error for an invalid credential", async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValue(new Response("Invalid key", { status: 403 }));
    vi.stubGlobal("fetch", fetchMock);
    let responses: PlaygroundResponse[] = [];
    await expect(
      sendPlaygroundBurst(
        request,
        () => true,
        (next) => {
          responses = next;
        },
      ),
    ).rejects.toThrow("Request failed (403)");
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(responses[0].status).toBe(403);
  });

  it("rejects counts outside the allowed range before sending", async () => {
    const fetchMock = vi.fn();
    vi.stubGlobal("fetch", fetchMock);
    await expect(
      sendPlaygroundBurst(
        { ...request, count: 26 },
        () => true,
        () => {},
      ),
    ).rejects.toThrow("between 1 and 25");
    expect(fetchMock).not.toHaveBeenCalled();
  });

  it("stops a burst when the current session is invalidated", async () => {
    let active = true;
    const fetchMock = vi.fn().mockImplementation(async () => {
      active = false;
      return new Response("allowed", { status: 200 });
    });
    const onProgress = vi.fn();
    vi.stubGlobal("fetch", fetchMock);
    await sendPlaygroundBurst(request, () => active, onProgress);
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(onProgress).not.toHaveBeenCalled();
  });
});
