# Browser checks

Build the Java 25 application first with `mvn verify`. Run from the repository root with Node.js 22, npm, Python 3 with sqlite3 and a local Chromium or Chrome installation.

~~~sh
ci/check-local-files --setup
npm ci --prefix ci/browser --ignore-scripts --no-audit --no-fund
CHROMIUM_BIN="$(command -v chromium)" npm test --prefix ci/browser
~~~

The check launches the packaged JAR on a random loopback port using a temporary SQLite database, fresh credentials and disabled polling. The model and wiki URLs point to an unused loopback address. A local HTTP server simulates X account consent, original post lookup, reconciliation and publishing. The browser never follows the external consent URL. Browser requests outside the application fail the test. The browser scenarios cover login, navigation, responsive layout, theme switching and persistence, chart detail, queue filters, manual and automatic refresh, creating a local conversation, refresh without repeated submission, and logout. Each locale runs on desktop and mobile, with and without JavaScript across the matrix. German runs at 1440 and 320 px, English at 360 and 1280 px. The wiki scenario interrupts and restores live updates while an unsaved editor has focus. It checks that a connection warning appears and clears without losing focus or input. The review scenario uses two open editor tabs, rejects a stale edit and reloads the approval result. It checks that the browser issues a GET on reload and that the simulated X provider received exactly one edited reply. Failures produce a screenshot and a server log in `target/browser`.

The browser compares translated page titles with the German and English message bundles, checks that their keys match, and visits each navigation link, the mention timeline and all chart details. It expands disclosures for layout checks and tests both palettes using rendered foreground colours against the nearest solid background. Thresholds are 4.5:1 for normal text and 3:1 for large text, field boundaries, navigation and queue icons, and chart series. This does not measure individual pixels behind gradients, native controls, every interaction state or assistive technology behavior.
