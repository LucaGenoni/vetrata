/** Creates an element. Strings become text nodes, never markup: names and texts come from other phones. */
export function el(tag, props = {}, ...children) {
  const node = document.createElement(tag);
  for (const [key, value] of Object.entries(props)) {
    if (value == null || value === false) continue;
    if (key.startsWith("on")) node.addEventListener(key.slice(2), value);
    else if (key === "class") node.className = value;
    else node.setAttribute(key, value === true ? "" : value);
  }
  node.append(...children.flat().filter((child) => child != null && child !== false));
  return node;
}

export function button(text, onclick, props = {}) {
  return el("button", { type: "button", onclick, ...props }, text);
}

const SVG = "http://www.w3.org/2000/svg";

export function svg(tag, props = {}, ...children) {
  const node = document.createElementNS(SVG, tag);
  for (const [key, value] of Object.entries(props)) node.setAttribute(key, value);
  node.append(...children);
  return node;
}

/** A number with its sign, also when it is positive. */
export const signed = (number) => (number > 0 ? `+${number}` : String(number).replace("-", "\u2212"));

/** Writes a text only when it changes, so that screen readers say it once. */
export function setText(node, text) {
  if (node.textContent !== text) node.textContent = text;
}

/** Shows a dialog that is thrown away when it closes. */
export function openDialog(label, ...children) {
  const dialog = el("dialog", { "aria-label": label }, ...children);
  dialog.addEventListener("close", () => dialog.remove());
  document.body.append(dialog);
  dialog.showModal();
  return dialog;
}
