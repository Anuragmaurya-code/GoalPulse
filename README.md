# GoalPulse

GoalPulse is a free offline Android reminder app with a single small home-screen widget. Pip the red panda shows how many goals you still have open. Tap Pip to go straight to Today with the featured goal first.

<img src="app/src/main/res/drawable-nodpi/widget_preview.png" width="210" alt="Pip with folded arms, two goals left and Job switch as the featured goal">

## Add Pip to your home screen

1. Choose **Use these two goals** or create your own goal. Set its notification message, first and last times, repeat interval and days.
2. In **Setup**, allow notifications. For precise timing, allow **Alarms & reminders** if offered. **Test in 1 min** lets you check delivery with the phone locked.
3. Open **Widget → Add to home screen** and confirm placement. You can also long-press an empty part of the home screen, choose **Widgets** and drag **GoalPulse** into place.
4. Check off a goal in Today, or save a note from its notification. The widget updates automatically. To hide titles, switch off **Show a goal name** in the Widget tab.

The default size is 2 × 2 cells. You can widen the same widget on launchers that support resizing. The widget picker shows a sample. The installed widget uses your own goals.

## How the faces work

- Each goal active today contributes at most one to the count. Paused goals and days off are excluded. Upcoming goals are included before their first alert, just like the Today tab.
- Fourteen faces appear while goals remain open. Pip rotates through unfinished goal names and changes expression on hourly updates and as progress changes. The order varies daily. Reactions become more urgent toward the end of the remaining goals’ time window.
- When you clear the list, Pip celebrates for the rest of that hour, then relaxes with a cup of tea. Both states show **All done**. Undoing a check-in or reaching a fresh journal interval brings back the unfinished count.
- Pip takes a rest day when no enabled goal is scheduled. With no goals saved, the widget invites you to get started.

## Two reminder modes

| Example | Reset rule | What happens |
| --- | --- | --- |
| Job switch | Daily goal | Reminders stop when you check it off. It opens again on the next scheduled day. |
| Hourly journal | Each interval | Each new interval opens a fresh check-in. Saving a note checks off only the current interval. |

Both examples start at 7 AM and end at 11 PM every day, for up to 17 reminders per goal. Intervals range from 15 to 1,440 minutes. Times use the phone’s time zone. The first time anchors the schedule. The last minute is inclusive when it falls on an interval. Select the same first and last time for one alert per day. Choose **Use full day** for a 24-hour window.

Tap a notification to add a note, reply directly, or check off the goal. The **Journal** tab lets you review, edit or delete saved entries.

## Upgrading from 1.0

Install the signed update over the existing app. The app keeps the same package and database schema. All active goals count regardless of the old pin setting. The wallpaper feature and its permission have been removed. If an earlier image remains on the lock screen, select a different image in your phone’s wallpaper settings.

## Storage and delivery

The app has no internet permission, login, ads, analytics or cloud sync. Goals and entries are in app-private SQLite. Android backup is disabled. Uninstalling removes local history. Only the count and an optional title appear on the widget. Journal text and notification prompts stay off it.

One AlarmManager wake-up handles simultaneous prompts. Each goal reuses its notification. Late wake-ups process only the latest eligible prompt inside the time window. Reboot, app updates and time changes trigger rescheduling. Cosmetic widget refreshes use an inexact non-waking alarm, so Android can defer them while asleep. Checking off a goal directly refreshes the widget.

If reminders run late on POCO or Xiaomi devices, check **Settings → Apps → Permissions → Background autostart** and the app’s battery settings. Menu names vary by version. Reopen the app after a force stop. After a reboot, unlock the phone to make local data available.

## Build and test

Requires Android 8.0 or newer. The app uses Java and the Android framework with no external runtime dependencies. For Android Studio or Gradle, use JDK 17, Android SDK 35 and build tools 35.0.0. The first Gradle build may download the toolchain.

```sh
./gradlew :app:assembleDebug
```

The debug package can coexist with the release. For a standalone build without Gradle downloads, install JDK 17, the SDK components above, Bash and zip, then set ANDROID_HOME and run the commands below.

```sh
./tools/test.sh
./tools/build-local.sh
```

The checks exercise daily and interval resets, timing boundaries, late wake-ups, weekdays, full-day reminders, counts, privacy and face selection. The offline build creates `app/build/standalone/GoalPulse-unsigned.apk`. Sign it with Android Studio or apksigner before installing. Keep the signing key private and reuse it for updates.

For layout regression checks, run `./tools/render-preview.sh` with ImageMagick installed. It exercises the shared drawing code at seven widths, including long titles and three-digit counts. The desktop renders are written to `app/build/checks`. Android fonts and launcher spacing can differ.

### Device checks

- Add two goals and verify the count drops from two to one after a notification check-in. Tap the widget to see the remaining goal first.
- Complete both and check that the celebration appears. Undo one and verify that the count returns. Try the title privacy switch.
- Confirm a journal task reopens at its next interval. Pause a goal and verify it leaves the count.
- Resize and remove the widget, then verify reminders still arrive. Reboot and unlock to check rescheduling.

[Android widgets](https://developer.android.com/develop/ui/views/appwidgets) · [Alarm scheduling](https://developer.android.com/develop/background-work/services/alarms) · [Notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)
