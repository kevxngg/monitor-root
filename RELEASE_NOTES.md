## Bugs found
- In Processes, the Disk column always showed 0 MB/s, even for an app that was using the disk a lot. Reported by @Ozz_Val.
- The Battery tab could not read battery use on Android 11 and older.

## Fixes
- Disk in Processes, Users and Details: small amounts are now shown in KB/s instead of being rounded down to 0.0 MB/s, so an app that is using the disk no longer looks idle.
- When Android does not let Monitor read the disk use of each process (for example with Shizuku), the column shows "—" instead of a false 0.
- The disk activity at the top of Processes now watches every storage chip of the phone, not only one of them.
- Battery now works on Android 11 and older too. Android does not split an app's use into screen and background there, so that column stays empty.
- Battery explains why it has nothing to show: no root or Shizuku, a format Monitor does not know yet, or no data yet since the last charge.
- Battery no longer uses the command Android keeps for its own statistics reports, so it never takes a pending report away from the system.

## Improvements
- The bar and gamer floating monitors also turn the battery orange when it is low and red when it is almost empty, like the compact one.
- New Check now button in the diagnostics report (Settings): Monitor tries every feature on your phone at that moment and says which ones work, which are not available on it and which fail, and why. The result is saved in the report, so you can send it if something goes wrong.
- After an update, Monitor points out what is new: the screen goes grey, only the new option stays lit, and a short note explains it. Each note is shown once, and you can skip them.
