import { createHash } from "node:crypto";

export function securePage(html, companions = "") {
  const origins = companions.split(",").filter(Boolean).map(value => {
    const url = new URL(value);
    if(url.origin !== value || url.protocol !== "https:" || value.includes("*"))
      throw Error("Specify exact HTTPS companion origins");
    return url.origin;
  });
  const hashes = new Set();
  for(const match of html.matchAll(/<script\b[^>]*>([\s\S]*?)<\/script>/gi)) {
    if(match[1]) hashes.add("'sha256-"+createHash("sha256").update(match[1].replaceAll("\0","\uFFFD").replace(/\r\n?/g,"\n")).digest("base64")+"'");
  }
  const policy = [
    "default-src 'self'", "base-uri 'self'", "object-src 'none'",
    "script-src 'self' 'wasm-unsafe-eval' "+[...hashes].join(" "),
    "style-src 'self' 'unsafe-inline'", "img-src 'self' blob: data:", "media-src 'self' blob:",
    "worker-src 'self' blob:", "frame-src 'self' blob:",
    "connect-src 'self' blob: https://api.github.com http://127.0.0.1:8792 "+origins.join(" ")
  ].join("; ");
  return html.replace("<head>",'<head><meta http-equiv="Content-Security-Policy" content="'+policy+'">');
}
