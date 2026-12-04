import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { RequestGuard } from "../requestGuard";
import { ActivityPanel } from "./ActivityPanel";

describe("activity panel", () => {
  it("shows only real telemetry, with an empty state and no sample data", () => {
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
    expect(html).not.toMatch(/sample/i);
  });
});
