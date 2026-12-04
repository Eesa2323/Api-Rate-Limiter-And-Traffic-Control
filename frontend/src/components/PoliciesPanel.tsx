import React, { useState } from "react";
import { api, Application, Policy } from "../api";
import { Action } from "../utils";

export function PoliciesPanel({
  selected,
  policies,
  loading,
  busy,
  app,
  action,
  token,
  refreshPolicies,
  editingPolicy,
  setEditingPolicy,
  savePolicy,
}: {
  selected: number | "";
  policies: Policy[];
  loading: boolean;
  busy: boolean;
  app: Application | undefined;
  action: Action;
  token: string;
  refreshPolicies: () => Promise<void>;
  editingPolicy: Policy | null;
  setEditingPolicy: React.Dispatch<React.SetStateAction<Policy | null>>;
  savePolicy: React.FormEventHandler<HTMLFormElement>;
}) {
  const [ip, setIp] = useState("");
  const [duration, setDuration] = useState(300);
  const [status, setStatus] = useState<{
    app: number;
    ip: string;
    blocked: boolean;
    remainingSeconds: number;
  } | null>(null);
  function manageIp(operation: "status" | "ban" | "unban") {
    if (!selected || !ip.trim()) return;
    // Capture the selection for the request; the action guard rejects stale results.
    const appId = selected;
    const address = ip.trim();
    const path = `/api/applications/${appId}/ip-ban`;
    void action(
      async (valid) => {
        if (operation === "ban") {
          const result = await api<{
            ip: string;
            blocked: boolean;
            remainingSeconds: number;
          }>(path, token, {
            method: "POST",
            body: JSON.stringify({ ip: address, durationSeconds: duration }),
          });
          if (valid()) setStatus({ app: appId, ...result });
        } else {
          const url = `${path}?${new URLSearchParams({ ip: address })}`;
          if (operation === "unban") {
            await api(url, token, { method: "DELETE" });
            if (valid())
              setStatus({
                app: appId,
                ip: address,
                blocked: false,
                remainingSeconds: 0,
              });
          } else {
            const result = await api<{
              ip: string;
              blocked: boolean;
              remainingSeconds: number;
            }>(url, token);
            if (valid()) setStatus({ app: appId, ...result });
          }
        }
      },
      operation === "ban"
        ? "IP temporarily blocked."
        : operation === "unban"
          ? "IP unblocked."
          : "IP status checked.",
    );
  }
  return (
    <div className="two-column">
      <section className="panel">
        <div className="panel-heading">
          <div>
            <div className="eyebrow">LIMIT CONFIGURATION</div>
            <h2>Policies</h2>
          </div>
          <span className="count">{policies.length}</span>
        </div>
        {!selected ? (
          <p className="empty">Select an application to see policies.</p>
        ) : loading ? (
          <p className="empty">Loading policies…</p>
        ) : !policies.length ? (
          <p className="empty">No policies for {app?.name} yet.</p>
        ) : (
          <div className="item-list">
            {policies.map((p) => (
              <article className="item" key={p.id}>
                <div className="item-symbol">≋</div>
                <div className="item-main">
                  <strong>{p.name}</strong>
                  <p>
                    {p.algorithm.replaceAll("_", " ")} · {p.requestsLimit}{" "}
                    requests / {p.windowSizeSeconds}s
                  </p>
                  <small>
                    {(p.scopeType || "API_KEY").replaceAll("_", " ")} ·{" "}
                    {p.endpointPattern || "All endpoints"}
                  </small>
                </div>
                <div className="item-actions">
                  <button className="link" onClick={() => setEditingPolicy(p)}>
                    Edit
                  </button>
                  <button
                    className="link danger"
                    disabled={busy}
                    onClick={() => {
                      if (window.confirm(`Delete policy ${p.name}?`))
                        void action(async (valid) => {
                          await api(
                            `/api/applications/${selected}/policies/${p.id}`,
                            token,
                            { method: "DELETE" },
                          );
                          if (valid()) await refreshPolicies();
                        }, "Policy deleted.");
                    }}
                  >
                    Delete
                  </button>
                </div>
              </article>
            ))}
          </div>
        )}
      </section>
      <section className="panel form-panel">
        <div className="eyebrow">POLICY EDITOR</div>
        <h2>{editingPolicy ? "Update policy" : "New policy"}</h2>
        <p className="policy-target">
          {editingPolicy ? "Editing a policy for" : "Creating a policy for"}{" "}
          <strong>{app?.name ?? "no application selected"}</strong>
        </p>
        <p className="muted">
          The playground uses these limits. Bucket policies allow bursts up to
          the limit and refill at the configured rate.
        </p>
        <form
          key={editingPolicy?.id || "new"}
          className="form-stack"
          onSubmit={savePolicy}
        >
          <label>
            Name
            <input name="name" required defaultValue={editingPolicy?.name} />
          </label>
          <label>
            Description
            <input
              name="description"
              defaultValue={editingPolicy?.description || ""}
            />
          </label>
          <label>
            Algorithm
            <select
              name="algorithm"
              defaultValue={editingPolicy?.algorithm || "TOKEN_BUCKET"}
            >
              <option value="TOKEN_BUCKET">Token bucket</option>
              <option value="SLIDING_WINDOW">Sliding window</option>
              <option value="LEAKY_BUCKET">Leaky bucket (drop excess)</option>
            </select>
          </label>
          <label>
            Apply limit per
            <select
              name="scopeType"
              defaultValue={editingPolicy?.scopeType || "API_KEY"}
            >
              <option value="API_KEY">API key</option>
              <option value="IP_ADDRESS">Client IP address</option>
              <option value="ENDPOINT">Endpoint path</option>
              <option value="GLOBAL">All application requests (shared)</option>
            </select>
          </label>
          <label>
            Endpoint filter (optional)
            <input
              name="endpointPattern"
              defaultValue={editingPolicy?.endpointPattern || ""}
              placeholder="/weather or /v1/**"
              maxLength={255}
            />
            <small>
              Leave blank for all paths; use /** at the end for a path and its
              children.
            </small>
          </label>
          <div className="form-row">
            <label>
              Requests limit
              <input
                name="requestsLimit"
                type="number"
                min="1"
                required
                defaultValue={editingPolicy?.requestsLimit || 100}
              />
            </label>
            <label>
              Window (seconds)
              <input
                name="windowSizeSeconds"
                type="number"
                min="1"
                required
                defaultValue={editingPolicy?.windowSizeSeconds || 60}
              />
            </label>
          </div>
          <label className="checkbox-label">
            <input
              name="enableThrottling"
              type="checkbox"
              defaultChecked={editingPolicy?.enableThrottling || false}
            />
            Wait briefly for capacity before rejecting
          </label>
          <label>
            Maximum throttle wait (milliseconds)
            <input
              name="throttleDelayMs"
              type="number"
              min="1"
              max="2000"
              required
              defaultValue={editingPolicy?.throttleDelayMs || 1000}
            />
            <small>
              Waits up to this limit, then returns 429 if capacity remains
              unavailable.
            </small>
          </label>
          <label className="checkbox-label">
            <input
              name="enableIpBlocking"
              type="checkbox"
              defaultChecked={editingPolicy?.enableIpBlocking || false}
            />
            Temporarily block IP after repeated violations
          </label>
          <label>
            IP ban duration (seconds)
            <input
              name="blockDurationSeconds"
              type="number"
              min="1"
              max="86400"
              required
              defaultValue={editingPolicy?.blockDurationSeconds || 300}
            />
            <small>
              Three rejected requests within this policy's window trigger an
              application-wide ban.
            </small>
          </label>
          <button className="primary" disabled={!selected || busy}>
            {editingPolicy ? "Save changes" : "Create policy"}
            {app ? ` for ${app.name}` : ""} <span>→</span>
          </button>
          {editingPolicy && (
            <button
              type="button"
              className="link"
              onClick={() => setEditingPolicy(null)}
            >
              Cancel editing
            </button>
          )}
        </form>
      </section>
      <section className="panel form-panel">
        <div className="eyebrow">TEMPORARY IP BLOCKS</div>
        <h2>Manage an IP address</h2>
        <p className="muted">
          Blocks apply to this application only. Enter the client IP; without
          trusted proxy configuration, proxy addresses may be shared.
        </p>
        <form
          className="form-stack"
          onSubmit={(event) => {
            event.preventDefault();
            manageIp("ban");
          }}
        >
          <label>
            IP address
            <input
              value={ip}
              onChange={(event) => {
                setIp(event.target.value);
                setStatus(null);
              }}
              required
              placeholder="127.0.0.1 or ::1"
            />
          </label>
          <label>
            Duration (seconds)
            <input
              type="number"
              min="1"
              max="86400"
              required
              value={duration}
              onChange={(event) => setDuration(Number(event.target.value))}
            />
          </label>
          <button className="primary" disabled={!selected || busy}>
            Block IP temporarily
          </button>
          <button
            type="button"
            className="secondary"
            disabled={!selected || busy || !ip.trim()}
            onClick={() => manageIp("status")}
          >
            Check status
          </button>
          <button
            type="button"
            className="secondary"
            disabled={!selected || busy || !ip.trim()}
            onClick={() => manageIp("unban")}
          >
            Unblock IP
          </button>
        </form>
        {status?.app === selected && (
          <p role="status">
            {status.ip}:{" "}
            {status.blocked
              ? `blocked; approximately ${status.remainingSeconds} seconds remaining at last check`
              : "not blocked"}
          </p>
        )}
      </section>
    </div>
  );
}
