## New
- Argus style: a third design for the whole app, next to Windows 11 and macOS (Settings, Interface style). Cards at the top with CPU, memory, disk, network and GPU over their last minute, processes in groups with their totals, a panel with the details of the app you tap, and charts that move smoothly. It is based on Argus, the open source task manager for Windows by Ray-lea.
- Accent color (Settings): choose the color of buttons, selection and details across the app from ten presets, your wallpaper (Android 12 or later) or any hue. It is adjusted to each theme so text can always be read.
- Twelve color themes besides light, dark and pure black: Midnight, Nord, Dracula, Forest, Coffee, Gruvbox, Solarized dark and light, High contrast, Paper, Lavender and Mint. Each one works in the three styles.
- Six new languages: Hindi, Indonesian, Turkish, Vietnamese, Polish and Ukrainian, 17 in all. The list shows each language in its own writing and in yours.
- New logo.
- Guide on the website, in the 17 languages: how to connect Monitor and how to use each section.
- After updating, the guide lights the new options one by one, as in the last version, with the ones of the style you use.
- Processes can be seen in four ways: by app, as a tree (each process under the one that started it), as a plain list, or as a map where each app is as big as the memory or CPU it takes.
- Network column in Processes: how fast each app is downloading and uploading right now.
- System history: a new tab with CPU, memory, GPU, network, disk, battery and temperature over the last 24 hours. Slide your finger along the chart and a small card shows the reading and the apps that were busy at that moment. It also covers the time with Monitor closed: it takes a short reading every few minutes, only when the phone is already awake, and adds what Android itself records about the processor, the network and the battery. There is no notification, nothing stays running in the background, and nothing leaves the phone.
- Rules per app (root): give an app its own priority and choose the cores it can use. Monitor applies them again each time the app opens, while Monitor is open.
- Open files (root): see the files, devices and connections a process has open.
- Basic mode: Monitor now opens without root and without Shizuku, and shows what Android lets any app see. What needs more access says so.

## Bugs found
- On phones where the temperature came from Android's thermal service, the battery's voltage and current were listed as if they were temperatures.
- When a phone had no readable processor sensor, Monitor showed the battery's or another part's temperature as if it were the processor's.

## Fixes
- One single temperature reader for the whole app: Performance, the floating monitor, the widget, the alerts and game mode now always agree.
- Sensors that are off, stuck on one value or out of range are no longer shown.
- Readings are now really one second apart: the time each reading takes is discounted.
- The current tab could be cut at the edge of the screen in the macOS style.
- In Users, the owner appeared as "null" on phones that do not give it a name.
- Two buttons of the guide to new features, the FPS test report and the widget description were not translated.
- The charts paused for an instant at each new reading. They now move without stopping.
- Taking all the apps out of efficiency mode did not give them back their normal priority.

## Improvements
- Android's own thermal status is shown in Performance (Android 10 or later), and how close the phone is to its thermal limit (Android 11 or later).
- The processor chart also shows the part used by the system (kernel).
- macOS style: tabs in a single control, and a panel at the bottom with the system, user and idle load and its chart, like Activity Monitor.
- License: Monitor Root is now under the GNU AGPL v3, the license of Argus.
