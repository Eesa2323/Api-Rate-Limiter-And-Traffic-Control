export type Application = {
  id: number;
  name: string;
  description?: string;
  baseTargetUrl?: string;
  environment?: string;
  active?: boolean;
};
export type Key = {
  id: number;
  name: string;
  active: boolean;
  createdAt?: string;
  lastUsedAt?: string;
};
export type Policy = {
  id: number;
  name: string;
  description?: string;
  algorithm: string;
  requestsLimit: number;
  windowSizeSeconds: number;
  scopeType?: "API_KEY" | "IP_ADDRESS" | "ENDPOINT" | "GLOBAL";
  endpointPattern?: string | null;
  enableThrottling?: boolean;
  throttleDelayMs?: number;
  enableIpBlocking?: boolean;
  blockDurationSeconds?: number;
  active?: boolean;
};
export type Telemetry = {
  id: number;
  endpoint?: string;
  httpMethod?: string;
  status: string;
  clientIp?: string;
  createdAt: string;
  responseTimeMs?: number;
};

export class ApiError extends Error {
  constructor(
    public status: number,
    message: string,
  ) {
    super(message);
  }
}
export async function api<T>(
  path: string,
  token = "",
  options: RequestInit = {},
): Promise<T> {
  const headers = new Headers(options.headers);
  if (token) headers.set("Authorization", `Bearer ${token}`);
  if (options.body && !headers.has("Content-Type"))
    headers.set("Content-Type", "application/json");
  let response: Response;
  try {
    response = await fetch(path, { ...options, headers });
  } catch {
    throw new Error(
      "Cannot reach the backend. Check that it is running and the proxy address is correct.",
    );
  }
  const text = await response.text();
  let data: unknown = null;
  if (text) {
    try {
      data = JSON.parse(text);
    } catch {
      data = text;
    }
  }
  if (!response.ok) {
    // Include the token so an old request cannot expire a newer session.
    if (response.status === 401 && token)
      window.dispatchEvent(new CustomEvent("auth-expired", { detail: token }));
    const body =
      data && typeof data === "object" ? (data as Record<string, unknown>) : {};
    throw new ApiError(
      response.status,
      String(
        body.message ||
          body.error ||
          (typeof data === "string" && data.length < 200 ? data : "") ||
          `Request failed (${response.status}).`,
      ),
    );
  }
  return data as T;
}
export function summarize(rows: Telemetry[]) {
  const allowed = rows.filter(
    (row) => row.status === "ALLOWED" || row.status === "THROTTLED",
  ).length;
  const limited = rows.filter(
    (row) => row.status === "RATE_LIMITED" || row.status === "IP_BLOCKED",
  ).length;
  return {
    total: rows.length,
    allowed,
    limited,
    other: rows.length - allowed - limited,
  };
}
export function formatDate(value?: string | null) {
  if (!value) return "—";
  const date = new Date(value);
  return Number.isNaN(date.getTime()) ? value : date.toLocaleString();
}
