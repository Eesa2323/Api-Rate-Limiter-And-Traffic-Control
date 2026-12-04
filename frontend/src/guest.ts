import { api } from "./api";

export type GuestSession = {
  auth: { token: string };
  demo: { applicationId: number; rawKey: string; created: boolean };
};

let pending: Promise<GuestSession> | null = null;

export function startGuestSession(): Promise<GuestSession> {
  // Share an in-flight request so simultaneous callers create only one guest.
  if (pending) return pending;
  pending = api<GuestSession>("/api/auth/guest?setup=true", "", {
    method: "POST",
  })
    .then((response) => {
      if (
        !response?.auth?.token ||
        !response.demo?.created ||
        !response.demo.applicationId ||
        !response.demo.rawKey
      )
        throw new Error(
          "The server did not return a complete guest workspace.",
        );
      return response;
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
