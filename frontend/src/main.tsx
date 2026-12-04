import React, { useEffect, useRef, useState } from "react";
import { createRoot } from "react-dom/client";
import { Auth } from "./components/Auth";
import { Dashboard } from "./components/Dashboard";
import { api } from "./api";
import { isGuestToken, startGuestSession } from "./guest";
import "./style.css";

const STORAGE_KEY = "throttle.token";
const DEMO_KEY = "throttle.demo";
type Demo = { token: string; applicationId: number; rawKey: string };
const setups = new Map<string, Promise<Demo | null>>();

function setupDemo(token: string): Promise<Demo | null> {
  // Share setup work for the same session, including React's development re-renders.
  const pending = setups.get(token);
  if (pending) return pending;
  const promise = api<{
    applicationId: number | null;
    rawKey: string | null;
    created: boolean;
  }>("/api/demo/setup", token, { method: "POST" })
    .then((result) => {
      if (result.created && result.applicationId && result.rawKey) {
        const demo = {
          token,
          applicationId: result.applicationId,
          rawKey: result.rawKey,
        };
        // Do not save an old session's example key after the user has switched accounts.
        if (localStorage.getItem(STORAGE_KEY) === token)
          sessionStorage.setItem(DEMO_KEY, JSON.stringify(demo));
        return demo;
      }
      const saved = sessionStorage.getItem(DEMO_KEY);
      if (!saved) return null;
      try {
        const demo = JSON.parse(saved) as Demo;
        return demo.token === token ? demo : null;
      } catch {
        sessionStorage.removeItem(DEMO_KEY);
        return null;
      }
    })
    .finally(() => setups.delete(token));
  setups.set(token, promise);
  return promise;
}

function isExpired(token: string) {
  // This is an early UI check; the backend still validates the token.
  try {
    const payload = JSON.parse(
      atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")),
    );
    return typeof payload.exp === "number" && payload.exp * 1000 <= Date.now();
  } catch {
    return true;
  }
}

function loadToken() {
  const saved = localStorage.getItem(STORAGE_KEY) || "";
  if (saved && isExpired(saved)) {
    localStorage.removeItem(STORAGE_KEY);
    return "";
  }
  return saved;
}

function App() {
  const [token, setTokenState] = useState(loadToken);
  const [screen, setScreen] = useState<"dashboard" | "login" | "register">(
    "dashboard",
  );
  const [guestError, setGuestError] = useState("");
  const [demo, setDemo] = useState<Demo | null>(null);
  const [setupState, setSetupState] = useState<"loading" | "ready" | "error">(
    "loading",
  );
  const [setupError, setSetupError] = useState("");
  const [attempt, setAttempt] = useState(0);
  const initialGuestDemo = useRef<Demo | null>(null);
  const setToken = (value: string) => {
    initialGuestDemo.current = null;
    sessionStorage.removeItem(DEMO_KEY);
    setDemo(null);
    setSetupState("loading");
    if (value) localStorage.setItem(STORAGE_KEY, value);
    else localStorage.removeItem(STORAGE_KEY);
    setTokenState(value);
    setScreen("dashboard");
  };
  useEffect(() => {
    const expire = (event: Event) => {
      if (
        !(event instanceof CustomEvent) ||
        event.detail !== localStorage.getItem(STORAGE_KEY)
      )
        return;
      localStorage.removeItem(STORAGE_KEY);
      sessionStorage.removeItem(DEMO_KEY);
      setDemo(null);
      setSetupState("loading");
      setTokenState("");
      setScreen("dashboard");
    };
    window.addEventListener("auth-expired", expire);
    return () => window.removeEventListener("auth-expired", expire);
  }, []);
  useEffect(() => {
    if (token || screen !== "dashboard") return;
    let active = true;
    setGuestError("");
    startGuestSession()
      .then(({ auth, demo: workspace }) => {
        const value = auth.token;
        const current = localStorage.getItem(STORAGE_KEY);
        // Keep a session that was saved while the guest request was in flight.
        if (!current) localStorage.setItem(STORAGE_KEY, value);
        if (!current || current === value) {
          const example = {
            token: value,
            applicationId: workspace.applicationId,
            rawKey: workspace.rawKey,
          };
          sessionStorage.setItem(DEMO_KEY, JSON.stringify(example));
          if (active) {
            initialGuestDemo.current = example;
            setSetupState("loading");
            setTokenState(value);
          }
        }
      })
      .catch((error: unknown) => {
        if (active)
          setGuestError(
            error instanceof Error
              ? error.message
              : "Could not start a guest session.",
          );
      });
    return () => {
      active = false;
    };
  }, [token, screen, attempt]);
  useEffect(() => {
    if (!token) return;
    let active = true;
    setSetupState("loading");
    const prepared = initialGuestDemo.current;
    (prepared?.token === token ? Promise.resolve(prepared) : setupDemo(token))
      .then((value) => {
        if (active) {
          setDemo(value);
          setSetupState("ready");
        }
      })
      .catch((error: unknown) => {
        if (active) {
          setSetupError(
            error instanceof Error
              ? error.message
              : "Could not set up the example workspace.",
          );
          setSetupState("error");
        }
      });
    return () => {
      active = false;
    };
  }, [token, attempt]);
  if (screen !== "dashboard") {
    return (
      <Auth
        key={screen}
        onAuth={setToken}
        onCancel={() => {
          setTokenState(loadToken());
          setScreen("dashboard");
        }}
        initialRegister={screen === "register"}
      />
    );
  }
  return token ? (
    setupState === "ready" ? (
      <Dashboard
        key={token}
        token={token}
        onSignOut={() => setToken("")}
        demo={demo}
        guest={isGuestToken(token)}
        onOpenAuth={(register) => setScreen(register ? "register" : "login")}
      />
    ) : (
      <main className="auth-page">
        <section className="auth-card">
          <h1>Preparing your workspace</h1>
          {setupState === "error" ? (
            <>
              <div className="alert error" role="alert">
                {setupError}
              </div>
              <button
                className="primary"
                onClick={() => setAttempt((value) => value + 1)}
              >
                Retry
              </button>
              <button className="link" onClick={() => setToken("")}>
                Sign out
              </button>
            </>
          ) : (
            <>
              <div className="spinner" role="status" aria-label="Loading" />
              <p>Setting up your example application…</p>
            </>
          )}
        </section>
      </main>
    )
  ) : (
    <main className="auth-page">
      <section className="auth-card">
        <h1>Preparing your workspace</h1>
        {guestError ? (
          <>
            <div className="alert error" role="alert">
              {guestError}
            </div>
            <button
              className="primary"
              onClick={() => setAttempt((value) => value + 1)}
            >
              Retry guest access
            </button>
            <p>
              <button className="link" onClick={() => setScreen("login")}>
                Sign in
              </button>
              {" · "}
              <button className="link" onClick={() => setScreen("register")}>
                Sign up
              </button>
            </p>
          </>
        ) : (
          <>
            <div className="spinner" role="status" aria-label="Loading" />
            <p>Setting up your example application…</p>
          </>
        )}
      </section>
    </main>
  );
}

createRoot(document.getElementById("root")!).render(
  <React.StrictMode>
    <App />
  </React.StrictMode>,
);
