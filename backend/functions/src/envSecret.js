/**
 * A key from the environment, trimmed.
 *
 * Secret Manager keeps a value byte for byte, and a value set with `echo` (or pasted with a
 * line break) keeps its trailing newline. Sent as is, that newline made the chart provider
 * reject our client secret (401) and is not a valid HTTP header in a Bearer token. Keys never
 * contain whitespace, so it is always safe to trim.
 */
function envSecret(name) {
  const value = process.env[name];
  return typeof value === 'string' ? value.trim() : value;
}

module.exports = { envSecret };
