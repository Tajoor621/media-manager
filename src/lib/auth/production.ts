export function requireProductionAuth(env: Record<string,string|undefined>) {
  if (env.NODE_ENV !== "production" || env.GITHUB_PAGES === "1") return;
  for (const name of ["GROK_AUTH_CLIENT_SECRET","GROK_AUTH_CLIENT_ID","BETTER_AUTH_SECRET","BETTER_AUTH_URL"]) {
    if (!env[name]?.trim()) throw new Error("Missing required auth setting " + name);
  }
}
