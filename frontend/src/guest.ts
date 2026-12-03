import { api } from "./api";

let pending: Promise<string> | null = null;

export function startGuestSession(): Promise<string> {
  // Share an in-flight request so simultaneous callers create only one guest.
  if (pending) return pending;
  pending = api<{ token: string }>("/api/auth/guest", "", { method: "POST" })
    .then((response) => {
      if (!response?.token)
        throw new Error("The server did not return a guest token.");
      return response.token;
    })
    .finally(() => {
      pending = null;
    });
  return pending;
}

export function isGuestToken(token: string): boolean {
  // This only selects the UI; the server verifies the token and its expiry.
  try {
    const payload = JSON.parse(
      atob(token.split(".")[1].replace(/-/g, "+").replace(/_/g, "/")),
    );
    return (
      payload.guest === true ||
      (payload.guest === undefined &&
        typeof payload.email === "string" &&
        payload.email.endsWith("@guest.invalid"))
    );
  } catch {
    return false;
  }
}
