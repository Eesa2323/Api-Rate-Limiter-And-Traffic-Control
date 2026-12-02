/** Tracks the newest request in each lane and invalidates all work at session boundaries. */
export class RequestGuard {
  private session = 0;
  private revisions = new Map<string, number>();
  snapshot() {
    const session = this.session;
    return () => this.session === session;
  }
  watch(lane: string) {
    const session = this.session,
      revision = this.revisions.get(lane);
    return () =>
      this.session === session && this.revisions.get(lane) === revision;
  }
  start(lane: string) {
    const session = this.session;
    const revision = (this.revisions.get(lane) ?? 0) + 1;
    this.revisions.set(lane, revision);
    return () =>
      this.session === session && this.revisions.get(lane) === revision;
  }
  invalidate(lane: string) {
    this.revisions.set(lane, (this.revisions.get(lane) ?? 0) + 1);
  }
  invalidateAll() {
    this.session++;
    this.revisions.clear();
  }
}
