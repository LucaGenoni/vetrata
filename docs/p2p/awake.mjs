/**
 * Keeps the screen on while the page is visible, where the browser allows it.
 * Returns a function that lets the screen turn off again.
 */
export function keepAwake() {
  let lock = null;
  let wanted = true;
  async function request() {
    if (!wanted || document.visibilityState !== "visible" || !navigator.wakeLock) return;
    try {
      const granted = await navigator.wakeLock.request("screen");
      if (wanted) lock = granted;
      else await granted.release();
    } catch {} // Refused, for example with a low battery.
  }
  document.addEventListener("visibilitychange", request);
  request();
  return () => {
    wanted = false;
    document.removeEventListener("visibilitychange", request);
    lock?.release().catch(() => {});
  };
}
