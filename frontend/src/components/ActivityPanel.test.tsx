import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { RequestGuard } from "../requestGuard";
import type { Telemetry } from "../api";
import { ActivityPanel } from "./ActivityPanel";

describe("activity examples", () => {
  it("keeps illustrative events separate from empty real telemetry", () => {
    const html = renderToStaticMarkup(
      <ActivityPanel
        tab="telemetry"
        since={3600}
        setSince={() => {}}
        guard={new RequestGuard()}
        setTelemetry={() => {}}
        loading={false}
        telemetry={[]}
        selectTab={() => {}}
      />,
    );
    expect(html).toContain("No events to display.");
    expect(html).toContain("SAMPLE · NOT LIVE");
    expect(html).toContain("not included in your recorded activity");
    expect(html).toContain("IP BLOCKED");
  });

  const render = (telemetry: Telemetry[], allowSample: boolean) =>
    renderToStaticMarkup(
      <ActivityPanel
        tab="overview"
        since={3600}
        setSince={() => {}}
        guard={new RequestGuard()}
        setTelemetry={() => {}}
        loading={false}
        telemetry={telemetry}
        selectTab={() => {}}
        allowSample={allowSample}
      />,
    );

  it("shows labelled sample data for an empty example app", () => {
    const html = render([], true);
    expect(html).toContain("SAMPLE DATA");
    expect(html).toContain("sample-row");
  });

  it("never shows sample data once real events exist or when not allowed", () => {
    const real = [
      { id: 1, status: "ALLOWED", createdAt: "2026-01-01T00:00:00Z" },
    ];
    expect(render(real, true)).not.toContain("SAMPLE DATA");
    expect(render([], false)).not.toContain("SAMPLE DATA");
  });
});
