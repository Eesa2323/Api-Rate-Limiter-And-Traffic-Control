import { useState } from "react";
import { api, Application, Key, formatDate } from "../api";
import { Action, json } from "../utils";

export function KeysPanel({
  selected,
  keys,
  loading,
  busy,
  app,
  action,
  token,
  refreshKeys,
}: {
  selected: number | "";
  keys: Key[];
  loading: boolean;
  busy: boolean;
  app: Application | undefined;
  action: Action;
  token: string;
  refreshKeys: () => Promise<void>;
}) {
  // Associate the one-time secret with its application so it is not shown for another selection.
  const [createdKey, setCreatedKey] = useState<{ value: string; appId: number } | null>(null);
  return (
    <div className="two-column">
      <section className="panel">
        <div className="panel-heading">
          <div>
            <div className="eyebrow">CREDENTIALS</div>
            <h2>Active keys</h2>
          </div>
          <span className="count">{keys.length}</span>
        </div>
        {!selected ? (
          <p className="empty">Select an application to see its keys.</p>
        ) : loading ? (
          <p className="empty">Loading keys…</p>
        ) : !keys.length ? (
          <p className="empty">No active keys for {app?.name}.</p>
        ) : (
          <div className="item-list">
            {keys.map((k) => (
              <article className="item" key={k.id}>
                <div className="item-symbol">⌘</div>
                <div className="item-main">
                  <strong>{k.name}</strong>
                  <p>Created {formatDate(k.createdAt)}</p>
                  <small>Last used {formatDate(k.lastUsedAt)}</small>
                </div>
                <span className="badge good">ACTIVE</span>
                <button
                  className="link danger"
                  disabled={busy}
                  onClick={() => {
                    if (window.confirm(`Revoke key ${k.name}?`))
                      void action(async (valid) => {
                        await api(
                          `/api/applications/${selected}/keys/${k.id}`,
                          token,
                          { method: "DELETE" },
                        );
                        if (valid()) await refreshKeys();
                      }, "Key revoked.");
                  }}
                >
                  Revoke
                </button>
              </article>
            ))}
          </div>
        )}
      </section>
      <section className="panel form-panel">
        <div className="eyebrow">NEW CREDENTIAL</div>
        <h2>Generate a key</h2>
        <div className="alert caution">
          Copy the key immediately after creation. Its secret is shown only once.
        </div>
        {createdKey && createdKey.appId === selected && (
          <label>
            New API key — copy and store it securely
            <input readOnly value={createdKey.value} onFocus={(e) => e.currentTarget.select()} />
          </label>
        )}
        <form
          className="form-stack"
          onSubmit={(e) => {
            e.preventDefault();
            const form = e.currentTarget,
              f = new FormData(form);
            void action(async (valid) => {
              const generated = await api<{ rawKey: string }>(
                `/api/applications/${selected}/keys`,
                token,
                json({ name: f.get("name") }),
              );
              if (!valid()) return;
              if (!generated.rawKey) throw new Error("The server did not return the new key.");
              setCreatedKey({ value: generated.rawKey, appId: Number(selected) });
              form.reset();
              await refreshKeys();
            }, "Key created. Copy the secret now; it will not be shown again.");
          }}
        >
          <label>
            Key name
            <input name="name" required placeholder="e.g. Production service" />
          </label>
          <button className="primary" disabled={!selected || busy}>
            Generate key record <span>→</span>
          </button>
        </form>
      </section>
    </div>
  );
}
