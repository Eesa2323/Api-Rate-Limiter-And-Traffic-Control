import { describe, expect, it } from "vitest";
import { RequestGuard } from "./requestGuard";

describe("request guard", () => {
  it("only accepts the latest response in a lane, including after failure", async () => {
    const guard = new RequestGuard();
    let resolveOld!: (value: string) => void;
    const old = new Promise<string>((resolve) => {
      resolveOld = resolve;
    });
    const first = guard.start("telemetry");
    const second = guard.start("telemetry");
    let displayed: string | null = null;
    try {
      throw new Error("refresh failed");
    } catch {
      if (second()) displayed = null;
    }
    resolveOld("old data");
    const result = await old;
    if (first()) displayed = result;
    expect(displayed).toBeNull();
  });
  it("invalidates pending work when selection changes, even if it changes back", () => {
    const guard = new RequestGuard();
    const selection = guard.watch("selection");
    const keyRequest = guard.start("keys");
    guard.invalidate("selection");
    guard.invalidate("keys");
    guard.invalidate("selection");
    guard.invalidate("keys");
    expect(selection()).toBe(false);
    expect(keyRequest()).toBe(false);
    expect(guard.start("keys")()).toBe(true);
  });
  it("invalidates all pending requests and actions on sign-out", () => {
    const guard = new RequestGuard();
    const session = guard.snapshot();
    const request = guard.start("apps");
    guard.invalidateAll();
    expect(session()).toBe(false);
    expect(request()).toBe(false);
    expect(guard.start("apps")()).toBe(true);
  });
});
