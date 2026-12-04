import { useEffect, useRef, useState } from "react";

export type GuideTab =
  "applications" | "keys" | "policies" | "telemetry" | "playground";

type Overview = {
  kind: "overview";
  title: string;
  summary: string;
  features: { name: string; text: string }[];
  steps: string[];
  example: string;
  caveat: string;
};

type Step = {
  kind: "step";
  title: string;
  goal: string;
  doThis: string[];
  expect: string;
  note?: string;
  tab: GuideTab;
  cta: string;
};

const slides: (Overview | Step)[] = [
  {
    kind: "overview",
    title: "What this app does",
    summary:
      "Throttle is an API traffic-control platform that protects services by limiting requests and showing their outcomes. Start in an isolated guest workspace with a configured example API, key and policy, or sign in to a separate account. Test requests, apply optional throttling and temporary IP bans, and forward permitted traffic to a public upstream through the gateway. Accounts and activity are saved on the server; guest workspaces expire after 24 hours.",
    steps: [
      "Create an application or use Example API for testing.",
      "If creating an application, leave Base target URL blank for the built-in test gateway, or use https://jsonplaceholder.typicode.com to test forwarding.",
      "Add or edit a rate-limit policy for that application.",
      "Generate an API key and copy its secret.",
      "Send a request or burst in the Playground.",
      "Check outcomes in Overview or Telemetry.",
      "For real traffic, send requests through the gateway to your public upstream.",
    ],
    example:
      "Example API is your own ready-to-test application with an example key and a sliding-window policy: five requests per minute, followed by a 15-second IP ban after three rejections. Alternatively, open Applications and use Create application to make your own. The built-in test gateway works without an upstream URL; the example key is prefilled in this browser tab when available. Sample telemetry is labelled separately from real activity.",
    features: [
      {
        name: "Applications",
        text: "Register an API or service to organize its policies and keys.",
      },
      {
        name: "Rate limit policies",
        text: "Choose an algorithm, limit, scope and route filter; optionally delay excess requests or temporarily ban an IP.",
      },
      {
        name: "API keys",
        text: "Create and revoke keys. Copy a new secret when it is shown.",
      },
      {
        name: "Playground",
        text: "Send single requests or bursts to test checks with an example key or a key for your own application.",
      },
      {
        name: "Gateway & forwarding",
        text: "Enforce policies on the protected echo or forward allowed requests to a public upstream.",
      },
      {
        name: "Telemetry & overview",
        text: "See real recorded outcomes and a separately labelled sample showing example events.",
      },
      {
        name: "Persistent workspaces",
        text: "Saved accounts and unexpired limits survive server restarts; guests expire after 24 hours.",
      },
    ],
    caveat:
      "Clients must use the gateway for protection. The public /api/demo/weather endpoint is an unprotected sample; /api/gateway/demo/weather is the protected echo. For a real API, configure a public upstream and use the proxy gateway.",
  },
  {
    kind: "step",
    title: "Step 1 of 7 — Choose or create an application",
    goal: "Use the ready-made Example API or create an application of your own.",
    doThis: [
      "Open Applications and select Example API, or fill in the New application form and click Create application.",
      "For your own application, enter a name and an optional description.",
      "Leave Base target URL blank to test rate limits and the built-in gateway without forwarding.",
      "To test forwarding, use https://jsonplaceholder.typicode.com as the Base target URL; /posts/1 is an example path.",
      "After creating your application, add a policy and generate an API key in the next steps.",
    ],
    expect:
      "The selected or newly created application appears in your Applications list.",
    note: "The test URL is a third-party public API. The Playground only simulates rate-limit checks; use the proxy gateway to forward requests.",
    tab: "applications",
    cta: "Go to Applications",
  },
  {
    kind: "step",
    title: "Step 2 of 7 — Explore the example application",
    goal: "Your workspace starts with its own Example API, key and policy; it is not shared with other users. The built-in test gateway base URL appears on its application card.",
    doThis: [
      "Click “Applications” in the left-hand menu.",
      "Find Example API in your list. You can edit it or use the New application form and Create application button to make your own.",
      "The built-in test gateway base URL ends in /api/gateway/demo. Add /weather and send your key in X-API-Key to test it.",
      "For real forwarding, edit the application and set a public HTTP(S) upstream target URL.",
      "Guest workspaces expire after 24 hours; their data is temporary. Accounts and guests each have separate examples.",
    ],
    expect:
      "Example API is already listed. Real analytics start empty; the separately labelled sample illustrates possible outcomes.",
    tab: "applications",
    cta: "Go to Applications",
  },
  {
    kind: "step",
    title: "Step 3 of 7 — Add a rate limit policy",
    goal: "Write the rule that decides how many requests are allowed.",
    doThis: [
      "Click “Policies” in the left-hand menu.",
      "At the top, choose your application from the dropdown.",
      "For Example API, the existing sliding-window policy permits 5 requests per 60 seconds per API key. After three rejected requests, it blocks the client IP for 15 seconds.",
      "Alternatively, choose your own application, created with Create application, and add a policy. You can also edit the example policy or add more policies.",
    ],
    expect: "The policies for your selected application appear in the list and can be edited.",
    note: "Bans apply to the entire application. You can check or unblock an IP in Policies. Without trusted proxy configuration, the client IP may be a proxy address shared by many users.",
    tab: "policies",
    cta: "Go to Policies",
  },
  {
    kind: "step",
    title: "Step 4 of 7 — Generate an API key",
    goal: "Create a credential that identifies a caller of your application.",
    doThis: [
      "Click “API keys” in the left-hand menu.",
      "Choose your application from the dropdown.",
      "Example API has a key already; its secret is prefilled in the Playground for this browser tab. For your own application, created with Create application, generate a key.",
      "To test with curl or another device, generate a new key and copy its secret immediately.",
    ],
    expect:
      "Newly generated secrets appear once above the form. You can revoke keys later.",
    note: "Example secrets are kept in this tab's session storage. If you lose one, generate a new key and revoke the old one.",
    tab: "keys",
    cta: "Go to API keys",
  },
  {
    kind: "step",
    title: "Step 5 of 7 — Test in the Playground",
    goal: "Send pretend requests and see how the limiter responds.",
    doThis: [
      "Click “Playground” in the left-hand menu.",
      "The example key is prefilled if it is still available in this tab. Alternatively, create your own application with Create application and paste a key generated for it.",
      "Choose GET and enter /weather as the endpoint.",
      "With the example policy, set Request count to 8 to try five allowed requests, two rate-limit rejections and a temporary IP block. Your own policy may produce different results.",
      "Click “Send requests”, then look at the Result panel on the right.",
    ],
    expect:
      "The Result panel shows each status, quota headers and reply. Existing traffic or active bans can change the results.",
    note: "The playground simulates the check. For an echo, send your key in X-API-Key to /api/gateway/demo/weather. To forward to your public target, send it to /api/gateway/proxy/weather instead. Only public IPv4 hostname targets are supported.",
    tab: "playground",
    cta: "Go to Playground",
  },
  {
    kind: "step",
    title: "Step 6 of 7 — Test upstream forwarding",
    goal: "Send an allowed request through the gateway to a public API.",
    doThis: [
      "In Applications, edit Example API or create your own using Create application. Set Base target URL to https://jsonplaceholder.typicode.com and save it.",
      "Create a policy and generate an API key for that application, as explained in the previous slides.",
      'Send: curl.exe -i -H "X-API-Key: YOUR_KEY" "YOUR_CONSOLE_URL/api/gateway/proxy/posts/1". Replace YOUR_CONSOLE_URL with your Vercel site URL, or http://localhost:8081 when running locally.',
      "The gateway checks the key, IP ban and policies before forwarding an allowed request to https://jsonplaceholder.typicode.com/posts/1.",
      "Check the response status and rate-limit headers, then open Telemetry and click Refresh to see the recorded checks.",
    ],
    expect:
      "Allowed requests return the upstream's status and body. Requests over the limit or from a banned IP return 429 instead of reaching the upstream.",
    note: "The playground is a simulator, not a forwarder. The proxy accepts public hostnames resolving to public IPv4 addresses, not localhost or private targets. It does not forward API keys, authorization or cookies. The built-in /api/gateway/demo/weather echo works without an upstream URL.",
    tab: "applications",
    cta: "Go to Applications",
  },
  {
    kind: "step",
    title: "Step 7 of 7 — Check telemetry",
    goal: "Look back at what the limiter recorded.",
    doThis: [
      "Click “Telemetry” (or “Overview” for a summary).",
      "Pick a time range such as the last hour.",
      "Click Refresh.",
    ],
    expect:
      "You see real totals and recent events, plus a separate sample of example outcomes. Real activity starts empty until you send requests.",
    note: "Events are recorded per policy, so a request can produce more than one event.",
    tab: "telemetry",
    cta: "Go to Telemetry",
  },
];

export function GuideModal({
  onClose,
  goTo,
}: {
  onClose: () => void;
  goTo: (tab: GuideTab) => void;
}) {
  const [index, setIndex] = useState(0);
  const modalRef = useRef<HTMLDivElement>(null);
  const slide = slides[index];
  const last = index === slides.length - 1;

  useEffect(() => {
    // Each slide starts at the top even if the previous slide was scrolled.
    modalRef.current?.scrollTo(0, 0);
  }, [index]);

  useEffect(() => {
    const previousOverflow = document.body.style.overflow;
    // Keep the page behind the guide still, then restore its original setting.
    document.body.style.overflow = "hidden";
    const onKey = (e: KeyboardEvent) => {
      if (e.key === "Escape") onClose();
    };
    window.addEventListener("keydown", onKey);
    return () => {
      document.body.style.overflow = previousOverflow;
      window.removeEventListener("keydown", onKey);
    };
  }, [onClose]);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        ref={modalRef}
        className="modal"
        role="dialog"
        aria-modal="true"
        aria-labelledby="guide-title"
        onClick={(e) => e.stopPropagation()}
      >
        <div className="modal-header">
          <div className="eyebrow">
            QUICK START · {index + 1} OF {slides.length}
          </div>
          <button type="button" className="secondary modal-close" onClick={onClose}>
            Close
          </button>
        </div>
        <h2 id="guide-title">{slide.title}</h2>

        {slide.kind === "overview" ? (
          <>
            <h3 className="modal-heading">In plain words</h3>
            <p className="modal-lead modal-summary">{slide.summary}</p>
            <h3 className="modal-heading">Get started</h3>
            <ol className="modal-list">
              {slide.steps.map((item) => (
                <li key={item}>{item}</li>
              ))}
            </ol>
            <div className="modal-flow">
              <strong>Ready to see how?</strong>
              <p>Follow the tour for step-by-step instructions.</p>
              <button className="primary" onClick={() => setIndex(index + 1)}>
                Start the tour →
              </button>
            </div>
            <h3 className="modal-heading">Your Example API</h3>
            <p className="modal-lead">{slide.example}</p>
            <h3 className="modal-heading">Features</h3>
            <dl className="modal-glossary">
              {slide.features.map((g) => (
                <div key={g.name}>
                  <dt>{g.name}</dt>
                  <dd>{g.text}</dd>
                </div>
              ))}
            </dl>
            <div className="modal-tip">{slide.caveat}</div>
          </>
        ) : (
          <>
            <div className="modal-block">
              <h3 className="modal-heading">Goal</h3>
              <p className="modal-lead">{slide.goal}</p>
            </div>
            <h3 className="modal-heading">Do this</h3>
            <ol className="modal-list">
              {slide.doThis.map((item) => (
                <li key={item}>{item}</li>
              ))}
            </ol>
            <div className="modal-expect">
              <strong>What you should see:</strong> {slide.expect}
            </div>
            {slide.note && <div className="modal-tip">{slide.note}</div>}
          </>
        )}

        <div className="modal-progress" aria-hidden="true">
          <div style={{ width: `${((index + 1) / slides.length) * 100}%` }} />
        </div>
        <div className="modal-actions">
          <button
            className="secondary"
            disabled={index === 0}
            onClick={() => setIndex(index - 1)}
          >
            ← Back
          </button>
          {slide.kind === "step" && (
            <button
              className="secondary"
              onClick={() => {
                goTo(slide.tab);
                onClose();
              }}
            >
              {slide.cta}
            </button>
          )}
          {slide.kind === "step" && (
            <button
              className="primary"
              onClick={() => (last ? onClose() : setIndex(index + 1))}
            >
              {last ? "Finish" : "Next →"}
            </button>
          )}
        </div>
      </div>
    </div>
  );
}
