# TMDB Proxy Setup

Compiling a TMDB API key directly into an Android APK exposes it to reverse engineering. WatchVault supports routing all TMDB requests through an **HTTPS proxy** that attaches your `TMDB_API_KEY` server-side.

## How the App Uses the Proxy

- `app/build.gradle.kts` injects `BuildConfig.TMDB_PROXY_BASE_URL` from the `TMDB_PROXY_BASE_URL` environment variable or Gradle property.
- `TmdbService.normalizeProxyBaseUrl()` strictly accepts **HTTPS-only** base URLs with a non-blank host and no user info, query string, or fragment, and normalizes a trailing `/`.
- When a valid proxy URL is configured:
  - Retrofit targets your proxy instead of `https://api.themoviedb.org/3/`.
  - An OkHttp interceptor strips any `api_key` query parameter before requests leave the device.
  - Debug HTTP logging redacts any `api_key=...` query values.
- If `TMDB_PROXY_BASE_URL` is blank or invalid, WatchVault falls back to direct TMDB requests using `BuildConfig.TMDB_API_KEY`.

## Passing `TMDB_PROXY_BASE_URL`

Via environment variable (CI / shell):

```bash
export TMDB_PROXY_BASE_URL="https://tmdb-proxy.yourdomain.com/3/"
./gradlew :app:assembleRelease
```

Or via Gradle property:

```bash
./gradlew :app:assembleRelease -PTMDB_PROXY_BASE_URL=https://tmdb-proxy.yourdomain.com/3/
```

In AI Studio, configure secrets via the **Secrets panel** rather than `local.properties`.

## Minimal Cloudflare Worker Example

This proxy forwards `GET` requests under `/3/*` to TMDB, injects your server-side `TMDB_API_KEY` secret, and rejects non-GET requests.

```javascript
export default {
  async fetch(request, env) {
    if (request.method !== "GET") {
      return new Response("Method Not Allowed", { status: 405 });
    }

    const incoming = new URL(request.url);
    if (!incoming.pathname.startsWith("/3/")) {
      return new Response("Not Found", { status: 404 });
    }

    const upstream = new URL(`https://api.themoviedb.org${incoming.pathname}`);
    incoming.searchParams.forEach((value, key) => {
      if (key !== "api_key") {
        upstream.searchParams.set(key, value);
      }
    });
    upstream.searchParams.set("api_key", env.TMDB_API_KEY);

    const response = await fetch(upstream.toString(), {
      method: "GET",
      headers: { Accept: "application/json" }
    });

    return new Response(response.body, {
      status: response.status,
      headers: {
        "Content-Type": response.headers.get("Content-Type") || "application/json",
        "Cache-Control": "public, max-age=300"
      }
    });
  }
};
```

Deploy with:

```bash
wrangler secret put TMDB_API_KEY
wrangler deploy
```

## Security Recommendations

- **Rate limiting**: Enforce per-IP or token-based rate limits at the edge (Cloudflare WAF or Firebase App Check) to prevent abuse of your TMDB quota.
- **Path allowlist**: Restrict proxied paths to the read-only TMDB endpoints the app needs (`/3/search/*`, `/3/tv/*`, `/3/movie/*`, `/3/discover/*`, `/3/trending/*`, `/3/collection/*`).
- **Response caching**: Cache catalog/detail responses briefly (e.g., 5–15 minutes) to lower upstream quota usage and improve latency.
- **Key rotation**: Once the proxy is live, rotate the TMDB key if an earlier client-embedded key was ever distributed.
