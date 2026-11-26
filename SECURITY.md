# Security

## Target website review (wolfin.app/tv) — 26 Nov 2026

| Check | Result |
|---|---|
| Direct fetch from the build environment | Not possible — the build sandbox's network allowlist blocks the host, so no headers, certificate or page content could be inspected from here. This is a limit of the build environment, not a finding about the site. |
| Public information | The site's own GitHub profile (`wolfinApp`) lists "QI TV Online — films, series and live channels" at `wolfin.app/tv`, alongside unrelated services (flight API, IQ exchange rates, MetaTrader systems). The operator states they stay anonymous. |
| Content licensing | **Not verified.** No licensing statement for the channels/films was found. |
| ESET URL block | Reported by the owner; **could not be reproduced** here. Common causes for such blocks are a "potentially unwanted / unlicensed streaming" category, aggressive ad networks, or past malicious redirects. A clean VirusTotal result is not proof of safety, especially when scanners receive HTTP 403 (they never saw the real page). |

**Decision:** because the site could not be verified, the app starts in **safe demonstration mode**: the website is not loaded until the user reads a safety notice explaining the above and explicitly accepts it. The app never bypasses antivirus, server restrictions or DRM.

## Hardening in the app

- HTTPS only (`network_security_config`: no cleartext, system CAs only — user-installed CAs not trusted).
- SSL errors always cancel the load and show a native error; they are never ignored.
- Google Safe Browsing enabled; hits return to safety.
- No file/content access, no mixed content, no JavaScript bridges, no pop-up windows, downloads blocked.
- Only `INTERNET` and `ACCESS_NETWORK_STATE` permissions. Camera/mic/location requests from the page are denied.
- First-party cookies only. Sessions/cookies excluded from backup and device transfer.
- Links leaving the site open in the system browser only after confirmation; `file:`, `content:`, `intent:`, `javascript:` are blocked.
- WebView remote debugging disabled in release builds. R8 minification on.
- The user agent and request headers are not altered.

## Release signing

No key, keystore or password is stored in this repository (`*.jks`, `*.keystore`, `signing/` are git-ignored).
CI reads the key from these GitHub Actions secrets when they exist:

`QITV_KEYSTORE_BASE64`, `QITV_KEYSTORE_PASSWORD`, `QITV_KEY_ALIAS`, `QITV_KEY_PASSWORD`

If they are absent, CI signs with a temporary key generated on the build machine. Such builds install fine,
but a later build signed with a different key cannot update them in place (uninstall first).

## Reporting

Contact IBRA PROGRAM on Telegram: https://t.me/ibraprogram
