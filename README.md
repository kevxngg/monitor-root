<div align="center">

<img src="docs/img/logo.svg" width="112" alt="Monitor Root logo">

# Monitor Root

**The task manager for Android.**<br>
See what your phone is doing, second by second, and take control of it.

[![Latest version](https://img.shields.io/github/v/release/kevxngg/monitor-root?display_name=release&label=version&color=4C9DFF)](https://github.com/kevxngg/monitor-root/releases/latest)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-2A2F37)](#requirements)
[![License: AGPL v3](https://img.shields.io/badge/license-AGPL_v3-2A2F37)](LICENSE)

**[Download the APK](https://github.com/kevxngg/monitor-root/releases/latest/download/MonitorRoot.apk)** · [Website](https://kevxngg.github.io/monitor-root/) · [All versions](https://github.com/kevxngg/monitor-root/releases) · [Report a problem](https://github.com/kevxngg/monitor-root/issues/new)

<img src="docs/img/screens/argus-processes.jpg" width="24%" alt="Processes in the Argus style"> <img src="docs/img/screens/argus-map.jpg" width="24%" alt="Map of what each app takes up"> <img src="docs/img/screens/argus-memory.jpg" width="24%" alt="Memory chart"> <img src="docs/img/screens/argus-history.jpg" width="24%" alt="System history">

</div>

## At a glance

| | |
|---|---|
| **Everything in real time** | Processor, graphics, memory, disk, network, battery and temperatures, with charts of the last minute. |
| **Every app and process** | By app, as a tree, as a list or as a map. Close them, lower their priority or give them their own rules. |
| **24-hour history** | What the phone was doing at any moment, and which apps were busy. |
| **Game mode** | Performance profiles, a floating monitor with FPS and a summary of each session. |
| **Three designs** | Windows 11 Task Manager, macOS Activity Monitor or Argus, in light, dark, pure black or one of twelve color themes, with the accent color you choose. |
| **Private** | No ads and no accounts. Your data never leaves the phone. |

## Root, Shizuku or neither

| | Root | Shizuku | Basic |
|---|:---:|:---:|:---:|
| Memory, network and battery of the phone | ✓ | ✓ | ✓ |
| All processes, with their processor and memory use | ✓ | ✓ | |
| Closing apps | ✓ | ✓ | |
| Processor and graphics settings, priorities, rules, open files | ✓ | | |

Monitor asks which one to use the first time, and you can change it in Settings.

## What's new in 5.0

- **Argus style:** a third design for the whole app, with overview cards, groups with totals, a details panel and charts that move smoothly.
- **Accent color:** choose the color of the whole app from ten presets, your wallpaper (Android 12 or later) or any hue.
- **New logo.**
- **Four ways to see processes**, and a **Network** column with the speed of each app.
- **System history**, **rules per app** and **open files**. The last two need root.
- **Basic mode:** Monitor also opens without root or Shizuku.
- **Temperatures fixed:** one reader for the whole app; battery voltage and current no longer appear as temperatures, and faulty sensors are left out.

<details>
<summary><b>Earlier versions</b></summary>

### 4.7.1

| | |
|---|---|
| **New** | **Check now** in the diagnostics report: Monitor tries every feature on your phone and says what works, what isn't available and what fails, and why. |
| **New** | After an update, Monitor **points out what's new**: the screen dims and only the new option stays lit, with a short note. |
| **Fixed** | The **Disk** column in Processes no longer shows 0 for apps that use the disk. Thanks to @Ozz_Val for the report! |
| **Fixed** | The **Battery** tab now works on Android 11 and older. |

### 4.7

| | |
|---|---|
| **New** | **Battery tab:** overall use and each app's share — on screen, background and CPU. Thanks to @Ozz_Val! |
| **New** | **Startup apps** is a simple list with one switch per app, and a **Hibernate** option for apps that keep coming back. Thanks to @Ozz_Val! |
| **New** | The **compact floating monitor** shows the battery as a main item, with level and bar; it turns orange or red when the battery runs low. Thanks to @Ozz_Val! |
| **Fixed** | Apps turned off in Startup apps no longer turn themselves back on: Monitor turns them off again at start-up and every few minutes. Thanks to @Ozz_Val for the report! |

### 4.6

| | |
|---|---|
| **New** | **Choose and resize columns** in every table: hold a column title (or **More → Columns…**) to pick columns, drag a title's edge to change its width. Thanks to @Ozz_Val! |
| **New** | **Process colors** (Settings): tint Processes and Details rows by kind — Monitor, suspended, system, services and apps. Thanks to @Ozz_Val! |
| **Fixed** | Turning Monitor off in **Startup apps** no longer closes the app or stops its background checks. Thanks to @Ozz_Val for the report! |

### 4.5

| | |
|---|---|
| **Fixed** | On some phones the keyboard closed as soon as you tapped the search box. Thanks to @PsykoRider for the report! |
| **Fixed** | Update notes show titles in bold instead of literal asterisks. |

### 4.4

| | |
|---|---|
| **New** | **Network tab:** live download and upload speed per app, the data each app used today over Wi‑Fi and mobile data, and its open connections (address, service and state). |
| **New** | **Double-tap the floating monitor** to open Monitor. Thanks to @Ozz_Val for the idea! |
| **Improved** | **Full battery history:** the chart now uses Android's own history, so it covers the whole last 24 hours. |
| **Improved** | **Less battery use:** the floating monitor skips FPS when it doesn't show them, and processes are read only in the tabs that list them. |
| **Improved** | Power and current show plain numbers while charging and keep the minus sign while discharging. |

</details>

## Screenshots

All screenshots were taken on real phones with root.

### Argus style

<table>
  <tr>
    <td align="center"><img src="docs/img/screens/argus-processes.jpg" width="200" alt="Processes"><br><sub>Processes</sub></td>
    <td align="center"><img src="docs/img/screens/argus-map.jpg" width="200" alt="Map"><br><sub>Map</sub></td>
    <td align="center"><img src="docs/img/screens/argus-memory.jpg" width="200" alt="Performance: Memory"><br><sub>Performance: Memory</sub></td>
    <td align="center"><img src="docs/img/screens/argus-history.jpg" width="200" alt="System history"><br><sub>System history</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/screens/accent.jpg" width="200" alt="Accent color"><br><sub>Accent color</sub></td>
  </tr>
</table>

### Windows 11 style (Task Manager)

<table>
  <tr>
    <td align="center"><img src="docs/img/screens/processes.jpg" width="200" alt="Processes"><br><sub>Processes</sub></td>
    <td align="center"><img src="docs/img/screens/cpu.jpg" width="200" alt="Performance: CPU"><br><sub>Performance: CPU</sub></td>
    <td align="center"><img src="docs/img/screens/memory.jpg" width="200" alt="Performance: Memory"><br><sub>Performance: Memory</sub></td>
    <td align="center"><img src="docs/img/screens/disk.jpg" width="200" alt="Performance: Disk"><br><sub>Performance: Disk</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/screens/gpu.jpg" width="200" alt="Performance: GPU"><br><sub>Performance: GPU</sub></td>
    <td align="center"><img src="docs/img/screens/battery.jpg" width="200" alt="Performance: Battery"><br><sub>Performance: Battery</sub></td>
    <td align="center"><img src="docs/img/screens/app-history.jpg" width="200" alt="App history"><br><sub>App history</sub></td>
    <td align="center"><img src="docs/img/screens/startup-apps.jpg" width="200" alt="Startup apps"><br><sub>Startup apps</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/screens/users.jpg" width="200" alt="Users"><br><sub>Users</sub></td>
    <td align="center"><img src="docs/img/screens/details.jpg" width="200" alt="Details"><br><sub>Details</sub></td>
    <td align="center"><img src="docs/img/screens/services.jpg" width="200" alt="Services"><br><sub>Services</sub></td>
    <td align="center"><img src="docs/img/screens/settings.jpg" width="200" alt="Settings"><br><sub>Settings</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/img/screens/network.jpg" width="200" alt="Network"><br><sub>Network</sub></td>
  </tr>
</table>

### Game mode

<table>
  <tr>
    <td align="center"><img src="docs/img/screens/games.jpg" width="200" alt="Game mode and performance profiles"><br><sub>Game mode and performance profiles</sub></td>
    <td align="center"><img src="docs/img/screens/games-options.jpg" width="200" alt="Options during the game"><br><sub>Options during the game</sub></td>
  </tr>
</table>

### macOS style (Activity Monitor)

<table>
  <tr>
    <td align="center"><img src="docs/img/screens/macos-processes.jpg" width="200" alt="macOS style: Processes"><br><sub>macOS style: Processes</sub></td>
    <td align="center"><img src="docs/img/screens/macos-performance.jpg" width="200" alt="macOS style: Performance"><br><sub>macOS style: Performance</sub></td>
  </tr>
</table>

## Features

### Processes
- By app (split into apps, background and Android), as a tree, as a plain list or as a map of what each one takes up.
- CPU, memory, disk and network usage for each one, highlighted by how much they use.
- Apps with several processes can be expanded to see each one.
- **End task** and **efficiency mode**, which lowers an app's priority and limits it in the background.
- **Rules per app** (root): its own priority and the cores it can use, applied each time the app opens while Monitor is open.
- **Open files** (root): the files, devices and connections a process has open.

### Performance
- 60-second graphs for CPU, memory, disk, Wi‑Fi, mobile data, GPU and temperature.
- CPU: overall or per logical processor, frequency of each core, processes, threads, up time, temperature, load average, core types and caches.
- Memory: in use, available, cached, free, active and inactive, ZRAM with its compression ratio, and memory composition.
- Disk: active time, read and write speed, response time, capacity, used space, file system and data read and written since boot.
- Wi‑Fi: speed, signal strength and quality, standard, band and channel, link speed and addresses.
- Mobile data: speed, carrier, network type (4G, 5G, Wi‑Fi calling) and roaming.
- GPU: real chip model, utilization, frequency, temperature, driver and Vulkan version, memory in use, and the screen resolution and refresh rate (Adreno, Mali and others).
- Battery: charge, power, current, voltage, temperature, status and health; real and design capacity, remaining charge in mAh, charge cycles, technology and charge type; plus every temperature sensor.

### Network
- Live download and upload speed for each app, with the total for the whole phone.
- Data used today by each app over Wi‑Fi and over mobile data.
- Open connections per app: address and port, protocol, service (HTTPS, DNS, QUIC…) and state (established, connecting, listening).
- Long-press a connection to copy its address or search it online. Connections inside the phone are hidden unless you turn on **Show local connections**.
- On phones it is a simple list with no sideways scrolling, sorted by speed, today's data, connections or name.
- Light on the battery: speeds come from the kernel's live counters, without making Android write its statistics to storage.

### More sections
- **System history:** CPU, memory, GPU, network, disk, battery and temperature over the last 24 hours, recorded while Monitor is open. Tap a moment to see which apps were busy.
- **App history:** usage time, CPU time, and Wi‑Fi and mobile data per app.
- **Startup apps:** apps that start with the phone, one switch each; keeps them off if they turn themselves back on, and can hibernate them.
- **Users:** usage per user or work profile.
- **Battery:** overall battery use and how much each app used — on screen, in the background and CPU.
- **Details:** full list by PID with priority, core affinity, suspend, end process tree and properties.
- **Services:** native Android and app services, with options to start, stop and restart them.
- **Run new task:** open an app by name or run a command, with or without root.

### Tools
- **Floating monitor:** a panel on top of any app with CPU, GPU, RAM and temperature gauges, graphs, network, storage and FPS. Five designs (full, compact, gamer, retro and bar), with the data, colors and background you choose, resizable by dragging its corner, adjustable transparency, and it minimizes to a bubble with the app logo that sticks to the screen edge. **Double-tap it to open Monitor.**
- **Quick Settings button** to turn the floating monitor on or off.
- **Home screen widget** with CPU, RAM, CPU temperature and battery.
- **Battery history** for the whole last 24 hours (it also uses Android's own battery history), with estimated time remaining and charge and discharge rates (% per hour), shown from the first moment.
- **Power mode** like Windows 11 (best power efficiency, balanced or best performance), which switches the CPU governor with root.
- **Advanced CPU and GPU settings:** governor and maximum frequency per CPU cluster, and GPU control on any processor (Qualcomm, MediaTek, Exynos, Tensor, Unisoc).

### Games
- **Game mode:** when one of your games opens, it applies the performance profile you choose, shows the floating monitor, can close background apps and turn on Do not disturb. Everything goes back when you leave.
- **Performance profiles:** no change, efficiency, balanced, performance or Diablo Mode. Changing the profile while a game is open applies right away.
- **Diablo Mode** (root only): locks the CPU and GPU at their maximum frequency and removes the limits that slow them down with heat while the game is open. It warns you first, never touches the kernel's critical thermal protection, and turns itself off if the battery reaches 46 °C, the CPU reaches 95 °C or you leave the game. It also works while charging; use the original charger so the phone gets all the power it needs.
- **Session summary:** average and low FPS, max temperature and battery used for each session, with an FPS graph you can share.

### Alerts
- High battery temperature, an app using a lot of CPU in the background (with a button to end it), and a charge limit to protect the battery.

### Settings
- 17 languages: English, Spanish, French, Portuguese, German, Italian, Russian, Arabic, Chinese, Japanese, Korean, Hindi, Indonesian, Turkish, Vietnamese, Polish and Ukrainian.
- Three interface styles: **Windows 11** (Task Manager), **macOS** (Activity Monitor) or **Argus**.
- **Accent color:** the one of each style, ten presets, your wallpaper's or any hue. It is always adjusted so text can be read.
- Light, dark, system or **pure black** theme for AMOLED screens, and twelve color themes: Midnight, Nord, Dracula, Forest, Coffee, Gruvbox, Solarized dark and light, High contrast, Paper, Lavender and Mint.
- Connection: **root**, **Shizuku** or **basic**, changeable at any time.
- Start page and data refresh speed.
- Automatic updates: in-app prompt and a notification with an **Update now** button. Checks use GitHub; Android may delay background checks, so notifications are not instantaneous.
- Failed checks show the type of error and indicate when active private DNS may be related. The app does not change the phone’s DNS.
- Updates are optional. Only a release explicitly marked as required (with the `MIN_BUILD` file in this repository) asks older versions to update before continuing.


## Requirements

- Android 8.0 or later.
- **Root** (Magisk, KernelSU, APatch or temporary root) for every feature, **or [Shizuku](https://shizuku.rikka.app/)** to use it without root. With neither, basic mode shows what Android lets any app see.
- Qualcomm Snapdragon, MediaTek or Exynos processors.

## Installation

1. Download the APK from the link above.
2. Open it and, if Android asks, allow your browser or file manager to install unknown apps.
3. Open Monitor and choose **Connect with root** (accept your root manager's prompt) or **Connect with Shizuku** (start Shizuku first and accept its permission). You can also continue in basic mode.
4. Future versions arrive with an in-app prompt and install with one tap.

## Permissions and privacy

- **Root or Shizuku:** used to read system processes and sensors, and for the actions you choose (ending processes, changing priorities, installing updates).
- **Internet:** only used to check this GitHub repository for a new version.
- **Network statistics:** the Network tab reads them on your phone with root or Shizuku; nothing is sent anywhere.
- **Usage statistics:** for app history. The data stays on your phone.
- The app has no ads and doesn't send your data to any server.

## FAQ

**Does it work without root?**
Yes. The best way is [Shizuku](https://shizuku.rikka.app/): Monitor reads processes, CPU, memory, network, storage, battery, temperatures and FPS, and can close apps. Anything that changes the system (power mode, CPU and GPU settings, process priority) and a few readings Android blocks (GPU usage and disk activity) still need root, and the app marks them **Root only**. Without root or Shizuku, basic mode shows memory, network and battery.

**Does it work with temporary root?**
Yes. The app works the same while temporary root is active. Because that kind of root is lost when the phone restarts, you need to enable it again after every restart. Until it's active, the app can't read system data or install updates on its own.

**Can it damage my phone?**
Viewing information is safe. Ending system processes or services can restart the phone, so the app asks for confirmation first.

**Why does the GPU temperature say "(SoC)"?**
Some processors don't have their own GPU sensor. In that case the app shows the processor temperature, which is on the same chip.

## Report a problem

Open a report in [Issues](https://github.com/kevxngg/monitor-root/issues/new). In the app, under **Settings → About**, you can copy your device information to include it in the report.

## Build from source

The project is written in Kotlin with Jetpack Compose.

```bash
git clone https://github.com/kevxngg/monitor-root.git
cd monitor-root
gradle assembleRelease
```

The APK ends up in `app/build/outputs/apk/release/`.

## Author

Made by **[kevxngg](https://github.com/kevxngg)**.

- [GitHub](https://github.com/kevxngg)
- [Instagram](https://www.instagram.com/kevxngg)
- [Facebook](https://www.facebook.com/kevxngg)
- [LinkedIn](https://www.linkedin.com/in/kevxngg)
- [TikTok](https://www.tiktok.com/@kevxngg)
- [Telegram](https://t.me/kevxngg)
- Discord: `kevxngg`

## License

[GNU AGPL v3](LICENSE). Copyright (c) 2026 kevxngg. The Argus style is ported from [Argus](https://github.com/Ray-lea/Argus), by Ray-lea and its contributors, under the same license. Versions up to 4.7.1 were published under the MIT license.

Monitor Root is not affiliated with Microsoft or Apple. Windows is a trademark of Microsoft Corporation; macOS is a trademark of Apple Inc.
