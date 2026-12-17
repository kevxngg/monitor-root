## Bugs found
- Some apps turned off in Startup apps turned themselves back on after a while or after a restart. Reported by @Ozz_Val.

## Fixes
- Startup apps keeps them off: Monitor checks when the phone starts and every few minutes, and turns off again any app that turned itself back on. Each app shows how many times it did. You can switch this off in More → Keep turned off. Needs root.
- Apps you had already turned off before this update are kept off too.
- For apps that keep coming back, the new Hibernate option (hold an app or tap ⋮) stops the app and keeps it closed until you open it yourself. Needs root and Android 12 or newer.

## Improvements
- Startup apps is now a simple list: one switch per app, with its state and publisher. Idea by @Ozz_Val.
- New Battery tab: overall battery use since the last full charge and how much each app used, split into on screen, background and CPU, plus the main parts of the phone (screen, CPU, mobile network, Wi‑Fi…). Hold an app to stop it or open its info. Needs root or Shizuku. Idea by @Ozz_Val.
- Compact floating monitor: the battery is now a main item, with its level and a bar, like the other main items. It turns orange when the battery is low and red when it is almost empty, whatever color you chose for the monitor. Idea by @Ozz_Val.
