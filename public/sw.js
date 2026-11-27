/*
 * Media Manager 621 — Production Service Worker
 *
 * Capabilities:
 *  - Precaching of critical assets
 *  - Network-first for navigations & app shell, cache-first for static assets
 *  - Share Target (POST) handling
 *  - Background Sync for deferred imports / actions when offline
 *  - Periodic Background Sync skeleton for library refresh
 *  - Push notification support (permission + event handling)
 *
 * Cache version is bumped intentionally so activate() cleans old caches.
 */
const CACHE = "mm-621-v14";
const SCOPE = self.registration.scope;

const PRECACHE = [
  "./",
  "./favicon.svg",
  "./icon-180.png",
  "./icon-192.png",
  "./icon-512.png",
  "./icon-maskable-512.png",
  "./brand/logo.jpg",
  "./brand/mark.png",
  "./manifest.webmanifest",
  "./tools/file-workbench.html",
].map((p) => new URL(p, SCOPE).href);

// ---------------------------------------------------------------------------
// Install & Activate
// ---------------------------------------------------------------------------
self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE).then((cache) =>
      Promise.allSettled(PRECACHE.map((url) => cache.add(url))),
    ),
  );
  // Activate immediately so new SW takes control of open clients
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    (async () => {
      // Clean old caches
      const keys = await caches.keys();
      await Promise.all(keys.filter((k) => k !== CACHE).map((k) => caches.delete(k)));

      // Claim all open clients
      await self.clients.claim();

      // Attempt to register Periodic Background Sync (if supported)
      // Tag: "library-refresh" — useful for refreshing media metadata periodically
      if ("periodicSync" in self.registration) {
        try {
          // Note: registration of periodic sync tags is usually done from the page
          // after permission. This is a defensive / documentation placeholder.
          // Real registration should happen in the app after user consent:
          //   await registration.periodicSync.register("library-refresh", { minInterval: 24 * 60 * 60 * 1000 });
        } catch {
          /* ignore */
        }
      }
    })(),
  );
});

// ---------------------------------------------------------------------------
// Fetch strategy
// ---------------------------------------------------------------------------
self.addEventListener("fetch", (event) => {
  const req = event.request;
  const url = new URL(req.url);
  const sharePath = new URL("share-target", SCOPE).pathname;

  // --- Share Target (POST from other apps) ---------------------------------
  if (req.method === "POST" && url.pathname === sharePath) {
    event.respondWith(
      (async () => {
        try {
          const form = await req.formData();
          const files = form.getAll("files").filter((f) => f instanceof File);
          const windows = await self.clients.matchAll({
            type: "window",
            includeUncontrolled: true,
          });
          for (const client of windows) {
            client.postMessage({ type: "mm-share", files });
          }
        } catch {
          /* ignore malformed share payloads */
        }
        // Redirect back into the app after handling the share
        return Response.redirect(SCOPE, 303);
      })(),
    );
    return;
  }

  // Only handle same-origin GETs for caching
  if (req.method !== "GET") return;
  if (url.origin !== self.location.origin) return;
  if (url.pathname.includes("/api/")) return;

  const isNavigation =
    req.mode === "navigate" ||
    url.pathname.endsWith(".js") ||
    url.pathname.endsWith(".css") ||
    url.pathname.endsWith(".html") ||
    url.pathname.endsWith("sw.js");

  if (isNavigation) {
    // Network-first for app shell / navigations
    event.respondWith(
      fetch(req)
        .then((res) => {
          if (res.ok && res.type === "basic") {
            const copy = res.clone();
            caches.open(CACHE).then((c) => c.put(req, copy));
          }
          return res;
        })
        .catch(async () => {
          const cached = await caches.match(req);
          if (cached) return cached;
          // Fallback to the root for navigations when completely offline
          if (req.mode === "navigate") {
            return (await caches.match(new URL("./", SCOPE).href)) || Response.error();
          }
          return Response.error();
        }),
    );
    return;
  }

  // Cache-first for static assets (icons, images, etc.)
  event.respondWith(
    caches.match(req).then((cached) => {
      const fetched = fetch(req)
        .then((res) => {
          if (res.ok && res.type === "basic") {
            const copy = res.clone();
            caches.open(CACHE).then((c) => c.put(req, copy));
          }
          return res;
        })
        .catch(() => cached);
      return cached || fetched;
    }),
  );
});

// ---------------------------------------------------------------------------
// Background Sync — deferred actions (e.g. media imports) when network returns
// ---------------------------------------------------------------------------
self.addEventListener("sync", (event) => {
  if (event.tag === "media-import" || event.tag === "pending-upload") {
    event.waitUntil(
      (async () => {
        // Notify all open windows so the app can process the deferred queue
        const clients = await self.clients.matchAll({
          type: "window",
          includeUncontrolled: true,
        });
        for (const client of clients) {
          client.postMessage({
            type: "mm-background-sync",
            tag: event.tag,
          });
        }
        // Actual work (reading IndexedDB queue, uploading, etc.) should be
        // performed by the page in response to the message above, or you can
        // implement a self-contained handler here if preferred.
      })(),
    );
  }
});

// ---------------------------------------------------------------------------
// Periodic Background Sync — e.g. refresh library metadata
// ---------------------------------------------------------------------------
self.addEventListener("periodicsync", (event) => {
  if (event.tag === "library-refresh") {
    event.waitUntil(
      (async () => {
        const clients = await self.clients.matchAll({
          type: "window",
          includeUncontrolled: true,
        });
        for (const client of clients) {
          client.postMessage({
            type: "mm-periodic-sync",
            tag: event.tag,
          });
        }
      })(),
    );
  }
});

// ---------------------------------------------------------------------------
// Push Notifications
// ---------------------------------------------------------------------------
self.addEventListener("push", (event) => {
  // Expect JSON payload: { title, body, icon, url, ... }
  let data = { title: "Media Manager 621", body: "New activity", url: "./" };
  try {
    if (event.data) {
      data = { ...data, ...event.data.json() };
    }
  } catch {
    // fallback to text
    if (event.data) data.body = event.data.text();
  }

  const options = {
    body: data.body || "",
    icon: data.icon || "./icon-192.png",
    badge: "./icon-192.png",
    data: { url: data.url || "./" },
    vibrate: [100, 50, 100],
    actions: data.actions || [],
  };

  event.waitUntil(self.registration.showNotification(data.title, options));
});

self.addEventListener("notificationclick", (event) => {
  event.notification.close();
  const targetUrl = event.notification.data?.url || "./";

  event.waitUntil(
    (async () => {
      const allClients = await self.clients.matchAll({
        type: "window",
        includeUncontrolled: true,
      });

      // Focus an existing window if possible
      for (const client of allClients) {
        if ("focus" in client) {
          await client.focus();
          if ("navigate" in client && targetUrl) {
            try {
              await client.navigate(targetUrl);
            } catch {
              /* older browsers */
            }
          }
          return;
        }
      }

      // Otherwise open a new window
      if (self.clients.openWindow) {
        await self.clients.openWindow(new URL(targetUrl, SCOPE).href);
      }
    })(),
  );
});

// ---------------------------------------------------------------------------
// Message bridge (optional — for page → SW communication)
// ---------------------------------------------------------------------------
self.addEventListener("message", (event) => {
  if (event.data && event.data.type === "SKIP_WAITING") {
    self.skipWaiting();
  }
});
