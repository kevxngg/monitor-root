## Fixes
- **Lists jumping when sorted by a live column.** In Processes and Details, sorting by CPU, memory or disk (for example Disk, largest first) made the list jump every second: rows with the same value (such as 0.0 MB/s) swapped places on every refresh, and the list scrolled after them. Now rows with the same value keep a fixed order (by name), values are compared as they are shown, and the list stays where you scrolled it. Reported by @user947551, thank you!
- **Cut-off kernel thread names.** In Details, kernel threads showed only part of their name (for example "1:3-events]" instead of "[kworker/1:3-events]"). They now show their whole name.

## Thanks
From now on, the release notes will credit the people who report bugs and problems. Thank you for helping make Monitor better!
