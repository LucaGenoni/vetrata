// What happened while connecting, for who has to find out why it did not work. No names, addresses or links.

const MAX_LINES = 150;
const start = Date.now();
const lines = [];

export function note(text) {
  lines.push(`${((Date.now() - start) / 1000).toFixed(1)}s ${text}`);
  if (lines.length > MAX_LINES) lines.splice(20, 1); // the beginning says how the page was opened
}

export function report() {
  return [`Vetrata, ${new Date().toISOString()}`, navigator.userAgent, `rete: ${navigator.onLine ? "sì" : "no"} ${navigator.connection?.type ?? ""}`,
    ...lines].join("\n");
}

globalThis.document?.addEventListener("visibilitychange", () => note(`pagina ${document.visibilityState === "visible" ? "sullo schermo" : "nascosta"}`));
