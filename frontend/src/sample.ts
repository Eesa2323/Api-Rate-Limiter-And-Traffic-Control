import type { Telemetry } from "./api";

const PATTERN: [string, string, string][] = [
  ["/weather", "ALLOWED", "203.0.113.10"],
  ["/weather", "ALLOWED", "203.0.113.10"],
  ["/weather", "ALLOWED", "198.51.100.24"],
  ["/weather", "RATE_LIMITED", "203.0.113.10"],
  ["/weather", "ALLOWED", "198.51.100.24"],
  ["/weather", "RATE_LIMITED", "203.0.113.77"],
  ["/weather", "RATE_LIMITED", "203.0.113.77"],
  ["/weather", "IP_BLOCKED", "203.0.113.77"],
];

// Illustrative events only; ids are negative so they never collide with real rows.
export function sampleTelemetry(now = Date.now()): Telemetry[] {
  return PATTERN.map(([endpoint, status, clientIp], i) => ({
    id: -(i + 1),
    endpoint,
    httpMethod: "GET",
    status,
    clientIp,
    createdAt: new Date(now - (i + 1) * 4 * 60_000).toISOString(),
  }));
}
