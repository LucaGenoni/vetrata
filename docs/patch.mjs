/* After a move almost everything on the table is as before: only what changed goes to the players. */

const isTree = (value) => typeof value === "object" && value !== null;
const keysOf = (tree) => Object.keys(tree).join("\n");

/**
 * @returns undefined if nothing changed, [value] for a value to put in place of the old one, otherwise an object with
 * the changes of each key.
 */
export function diff(before, after) {
  if (before === after) return undefined;
  if (!isTree(before) || !isTree(after) || Array.isArray(before) !== Array.isArray(after) || keysOf(before) !== keysOf(after)) return [after];
  const changes = {};
  for (const key of Object.keys(after)) {
    const change = diff(before[key], after[key]);
    if (change !== undefined) changes[key] = change;
  }
  return Object.keys(changes).length ? changes : undefined;
}

/** @returns a new value: the old one stays as it was. The keys keep their order, so the text is the same too. */
export function patch(before, changes) {
  if (changes === undefined) return before;
  if (Array.isArray(changes)) return changes[0];
  const after = Array.isArray(before) ? [...before] : { ...before };
  for (const [key, change] of Object.entries(changes)) {
    if (!Object.hasOwn(after, key)) throw new Error("These changes are of another view");
    after[key] = patch(after[key], change);
  }
  return after;
}

/** The views for one player on one connection, that loses nothing: a new connection begins again from a whole view. */
export function viewSender(send, knowsPatches) {
  let last = null;
  return (view) => {
    if (last === null || !knowsPatches) send({ t: "view", view });
    else send({ t: "patch", changes: diff(last, view) });
    last = view;
  };
}

/** The other side of viewSender. @returns a function that takes a message and gives the whole view. */
export function viewReceiver() {
  let last = null;
  return ({ view, changes }) => {
    if (!view && last === null) throw new Error("Changes without a view");
    return (last = view ?? patch(last, changes));
  };
}
