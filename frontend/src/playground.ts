export type PlaygroundResponse = {
  status: number;
  headers: Record<string, string>;
  body: string;
};

export async function sendPlaygroundBurst(
  input: {
    key: string;
    method: string;
    endpoint: string;
    payload: string;
    count: number;
  },
  valid: () => boolean,
  onProgress: (responses: PlaygroundResponse[]) => void,
): Promise<void> {
  if (!Number.isInteger(input.count) || input.count < 1 || input.count > 25) {
    throw new Error("Request count must be between 1 and 25.");
  }
  const params = new URLSearchParams({
    method: input.method,
    endpoint: input.endpoint,
  });
  const responses: PlaygroundResponse[] = [];
  // Send in order so the displayed results follow the burst and stop if the view changes.
  for (let i = 0; i < input.count && valid(); i++) {
    const response = await fetch(`/api/playground/request?${params}`, {
      method: "POST",
      headers: { "X-API-Key": input.key, "Content-Type": "text/plain" },
      body: input.payload,
    });
    const body = await response.text();
    if (!valid()) return;
    const headers: Record<string, string> = {};
    for (const name of [
      "X-RateLimit-Limit",
      "X-RateLimit-Remaining",
      "X-RateLimit-Reset",
      "Retry-After",
    ]) {
      const value = response.headers.get(name);
      if (value !== null) headers[name] = value;
    }
    responses.push({ status: response.status, headers, body });
    onProgress([...responses]);
    if (!response.ok && response.status !== 429) {
      throw new Error(`Request failed (${response.status}): ${body}`);
    }
  }
}
