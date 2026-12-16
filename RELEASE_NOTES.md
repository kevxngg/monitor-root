## Bugs found
- Turning Monitor off in Startup apps closed the app. It also stopped Monitor's background checks: widget, alerts, battery history and update checks. Reported by @Ozz_Val.
- After turning it off, the Startup apps list could still show Monitor as Enabled and say the change failed.

## Fixes
- Monitor now changes its own start-up entry without closing, also with Shizuku. Only the start with the phone is turned off; the background checks keep running.
- If you had already turned Monitor off in Startup apps, the background checks come back on their own after this update.
- Monitor's row in Startup apps now shows its real state.

## Improvements
- Choose your columns: every tab with a table lets you pick which columns to show. Hold a column title, or open More → Columns…. Reset brings back the original layout. Idea by @Ozz_Val.
- Resize columns: drag the right edge of a column title to make it wider or narrower. Each tab remembers its own widths. Idea by @Ozz_Val.
- Process colors: turn on Settings → Process colors to tint the rows in Processes and Details by kind of process (Monitor, suspended, system and native, services and background apps, regular apps). Pick a color for each kind, or none. Idea by @Ozz_Val.
