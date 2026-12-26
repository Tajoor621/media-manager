// Configure Zod before module initialization so no runtime code generation is attempted.
globalThis.__zod_globalConfig = { ...globalThis.__zod_globalConfig, jitless: true };
try {
  const settings = JSON.parse(localStorage.getItem("mm-621-settings") || "{}");
  if (settings.theme === "light") document.documentElement.classList.add("light");
} catch { /* blocked storage uses the default theme */ }
