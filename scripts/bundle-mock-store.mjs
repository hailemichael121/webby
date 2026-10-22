import { mkdirSync, readFileSync, writeFileSync } from "node:fs";
import { dirname, resolve } from "node:path";

const root = resolve(import.meta.dirname, "..");
const dist = resolve(root, "examples/mock-commerce/dist");
const output = resolve(root, process.argv[2] ?? "artifacts/mock-store.html");

let html = readFileSync(resolve(dist, "index.html"), "utf8");

html = html.replace(
  /<link rel="icon"[^>]*>/,
  `<link rel="icon" href="data:image/svg+xml,${encodeURIComponent(
    readFileSync(resolve(root, "examples/mock-commerce/public/favicon.svg"), "utf8"),
  )}" />`,
);

html = html.replace(
  /<link rel="stylesheet"[^>]*href="([^"]+)"[^>]*>/,
  (_match, href) => `<style>\n${readFileSync(resolve(dist, href), "utf8")}\n</style>`,
);

html = html.replace(
  /<script type="module"[^>]*src="([^"]+)"[^>]*><\/script>/,
  (_match, src) =>
    `<script type="module">\n${readFileSync(resolve(dist, src), "utf8").replace(
      /<\/script>/gi,
      "<\\/script>",
    )}\n</script>`,
);

if (/<(?:link|script)[^>]+(?:href|src)="\.?\/assets\//.test(html)) {
  throw new Error("The store bundle still references external assets.");
}

mkdirSync(dirname(output), { recursive: true });
writeFileSync(output, html);
console.log(`Bundled ${output} (${Buffer.byteLength(html)} bytes)`);
