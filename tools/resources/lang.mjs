// The languages Neon Art is written in, and a feature's lang entries given in all of them at once: each key's words in
// every language side by side, in LANGUAGES' order, so no key is written in one and forgotten in another.

/** Each language's code, in the order an entry gives its words: English, then German. */
export const LANGUAGES = ["en_us", "de_de"];

/** Adds lang entries, each key's words given as a list in every language, through a format's output. */
export function inLanguages(out, entries) {
  for (const [key, words] of Object.entries(entries)) {
    if (!Array.isArray(words) || words.length !== LANGUAGES.length || words.some((said) => typeof said !== "string")) {
      throw new Error(`${key}: give its words in ${LANGUAGES.join(", ")}, not ${JSON.stringify(words)}`);
    }
  }
  LANGUAGES.forEach((locale, at) => out.lang(Object.fromEntries(
    Object.entries(entries).map(([key, words]) => [key, words[at]])), locale));
}
