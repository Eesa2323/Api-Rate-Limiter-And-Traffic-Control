import React, { useCallback, useEffect, useRef, useState } from "react";
import { api, Application, Key, Policy, Telemetry } from "../api";
import { RequestGuard } from "../requestGuard";
import { json, errorText } from "../utils";
import { ActivityPanel } from "./ActivityPanel";
import { ApplicationsPanel } from "./ApplicationsPanel";
import { GuideModal } from "./GuideModal";
import { KeysPanel } from "./KeysPanel";
import { PoliciesPanel } from "./PoliciesPanel";
import { PlaygroundPanel } from "./PlaygroundPanel";

type Tab =
  | "overview"
  | "applications"
  | "keys"
  | "policies"
  | "telemetry"
  | "playground";
const tabs: { id: Tab; label: string; icon: string }[] = [
  { id: "overview", label: "Overview", icon: "◫" },
  { id: "applications", label: "Applications", icon: "▦" },
  { id: "keys", label: "API keys", icon: "⌘" },
  { id: "policies", label: "Policies", icon: "≋" },
  { id: "telemetry", label: "Telemetry", icon: "⌁" },
  { id: "playground", label: "Playground", icon: "▷" },
];

export function Dashboard({
  token,
  onSignOut,
  demo,
  guest,
  onOpenAuth,
}: {
  token: string;
  onSignOut: () => void;
  demo: { applicationId: number; rawKey: string } | null;
  guest: boolean;
  onOpenAuth: (register: boolean) => void;
}) {
  const [tab, setTab] = useState<Tab>("overview");
  const [apps, setApps] = useState<Application[]>([]);
  const [selected, setSelected] = useState<number | "">("");
  const [keys, setKeys] = useState<Key[]>([]);
  const [policies, setPolicies] = useState<Policy[]>([]);
  const [telemetry, setTelemetry] = useState<Telemetry[] | null>(null);
  const [since, setSince] = useState(3600);
  const [error, setError] = useState("");
  const [notice, setNotice] = useState("");
  const [loading, setLoading] = useState(false);
  const [busy, setBusy] = useState(false);
  const [editingApp, setEditingApp] = useState<Application | null>(null);
  const [editingPolicy, setEditingPolicy] = useState<Policy | null>(null);
  const [result, setResult] = useState("");
  const [showGuide, setShowGuide] = useState(true);
  const guard = useRef(new RequestGuard()).current;
  const selectedRef = useRef<number | "">("");
  useEffect(() => () => guard.invalidateAll(), [guard]);
  const app = apps.find((a) => a.id === selected);
  const changeSelection = useCallback(
    (value: number | "") => {
      if (selectedRef.current === value) return;
      selectedRef.current = value;
      // Discard pending responses from the previous application.
      guard.invalidate("selection");
      guard.invalidate("keys");
      guard.invalidate("policies");
      guard.invalidate("view");
      setKeys([]);
      setPolicies([]);
      setSelected(value);
    },
    [guard],
  );
  const refreshApps = useCallback(async () => {
    const valid = guard.start("apps");
    try {
      const data = await api<Application[]>("/api/applications", token);
      if (!valid()) return;
      setApps(data);
      if (!data.some((a) => a.id === selectedRef.current))
        changeSelection(
          data.find((a) => a.id === demo?.applicationId)?.id ??
            data[0]?.id ??
            "",
        );
    } catch (err) {
      if (valid()) throw err;
    }
  }, [token, guard, changeSelection, demo]);
  const refreshTelemetry = useCallback(async () => {
    const valid = guard.start("telemetry");
    setTelemetry(null);
    try {
      const data = await api<Telemetry[]>(
        `/api/analytics/recent?sinceSeconds=${since}`,
        token,
      );
      if (valid()) setTelemetry(data);
    } catch (err) {
      if (valid()) throw err;
    }
  }, [token, since, guard]);
  const refreshKeys = useCallback(async () => {
    if (selectedRef.current !== selected) return;
    const valid = guard.start("keys");
    if (!selected) {
      setKeys([]);
      return;
    }
    try {
      const data = await api<Key[]>(
        `/api/applications/${selected}/keys`,
        token,
      );
      if (valid() && selectedRef.current === selected) setKeys(data);
    } catch (err) {
      if (valid()) throw err;
    }
  }, [token, selected, guard]);
  const refreshPolicies = useCallback(async () => {
    if (selectedRef.current !== selected) return;
    const valid = guard.start("policies");
    if (!selected) {
      setPolicies([]);
      return;
    }
    try {
      const data = await api<Policy[]>(
        `/api/applications/${selected}/policies`,
        token,
      );
      if (valid() && selectedRef.current === selected) setPolicies(data);
    } catch (err) {
      if (valid()) throw err;
    }
  }, [token, selected, guard]);
  const refresh = useCallback(async () => {
    const valid = guard.start("view");
    setLoading(true);
    setError("");
    try {
      if (tab === "applications") await refreshApps();
      else if (tab === "keys") await refreshKeys();
      else if (tab === "policies") await refreshPolicies();
      else if (tab === "overview" || tab === "telemetry")
        await refreshTelemetry();
    } catch (err) {
      if (valid()) setError(errorText(err));
    } finally {
      if (valid()) setLoading(false);
    }
  }, [tab, refreshApps, refreshKeys, refreshPolicies, refreshTelemetry, guard]);
  useEffect(() => {
    const valid = guard.snapshot();
    refreshApps().catch((e) => {
      if (valid()) setError(errorText(e));
    });
  }, [refreshApps, guard]);
  useEffect(() => {
    void refresh();
  }, [refresh]);
  async function action(
    fn: (valid: () => boolean) => Promise<void>,
    success: string,
  ) {
    // An action may finish after the user switches applications or sessions.
    const sessionValid = guard.snapshot(),
      selectionValid = guard.watch("selection"),
      appId = selectedRef.current;
    const valid = () =>
      sessionValid() && selectionValid() && selectedRef.current === appId;
    setBusy(true);
    setError("");
    setNotice("");
    try {
      await fn(valid);
      if (valid()) setNotice(success);
    } catch (err) {
      if (valid()) setError(errorText(err));
    } finally {
      if (sessionValid()) setBusy(false);
    }
  }
  function selectTab(next: Tab) {
    guard.invalidate("view");
    guard.invalidate("telemetry");
    setLoading(false);
    setTab(next);
    setError("");
    setNotice("");
    setEditingApp(null);
    setEditingPolicy(null);
  }
  const saveApp = (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = e.currentTarget,
      f = new FormData(form);
    const body = {
      name: f.get("name"),
      description: f.get("description"),
      baseTargetUrl: f.get("baseTargetUrl"),
    };
    void action(
      async (valid) => {
        await api(
          `/api/applications${editingApp ? `/${editingApp.id}` : ""}`,
          token,
          { ...json(body), method: editingApp ? "PUT" : "POST" },
        );
        if (!valid()) return;
        setEditingApp(null);
        form.reset();
        await refreshApps();
      },
      editingApp ? "Application updated." : "Application created.",
    );
  };
  const savePolicy = (e: React.FormEvent<HTMLFormElement>) => {
    e.preventDefault();
    const form = e.currentTarget,
      f = new FormData(form);
    const body = {
      name: f.get("name"),
      description: f.get("description"),
      algorithm: f.get("algorithm"),
      requestsLimit: Number(f.get("requestsLimit")),
      windowSizeSeconds: Number(f.get("windowSizeSeconds")),
      scopeType: f.get("scopeType"),
      endpointPattern: f.get("endpointPattern"),
      enableThrottling: f.get("enableThrottling") === "on",
      throttleDelayMs: Number(f.get("throttleDelayMs")),
      enableIpBlocking: f.get("enableIpBlocking") === "on",
      blockDurationSeconds: Number(f.get("blockDurationSeconds")),
    };
    void action(
      async (valid) => {
        await api(
          `/api/applications/${selected}/policies${editingPolicy ? `/${editingPolicy.id}` : ""}`,
          token,
          { ...json(body), method: editingPolicy ? "PUT" : "POST" },
        );
        if (!valid()) return;
        setEditingPolicy(null);
        form.reset();
        await refreshPolicies();
      },
      editingPolicy ? "Policy updated." : "Policy created.",
    );
  };
  const signOut = () => {
    guard.invalidateAll();
    onSignOut();
  };
  return (
    <div className="shell">
      {showGuide && (
        <GuideModal onClose={() => setShowGuide(false)} goTo={selectTab} />
      )}
      <aside className="sidebar">
        <div className="brand">
          <div className="brand-mark">▥</div>
          <div>
            throttle<span className="brand-dot">.</span>
            <small>DEVELOPER CONSOLE</small>
          </div>
        </div>
        <div className="side-label">WORKSPACE</div>
        <nav aria-label="Main navigation">
          {tabs.map((t) => (
            <button
              key={t.id}
              className={tab === t.id ? "nav active" : "nav"}
              onClick={() => selectTab(t.id)}
              aria-current={tab === t.id ? "page" : undefined}
            >
              <span className="nav-icon" aria-hidden="true">
                {t.icon}
              </span>
              {t.label}
              {tab === t.id && <span className="nav-arrow">›</span>}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="side-note">
            <span className="side-note-icon">↗</span>
            <strong>Built for control.</strong>
            <p>Observe traffic and configure limits from one workspace.</p>
          </div>
          {!guest && (
            <button className="signout" onClick={signOut}>
              ↪ &nbsp; Sign out
            </button>
          )}
        </div>
      </aside>
      <div className="main-wrap">
        <header className="topbar">
          <div>
            <span className="breadcrumb">WORKSPACE</span>
            <span className="crumb-sep">/</span>
            <strong>{tabs.find((t) => t.id === tab)?.label}</strong>
          </div>
          <span className="topbar-right">
            {guest && (
              <>
                <span className="environment">
                  GUEST · EXPIRES AFTER 24 HOURS
                </span>
                <button className="secondary" onClick={() => onOpenAuth(false)}>
                  Sign in
                </button>
                <button className="secondary" onClick={() => onOpenAuth(true)}>
                  Sign up
                </button>
              </>
            )}
            <button className="secondary" onClick={() => setShowGuide(true)}>
              ? How to use
            </button>
            <span className="environment">
              <span className="dot" /> LOCAL CONSOLE
            </span>
          </span>
        </header>
        <main className="content">
          <div className="page-head">
            <div>
              <div className="eyebrow">
                TRAFFIC MANAGEMENT <span> / </span> {tab.toUpperCase()}
              </div>
              <h1>
                {
                  {
                    overview: "Traffic at a glance",
                    applications: "Applications",
                    keys: "API keys",
                    policies: "Rate limit policies",
                    telemetry: "Request telemetry",
                    playground: "Request playground",
                  }[tab]
                }
              </h1>
              <p>
                {
                  {
                    overview: "A clear view of your API activity and controls.",
                    applications: "Organize the services you want to protect.",
                    keys: "Manage credentials for your selected application.",
                    policies: "Define how requests should be limited.",
                    telemetry: "Inspect the requests recorded by the backend.",
                    playground: "Send a request to the rate limit simulator.",
                  }[tab]
                }
              </p>
            </div>
            {tab !== "playground" && (
              <button
                className="secondary refresh"
                onClick={() => void refresh()}
                disabled={loading}
              >
                ↻ &nbsp; {loading ? "Refreshing…" : "Refresh"}
              </button>
            )}
          </div>
          {tab !== "overview" && (
            <div className="security-note">
              <strong>Deployment note.</strong> This single-server setup requires
              a persistent disk and additional security hardening before public
              deployment. <a href="#limitations">View limitations ↓</a>
            </div>
          )}
          {error && (
            <div className="alert error" role="alert">
              {error}
            </div>
          )}
          {notice && (
            <div className="alert success" role="status">
              {notice}
            </div>
          )}
          {(tab === "keys" || tab === "policies") && (
            <div className="selector">
              <label htmlFor="application-select">APPLICATION</label>
              <select
                id="application-select"
                value={selected}
                disabled={busy}
                onChange={(e) => {
                  changeSelection(e.target.value ? Number(e.target.value) : "");
                  setEditingPolicy(null);
                }}
              >
                <option value="">Select an application</option>
                {apps.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name}
                  </option>
                ))}
              </select>
              {!apps.length && (
                <button
                  className="link"
                  onClick={() => selectTab("applications")}
                >
                  Create an application →
                </button>
              )}
            </div>
          )}
          {(tab === "overview" || tab === "telemetry") && (
            <ActivityPanel
              tab={tab}
              since={since}
              setSince={setSince}
              guard={guard}
              setTelemetry={setTelemetry}
              loading={loading}
              telemetry={telemetry}
              selectTab={selectTab}
            />
          )}
          {tab === "applications" && (
            <ApplicationsPanel
              apps={apps}
              loading={loading}
              busy={busy}
              editingApp={editingApp}
              setEditingApp={setEditingApp}
              saveApp={saveApp}
              action={action}
              token={token}
              refreshApps={refreshApps}
            />
          )}
          {tab === "keys" && (
            <KeysPanel
              selected={selected}
              keys={keys}
              loading={loading}
              busy={busy}
              app={app}
              action={action}
              token={token}
              refreshKeys={refreshKeys}
            />
          )}
          {tab === "policies" && (
            <PoliciesPanel
              selected={selected}
              policies={policies}
              loading={loading}
              busy={busy}
              app={app}
              action={action}
              token={token}
              refreshPolicies={refreshPolicies}
              editingPolicy={editingPolicy}
              setEditingPolicy={setEditingPolicy}
              savePolicy={savePolicy}
            />
          )}
          {tab === "playground" && (
            <PlaygroundPanel
              busy={busy}
              result={result}
              setResult={setResult}
              action={action}
              demoKey={demo?.rawKey || ""}
            />
          )}
          {tab !== "overview" && (
            <section id="limitations" className="limitations">
              <div>
                <span className="section-index">!</span>
                <strong>Implementation notes</strong>
              </div>
              <p>
                Events are recorded per policy, not necessarily per request. The
                playground does not forward requests to the configured target; use
                the separate proxy gateway for public upstreams. Leaky bucket
                drops excess requests rather than queuing them. Authentication
                tokens are stored in browser local storage until sign-out or
                expiry. File-backed storage and enforcement are intended for a
                single backend instance. Behind a proxy, IP-based policies use the
                proxy's address unless trusted client-IP handling is configured.
              </p>
            </section>
          )}
          <footer>
            <span>
              THROTTLE <span className="brand-dot">●</span> &nbsp; TRAFFIC
              CONSOLE
            </span>
            <span>Developed by Eesa Munir</span>
          </footer>
        </main>
      </div>
    </div>
  );
}
