export const json = (body: object): RequestInit => ({
  method: "POST",
  body: JSON.stringify(body),
});
export const errorText = (error: unknown) =>
  error instanceof Error ? error.message : "Something went wrong.";
export type Action = (
  fn: (valid: () => boolean) => Promise<void>,
  success: string,
) => Promise<void>;
