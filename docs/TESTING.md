# Test report — v1.0.0

Only what was actually run is marked as passed.

| Area | Status | How |
|---|---|---|
| Device-profile detection (mobile/tablet/TV/car/desktop, manual override) | ✅ 12 unit tests passed | JUnit, run locally before the first push |
| URL policy (in-app vs external vs blocked; look-alike hosts; file/intent/javascript schemes) | ✅ 14 unit tests passed | JUnit |
| HTTP/network error mapping, video fit maths | ✅ 13 unit tests passed | JUnit |
| Compilation, R8 release build, APK/AAB packaging | ✅ Passed (GitHub Actions run 45860249870): 4 APKs of 1.8 MB + AAB | CI |
| Android Lint | ✅ 0 errors, 11 warnings (newer library versions available, overdraw, density folders) | CI |
| Unit tests on CI | ✅ Passed | CI |
| Installation, startup, website connectivity, WebView compatibility | ❌ Not tested yet — no device or emulator was available to the build environment | Manual |
| Mobile / tablet / TV / car layouts, rotation, resizing | ❌ Not tested yet | Manual |
| Remote control, mouse, keyboard, rotary input | ❌ Not tested yet | Manual |
| Fullscreen video, fit modes | ❌ Not tested yet | Manual |
| Offline / error screens, session persistence | ❌ Not tested yet | Manual |
| Memory use, stability on low-end TV boxes | ❌ Not tested yet | Manual |

## Known limitations
- Whether the website itself supports D-pad navigation could not be checked (the site was unreachable from the build environment). WebView offers basic spatial navigation; if a page element can't be reached with the remote, use touch/mouse or the control rail.
- Video fit modes act on the fullscreen surface; "Zoom to fill" assumes 16:9 content and crops evenly. The site's own player decides letterboxing.
- Parked-only video on car displays is a confirmation prompt; generic aftermarket head units don't expose vehicle speed. On Android Automotive the system's own driving restrictions apply.
- Audio focus is handled by the WebView media engine itself; the app doesn't request focus separately (doing so would pause the site's player).

## Manual checklist for a device
1. Install the universal APK; accept the safety notice.
2. Play a channel, go fullscreen, rotate, press Back.
3. Turn Wi-Fi off → "No internet" screen → turn on → reloads automatically.
4. Settings: switch language, profile (TV), scale 150 %, Zoom to fill.
5. On TV: navigate with the remote; long-press Back opens the menu.
