import React from "react";
import { renderToStaticMarkup } from "react-dom/server";
import { describe, expect, it } from "vitest";
import { GuideModal } from "./GuideModal";

describe("quick start", () => {
  it("explains the example and the complete getting-started workflow", () => {
    const html = renderToStaticMarkup(
      <GuideModal onClose={() => {}} goTo={() => {}} />,
    );
    expect(html).toContain("Get started");
    expect(html).toContain("Create an application or use Example API for testing.");
    expect(html).toContain("If creating an application, leave Base target URL blank");
    expect(html).toContain("https://jsonplaceholder.typicode.com");
    expect(html).toContain("rate-limit policy");
    expect(html).toContain("Generate an API key");
    expect(html).toContain("Playground");
    expect(html).toContain("Your Example API");
    expect(html).toContain("use Create application to make your own");
    expect(html).toContain("five requests per minute");
    const stepsEnd = html.indexOf("</ol>");
    const button = html.indexOf("Start the tour");
    expect(button).toBeGreaterThan(stepsEnd);
    expect(button).toBeLessThan(html.indexOf("Your Example API"));
    expect(html.match(/Start the tour/g)).toHaveLength(1);
  });

  it("places the close button in the header instead of the footer", () => {
    const html = renderToStaticMarkup(
      <GuideModal onClose={() => {}} goTo={() => {}} />,
    );
    expect(html.match(/>Close<\/button>/g)).toHaveLength(1);
    expect(html.indexOf(">Close</button>")).toBeLessThan(html.indexOf('id="guide-title"'));
  });
});
