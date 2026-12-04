import React from "react";
import { api, Application } from "../api";
import { Action } from "../utils";

export function ApplicationsPanel({
  apps,
  loading,
  busy,
  editingApp,
  setEditingApp,
  saveApp,
  action,
  token,
  refreshApps,
}: {
  apps: Application[];
  loading: boolean;
  busy: boolean;
  editingApp: Application | null;
  setEditingApp: React.Dispatch<React.SetStateAction<Application | null>>;
  saveApp: React.FormEventHandler<HTMLFormElement>;
  action: Action;
  token: string;
  refreshApps: () => Promise<void>;
}) {
  return (
    <div className="two-column">
      <section className="panel">
        <div className="panel-heading">
          <div>
            <div className="eyebrow">YOUR WORKSPACE</div>
            <h2>Applications</h2>
          </div>
          <span className="count">{apps.length}</span>
        </div>
        {loading ? (
          <p className="empty">Loading applications…</p>
        ) : !apps.length ? (
          <p className="empty">
            No applications yet. Create one to get started.
          </p>
        ) : (
          <div className="item-list">
            {apps.map((a) => (
              <article className="item" key={a.id}>
                <div className="item-symbol">▦</div>
                <div className="item-main">
                  <strong>{a.name}</strong>
                  <p>{a.description || "No description"}</p>
                  <small className="mono">
                    Upstream target: {a.baseTargetUrl || "Not configured"}
                  </small>
                  <small className="mono">
                    Built-in test gateway base URL: {window.location.origin}
                    /api/gateway/demo
                  </small>
                </div>
                <div className="item-actions">
                  <button className="link" onClick={() => setEditingApp(a)}>
                    Edit
                  </button>
                  <button
                    className="link danger"
                    disabled={busy}
                    onClick={() => {
                      if (window.confirm(`Delete application ${a.name}?`))
                        void action(async (valid) => {
                          await api(`/api/applications/${a.id}`, token, {
                            method: "DELETE",
                          });
                          if (valid()) await refreshApps();
                        }, "Application deleted.");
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
        <div className="eyebrow">
          {editingApp ? "EDIT APPLICATION" : "GET STARTED"}
        </div>
        <h2>{editingApp ? "Update application" : "New application"}</h2>
        <p className="muted">
          Add a service to organize its keys and policies.
        </p>
        <p className="muted">
          The built-in test gateway works without an upstream target. Send an
          application key in X-API-Key and add a path such as /weather.
        </p>
        <form
          key={editingApp?.id || "new"}
          className="form-stack"
          onSubmit={saveApp}
        >
          <label>
            Name
            <input
              name="name"
              required
              defaultValue={editingApp?.name}
              placeholder="e.g. Payments API"
            />
          </label>
          <label>
            Description
            <input
              name="description"
              defaultValue={editingApp?.description || ""}
              placeholder="What does this service do?"
            />
          </label>
          <label>
            Base target URL
            <input
              name="baseTargetUrl"
              type="url"
              defaultValue={editingApp?.baseTargetUrl || ""}
              placeholder="https://api.example.com"
            />
            <small>
              Optional: leave blank for the built-in test gateway, or use
              https://jsonplaceholder.typicode.com to test forwarding (for
              example, /posts/1). Forwarding requires a public HTTP(S) hostname
              resolving to a public IPv4 address; localhost and private targets
              are blocked.
            </small>
          </label>
          <button className="primary" disabled={busy}>
            {editingApp ? "Save changes" : "Create application"} <span>→</span>
          </button>
          {editingApp && (
            <button
              type="button"
              className="link"
              onClick={() => setEditingApp(null)}
            >
              Cancel editing
            </button>
          )}
        </form>
      </section>
    </div>
  );
}
