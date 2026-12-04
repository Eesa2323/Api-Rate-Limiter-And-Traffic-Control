import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { afterEach, describe, expect, it, vi } from "vitest";
import { ApplicationsPanel } from "./ApplicationsPanel";

afterEach(() => vi.unstubAllGlobals());

describe("application targets", () => {
  it("shows a working test gateway separately from the optional upstream", () => {
    vi.stubGlobal("window", {
      location: { origin: "https://console.example.com" },
    });
    const html = renderToStaticMarkup(
      <ApplicationsPanel
        apps={[{ id: 1, name: "Example API" }]}
        loading={false}
        busy={false}
        editingApp={null}
        setEditingApp={() => {}}
        saveApp={() => {}}
        action={async () => {}}
        token="token"
        refreshApps={async () => {}}
      />,
    );
    expect(html).toContain("Upstream target: Not configured");
    expect(html).toContain("Built-in test gateway base URL:");
    expect(html).toContain("https://console.example.com");
    expect(html).toContain("/api/gateway/demo");
    expect(html).toContain("X-API-Key");
    expect(html).toContain("https://jsonplaceholder.typicode.com");
    expect(html).toContain("leave blank");
  });
});
