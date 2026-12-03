import React, { useState } from "react";
import { api } from "../api";
import { json, errorText } from "../utils";

export function Auth({
  onAuth,
  onCancel,
  initialRegister = false,
}: {
  onAuth: (token: string) => void;
  onCancel: () => void;
  initialRegister?: boolean;
}) {
  const [register, setRegister] = useState(initialRegister);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  async function submit(e: React.FormEvent<HTMLFormElement>) {
    e.preventDefault();
    const f = new FormData(e.currentTarget);
    setError("");
    setBusy(true);
    try {
      const result = await api<{ token: string }>(
        `/api/auth/${register ? "register" : "login"}`,
        "",
        json({ email: f.get("email"), password: f.get("password") }),
      );
      if (!result?.token) throw new Error("The server did not return a token.");
      onAuth(result.token);
    } catch (err) {
      setError(errorText(err));
    } finally {
      setBusy(false);
    }
  }
  return (
    <main className="auth-page">
      <div className="auth-brand">
        <div className="brand-mark">▥</div>
        <span>
          throttle<span className="brand-dot">.</span>
        </span>
      </div>
      <section className="auth-card">
        <div className="eyebrow">TRAFFIC CONTROL / CONSOLE</div>
        <h1>{register ? "Create your account" : "Welcome back"}</h1>
        <p>
          {register
            ? "Start managing your API traffic."
            : "Sign in to your developer workspace."}
        </p>
        {error && (
          <div className="alert error" role="alert">
            {error}
          </div>
        )}
        <form onSubmit={submit} className="form-stack">
          <label>
            Email address
            <input
              name="email"
              type="email"
              autoComplete="email"
              required
              placeholder="you@company.com"
            />
          </label>
          <label>
            Password
            <input
              name="password"
              type="password"
              autoComplete={register ? "new-password" : "current-password"}
              minLength={6}
              required
              placeholder="At least 6 characters"
            />
          </label>
          <button className="primary" disabled={busy}>
            {busy ? "Please wait…" : register ? "Create account" : "Sign in"}{" "}
            <span>→</span>
          </button>
        </form>
        <button
          type="button"
          className="secondary"
          disabled={busy}
          onClick={onCancel}
        >
          Back to guest workspace
        </button>
        <p>
          Signing in opens a separate workspace; guest data is not transferred.
        </p>
        <p className="auth-switch">
          {register ? "Already have an account?" : "New to Throttle?"}{" "}
          <button
            className="link"
            onClick={() => {
              setRegister(!register);
              setError("");
            }}
          >
            {register ? "Sign in" : "Create account"}
          </button>
        </p>
      </section>
      <p className="auth-foot">
        A developer console for your rate limiter <span> / </span> LOCAL
        ENVIRONMENT
      </p>
    </main>
  );
}
