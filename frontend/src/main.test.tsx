import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { afterEach, describe, expect, it, vi } from "vitest";

const root = vi.hoisted(() => ({ render: vi.fn() }));
vi.mock("react-dom/client", () => ({ createRoot: () => root }));

afterEach(() => {
  vi.unstubAllGlobals();
  vi.resetModules();
  root.render.mockReset();
});

describe("workspace startup", () => {
  it.each([
    ["a new guest", ""],
    ["a saved session", `a.${btoa(JSON.stringify({ exp: 4102444800 }))}.c`],
  ])("shows only the preparation screen for %s", async (_label, token) => {
    vi.stubGlobal("document", { getElementById: () => ({}) });
    vi.stubGlobal("localStorage", {
      getItem: () => token,
      removeItem: vi.fn(),
    });

    await import("./main");
    const html = renderToStaticMarkup(root.render.mock.calls[0][0]);

    expect(html).toContain("Preparing your workspace");
    expect(html).toContain("Setting up your example application");
    expect(html).not.toContain("Sign in");
    expect(html).not.toContain("Sign up");
    expect(html).not.toContain("Continue as guest");
  });
});
