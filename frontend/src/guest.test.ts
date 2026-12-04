import { afterEach, describe, expect, it, vi } from "vitest";
import { isGuestToken, startGuestSession } from "./guest";

afterEach(() => vi.unstubAllGlobals());

describe("guest sessions", () => {
  it("shares an in-flight creation and allows a later session", async () => {
    const workspace = (token: string) => ({
      auth: { token },
      demo: { applicationId: 1, rawKey: "key", created: true },
    });
    let finish!: (response: Response) => void;
    const fetchMock = vi
      .fn()
      .mockImplementationOnce(
        () =>
          new Promise<Response>((resolve) => {
            finish = resolve;
          }),
      )
      .mockResolvedValueOnce(
        new Response(JSON.stringify(workspace("next")), { status: 200 }),
      );
    vi.stubGlobal("fetch", fetchMock);
    const first = startGuestSession();
    const second = startGuestSession();
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(fetchMock.mock.calls[0][0]).toBe("/api/auth/guest?setup=true");
    finish(new Response(JSON.stringify(workspace("guest")), { status: 200 }));
    await expect(first).resolves.toEqual(workspace("guest"));
    await expect(second).resolves.toEqual(workspace("guest"));
    await expect(startGuestSession()).resolves.toEqual(workspace("next"));
  });

  it("surfaces storage failures and permits retry", async () => {
    const fetchMock = vi
      .fn()
      .mockResolvedValueOnce(
        new Response(JSON.stringify({ error: "Storage unavailable" }), {
          status: 503,
        }),
      )
      .mockResolvedValueOnce(
        new Response(
          JSON.stringify({
            auth: { token: "guest" },
            demo: { applicationId: 1, rawKey: "key", created: true },
          }),
          { status: 200 },
        ),
      );
    vi.stubGlobal("fetch", fetchMock);
    await expect(startGuestSession()).rejects.toThrow("Storage unavailable");
    await expect(startGuestSession()).resolves.toMatchObject({
      auth: { token: "guest" },
    });
  });

  it("rejects incomplete workspace responses", async () => {
    vi.stubGlobal(
      "fetch",
      vi
        .fn()
        .mockResolvedValue(
          new Response(JSON.stringify({ auth: { token: "guest" } }), {
            status: 200,
          }),
        ),
    );
    await expect(startGuestSession()).rejects.toThrow(
      "complete guest workspace",
    );
  });

  it("recognizes guest claims including sessions issued before the claim existed", () => {
    const token = (payload: object) => `a.${btoa(JSON.stringify(payload))}.c`;
    expect(isGuestToken(token({ guest: true }))).toBe(true);
    expect(isGuestToken(token({ email: "guest-123@guest.invalid" }))).toBe(
      true,
    );
    expect(
      isGuestToken(token({ guest: false, email: "user@guest.invalid" })),
    ).toBe(false);
    expect(isGuestToken("invalid")).toBe(false);
  });
});
