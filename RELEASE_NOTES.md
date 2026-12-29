## Thanks
- This version comes from the report by @axonasif, who noticed that Monitor lifted its own battery restrictions without asking, and that updates could block the app. Thank you!

## Fixes
- Monitor no longer gives itself unrestricted battery use when it opens. It is now a switch in Settings, under Alerts, and turning it off puts Android's normal restrictions back. If it was already on, it stays on until you turn it off. Reported by @axonasif.
- With "Check for updates on launch" turned off, Monitor no longer contacts GitHub by itself. Reported by @axonasif.
- An update marked as important no longer blocks the app, with or without internet: it is a notice you can close. Reported by @axonasif.
- The permission to show notifications is now asked with Android's own dialog instead of being granted with root. Found while reviewing the report by @axonasif.
- The storage shown is now the one that holds your data, not simply the busiest one.

## Improvements
- Performance names more of the phone's hardware, when the phone gives it: type of memory (LPDDR4X, LPDDR5…), version of the storage (UFS 3.1, eMMC 5.1…), Wi-Fi chip and its driver, and modem with its version.
- Mobile data shows the carrier as its title instead of a long list of interfaces.
- Newer processor cores are shown by their name.
- Long values in Performance take two lines instead of being cut.
