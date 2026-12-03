import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { RequestGuard } from "../requestGuard";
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
});
