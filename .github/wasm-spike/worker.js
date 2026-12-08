// The Web Image loader finds its .wasm next to "the current file", which in a worker is the worker's own URL unless a
// __filename global names it, so this points it at profiler.js before loading.
self.__filename = new URL("profiler.js", self.location).href;
importScripts("profiler.js");

const ready = new Promise((resolve, reject) => {
  const started = Date.now();
  (function poll() {
    if (typeof self.rcProfile === "function") return resolve(Date.now() - started);
    if (Date.now() - started > 60000) return reject(new Error("rcProfile was not exported"));
    setTimeout(poll, 20);
  })();
});

self.onmessage = async (event) => {
  try {
    const startup = await ready;
    const files = {};
    for (const [path, b64] of Object.entries(event.data.files)) files[path] = atob(b64);
    const started = performance.now();
    const r = self.rcProfile({ files, args: event.data.args });
    self.postMessage({ code: r.code, stdout: r.stdout, stderr: r.stderr, ms: Math.round(performance.now() - started), startup });
  } catch (e) {
    self.postMessage({ code: -1, stdout: "", stderr: String(e && e.stack || e), ms: 0 });
  }
};
