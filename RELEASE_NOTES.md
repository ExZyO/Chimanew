# Chimanew v2.7.2

## What's New (User-Friendly)

### Fixed Blocked DNS-over-HTTPS Breaking App Updates, Home, Extensions & Trackers
- **Automatic fallback to your phone's normal DNS when DNS-over-HTTPS is blocked or unreachable:** Previously, if you had DNS-over-HTTPS enabled (such as Cloudflare) and your Wi-Fi, ISP, or VPN reset or blocked that DNS server, every single request in the app (App Update checks, AniList, GitHub extensions, novel plugins, and artwork) stalled for 20-35 seconds and then failed completely — stopping the app from detecting new updates.
- DNS-over-HTTPS now uses a fast 5-second timeout and automatically falls back to your phone's system DNS whenever the DoH server is unreachable (with a 2-minute pause before re-checking DoH so subsequent requests load instantly instead of retrying a dead server).
- Also fixed a broken space in the Mullvad DoH address, trimmed GitHub release-check downloads so update checks finish faster, and moved startup update-job scheduling off the screen-drawing thread.

---

## Technical Details

- `DohProviders.kt`: Added `ResilientDohDns` wrapping every DoH provider with a fast-fail DoH client (`connect=4s`, `read=4s`, `call=5s`), immediate `Dns.SYSTEM` fallback on DoH failure, and a 2-minute circuit breaker after 2 consecutive DoH failures; fixed leading space in `dohMullvad()` URL.
- `ReleaseServiceImpl.kt`: Scoped GitHub release check to `/releases?per_page=10` for smaller, faster payloads.
- `MainActivity.kt`: Moved `AppUpdateJob.setupTask(context)` inside `withContext(Dispatchers.IO)` to eliminate startup main-thread StrictMode disk reads.
- `ResilientDohDnsTest.kt`: Added JUnit 5 tests verifying immediate fallback to `Dns.SYSTEM`, cooldown tripping after 2 failures, zero primary calls during cooldown, and automatic recovery after cooldown expires.
