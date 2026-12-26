try {
  const settings = JSON.parse(localStorage.getItem("mm-621-settings") || "{}");
  if (settings.theme === "light") document.documentElement.classList.add("light");
} catch { /* blocked storage uses the default theme */ }
