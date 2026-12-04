import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { Dashboard } from "./Dashboard";

describe("dashboard overview", () => {
  it("shows the developer credit without deployment notes", () => {
    const html = renderToStaticMarkup(
      <Dashboard
        token="test"
        onSignOut={() => {}}
        demo={null}
        guest={true}
        onOpenAuth={() => {}}
      />,
    );
    expect(html).toContain("Developed by Eesa Munir");
    expect(html).not.toContain("Deployment note.");
    expect(html).not.toContain("Implementation notes");
    expect(html).not.toContain('class="security-note"');
  });
});
