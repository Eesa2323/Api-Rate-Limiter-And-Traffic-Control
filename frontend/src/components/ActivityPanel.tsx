import React, { useMemo } from "react";
import { Telemetry, summarize, formatDate } from "../api";
import { sampleTelemetry } from "../sample";
import { RequestGuard } from "../requestGuard";

export function ActivityPanel({
  tab,
  since,
  setSince,
  guard,
  setTelemetry,
  loading,
  telemetry,
  selectTab,
  allowSample = false,
}: {
  tab: "overview" | "telemetry";
  since: number;
  setSince: React.Dispatch<React.SetStateAction<number>>;
  guard: RequestGuard;
  setTelemetry: React.Dispatch<React.SetStateAction<Telemetry[] | null>>;
  loading: boolean;
  telemetry: Telemetry[] | null;
  selectTab: (tab: "telemetry") => void;
  allowSample?: boolean;
}) {
  // Sample rows replace only an empty result and vanish once real events exist.
  const showSample =
    allowSample && !loading && telemetry !== null && telemetry.length === 0;
  const sample = useMemo(
    () => (showSample ? sampleTelemetry() : []),
    [showSample],
  );
  const rows = showSample ? sample : (telemetry ?? []);
  const stats = summarize(rows);
  return (
    <>
      {showSample && (
        <div className="sample-banner" role="note">
          <strong>SAMPLE DATA</strong> — example traffic for the demo API. Send
          a request through the gateway to see your own activity.
        </div>
      )}
      <div className="section-bar">
        <div>
          <span className="section-index">01</span>
          <strong>Request activity</strong>
          <span className="muted"> / recorded events</span>
        </div>
        <label className="range-label">
          TIME RANGE{" "}
          <select
            value={since}
            onChange={(e) => {
              // Prevent a response for the old range from replacing the new view.
              guard.invalidate("view");
              guard.invalidate("telemetry");
              setTelemetry(null);
              setSince(Number(e.target.value));
            }}
          >
            <option value={3600}>Last hour</option>
            <option value={86400}>Last 24 hours</option>
            <option value={604800}>Last 7 days</option>
          </select>
        </label>
      </div>
      <div className="metrics">
        <div className="metric">
          <span>RECORDED EVENTS</span>
          <strong>{loading ? "—" : stats.total}</strong>
          <small>In the selected time range</small>
        </div>
        <div className="metric">
          <span>ALLOWED</span>
          <strong>{loading ? "—" : stats.allowed}</strong>
          <small>
            <i className="tiny-dot green" /> Recorded as allowed
          </small>
        </div>
        <div className="metric">
          <span>LIMITED / IP BLOCKED</span>
          <strong>{loading ? "—" : stats.limited}</strong>
          <small>
            <i className="tiny-dot orange" /> Limited or blocked
          </small>
        </div>
        <div className="metric">
          <span>OTHER STATUSES</span>
          <strong>{loading ? "—" : stats.other}</strong>
          <small>Other recorded events</small>
        </div>
      </div>
      <section className="panel activity">
        <div className="panel-heading">
          <div>
            <div className="eyebrow">EVENT DISTRIBUTION</div>
            <h2>Traffic outcomes</h2>
          </div>
          <span className="badge neutral">
            {telemetry === null
              ? "DATA UNAVAILABLE"
              : showSample
                ? "SAMPLE DATA"
                : "LIVE DATA"}
          </span>
        </div>
        <p className="muted">
          Based on returned telemetry events, not unique requests.
        </p>
        {loading ? (
          <p className="empty">Loading activity…</p>
        ) : stats.total ? (
          <>
            <div
              className="traffic-bar"
              aria-label={`${stats.allowed} allowed, ${stats.limited} limited or blocked, ${stats.other} other`}
            >
              <span
                className="allowed-bar"
                style={{
                  width: `${(stats.allowed / stats.total) * 100}%`,
                }}
              />
              <span
                className="limited-bar"
                style={{
                  width: `${(stats.limited / stats.total) * 100}%`,
                }}
              />
              <span
                className="other-bar"
                style={{
                  width: `${(stats.other / stats.total) * 100}%`,
                }}
              />
            </div>
            <div className="legend">
              <span>
                <i className="tiny-dot green" /> Allowed {stats.allowed}
              </span>
              <span>
                <i className="tiny-dot orange" /> Limited or blocked{" "}
                {stats.limited}
              </span>
              <span>
                <i className="tiny-dot blue" /> Other {stats.other}
              </span>
            </div>
          </>
        ) : (
          <div className="empty">
            No telemetry recorded in this period. Events are logged per
            evaluated policy.
          </div>
        )}
      </section>
      <section className="panel">
        <div className="panel-heading">
          <div>
            <div className="eyebrow">LATEST ACTIVITY</div>
            <h2>Recent events</h2>
          </div>
          <span className="muted">
            {telemetry === null
              ? "Data unavailable"
              : showSample
                ? `${rows.length} sample events`
                : `${telemetry.length} events`}
          </span>
        </div>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>TIME</th>
                <th>ENDPOINT</th>
                <th>STATUS</th>
                <th>CLIENT IP</th>
              </tr>
            </thead>
            <tbody>
              {rows
                .slice(0, tab === "overview" ? 8 : 100)
                .map((row, i) => (
                  <tr
                    key={`${row.id}-${i}`}
                    className={showSample ? "sample-row" : undefined}
                  >
                    <td className="mono">{formatDate(row.createdAt)}</td>
                    <td className="mono">{row.endpoint || "—"}</td>
                    <td>
                      <span
                        className={`badge ${row.status === "ALLOWED" || row.status === "THROTTLED" ? "good" : "warn"}`}
                      >
                        {row.status?.replaceAll("_", " ")}
                      </span>
                    </td>
                    <td className="mono">{row.clientIp || "—"}</td>
                  </tr>
                ))}
            </tbody>
          </table>
        </div>
        {telemetry === null ? (
          <p className="empty">
            {loading
              ? "Loading events?"
              : "Telemetry unavailable. Refresh to try again."}
          </p>
        ) : (
          !telemetry.length &&
          !showSample && <p className="empty">No events to display.</p>
        )}
        {tab === "overview" && telemetry !== null && telemetry.length > 8 && (
          <button
            className="link bottom-link"
            onClick={() => selectTab("telemetry")}
          >
            View all events →
          </button>
        )}
      </section>
      {!showSample && (
      <section className="panel">
        <div className="panel-heading">
          <div>
            <div className="eyebrow">EXAMPLE API</div>
            <h2>Sample telemetry</h2>
          </div>
          <span className="badge neutral">SAMPLE · NOT LIVE</span>
        </div>
        <p className="muted">
          Illustrative events only. These are not stored, do not use quota, and
          are not included in your recorded activity above.
        </p>
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>ENDPOINT</th>
                <th>EXAMPLE OUTCOME</th>
                <th>WHAT HAPPENED</th>
              </tr>
            </thead>
            <tbody>
              <tr>
                <td className="mono">/weather</td>
                <td>
                  <span className="badge good">ALLOWED</span>
                </td>
                <td>Request was within the limit.</td>
              </tr>
              <tr>
                <td className="mono">/weather</td>
                <td>
                  <span className="badge warn">RATE LIMITED</span>
                </td>
                <td>Request exceeded the limit.</td>
              </tr>
              <tr>
                <td className="mono">/weather</td>
                <td>
                  <span className="badge warn">IP BLOCKED</span>
                </td>
                <td>Repeated violations triggered a temporary ban.</td>
              </tr>
            </tbody>
          </table>
        </div>
      </section>
      )}
    </>
  );
}
