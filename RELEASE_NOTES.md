## New
- **Network tab.** A new tab shows, for each app, its current download and upload speed, the data it used today over Wi‑Fi and mobile data, and its open connections. On the phone it is a simple list with no sideways scrolling, sorted by speed, today's data, connections or name. Tap an app to see each connection: protocol, address and port, the service (HTTPS, DNS, QUIC…) and its state (established, connecting, listening). Long-press a connection to copy its address or search it online. Connections inside the phone are hidden unless you turn on "Show local connections".
- **Open Monitor from the floating monitor.** Double-tap the floating panel or bar to open the app. Thanks to Osval for the idea!

## Improvements
- **Full battery history.** The battery chart now also uses Android's own battery history, so it covers the whole last 24 hours instead of only the hours Monitor was open.
- **Battery thumbnail with real history.** In Performance, the small Battery chart now shows the shape of the last 24 hours, like the big chart, instead of a flat line from the last minute.
- **Less battery use.** The floating monitor no longer measures FPS when they are not shown (bar and compact styles without FPS), which was its most expensive reading. The app reads every process only in the tabs that list them (Processes, Details, Services and Users); the other tabs refresh them every few seconds.
- **Power and current without the plus sign.** In Battery, charging values are shown as plain numbers and discharging values keep the minus sign.
