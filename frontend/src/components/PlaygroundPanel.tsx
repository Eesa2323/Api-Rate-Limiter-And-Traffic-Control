import React from "react";
import { Action } from "../utils";
import { sendPlaygroundBurst } from "../playground";

export function PlaygroundPanel({
  busy,
  result,
  setResult,
  action,
  demoKey,
}: {
  busy: boolean;
  result: string;
  setResult: React.Dispatch<React.SetStateAction<string>>;
  action: Action;
  demoKey: string;
}) {
  return (
    <div className="two-column">
      <section className="panel form-panel">
        <div className="eyebrow">SIMULATE A REQUEST</div>
        <h2>Try the limiter</h2>
        <p className="muted">
          This checks the limiter; it does not forward a request to the target
          URL.
        </p>
        <div className="alert caution">
          {demoKey
            ? "Your example key is prefilled."
            : "Paste a key from API keys. If your example key is no longer available, generate a new one."}
        </div>
        <form
          className="form-stack"
          onSubmit={(e) => {
            e.preventDefault();
            const f = new FormData(e.currentTarget);
            setResult("");
            void action(async (valid) => {
              await sendPlaygroundBurst(
                {
                  key: String(f.get("key")),
                  method: String(f.get("method")),
                  endpoint: String(f.get("endpoint")),
                  payload: String(f.get("payload") || ""),
                  count: Number(f.get("count")),
                },
                valid,
                (responses) => setResult(JSON.stringify(responses, null, 2)),
              );
            }, "Playground request completed.");
          }}
        >
          <label>
            Raw API key
            <input
              name="key"
              type="password"
              autoComplete="off"
              required
              defaultValue={demoKey}
            />
          </label>
          <div className="form-row">
            <label>
              Method
              <select name="method">
                <option>GET</option>
                <option>POST</option>
                <option>PUT</option>
                <option>DELETE</option>
                <option>PATCH</option>
              </select>
            </label>
            <label>
              Endpoint
              <input
                name="endpoint"
                required
                defaultValue="/weather"
                placeholder="/v1/resource"
              />
            </label>
          </div>
          <label>
            Payload (optional)
            <textarea name="payload" rows={4} placeholder="Request body" />
          </label>
          <label>
            Request count (1–25, sent sequentially)
            <input
              name="count"
              type="number"
              min="1"
              max="25"
              defaultValue="1"
              required
            />
          </label>
          <button className="primary" disabled={busy}>
            Send requests <span>→</span>
          </button>
        </form>
      </section>
      <section className="panel response">
        <div className="eyebrow">SERVER RESPONSE</div>
        <h2>Result</h2>
        {result ? (
          <pre>{result}</pre>
        ) : (
          <p className="empty">
            Your response will appear here after you send a request.
          </p>
        )}
      </section>
    </div>
  );
}
