const enc = new TextEncoder();
export async function roomKeys(secret: string) {
  if (!/^mm[\da-f]{32}$/.test(secret)) throw Error("Invalid invite");
  const hash = await crypto.subtle.digest("SHA-256", enc.encode("room:" + secret));
  const room = Array.from(new Uint8Array(hash), (x) => x.toString(16).padStart(2, "0")).join("");
  const key = await crypto.subtle.importKey(
    "raw",
    await crypto.subtle.digest("SHA-256", enc.encode("key:" + secret)),
    "AES-GCM",
    false,
    ["encrypt", "decrypt"],
  );
  return { room, key };
}
export async function seal(key: CryptoKey, context: string, payload: unknown) {
  const iv = crypto.getRandomValues(new Uint8Array(12));
  const data = await crypto.subtle.encrypt(
    { name: "AES-GCM", iv, additionalData: enc.encode(context) },
    key,
    enc.encode(JSON.stringify(payload)),
  );
  return btoa(String.fromCharCode(...iv, ...new Uint8Array(data)));
}
export async function unseal(key: CryptoKey, context: string, payload: unknown) {
  const wire = Uint8Array.from(atob(String(payload)), (c) => c.charCodeAt(0));
  return JSON.parse(
    new TextDecoder().decode(
      await crypto.subtle.decrypt(
        { name: "AES-GCM", iv: wire.slice(0, 12), additionalData: enc.encode(context) },
        key,
        wire.slice(12),
      ),
    ),
  );
}
