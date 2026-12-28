# GoalPulse

An offline Android reminder app with a compact 2 × 1 home-screen widget, local journal and dark green interface. Set your own alert text and schedule. Tap the widget to open Today with the featured goal at the top.

<img src="app/src/main/res/drawable-nodpi/widget_preview.png" alt="Doctor Doom widget with two remaining goals" width="320">

## Choose your widget

1. Open **Settings → Widget style** or the **Widget** tab. Select a preview to update all existing GoalPulse widgets. The app remembers your choice.
2. Choose **Add to home screen**. If the launcher does not show a prompt, long-press an empty space and select **Widgets → GoalPulse**.
3. If an older placement still occupies two rows, resize it to a single row. If your launcher won't resize, remove only the widget and add it again. The launcher decides how many cells it reserves.
4. To keep goal names private, switch off **Show a goal name**. The remaining count and prompt stay visible. Your notification text and journal entries are separate.

| Style | What appears |
| --- | --- |
| Doctor Doom | A green hood, a steel mask and short directives. The eyes change with urgency. |
| Virat Kohli | Monochrome cricket portraits and original prompts about focus and finishing the chase. |
| Kanye West | Monochrome portraits with short excerpts from his 2018 posts. |
| Terminal | A progress grid and minimal prompts. Each lit square represents part of the day’s progress. |

The portraits are generated illustrations. This is an independent fan project. The cricket prompts are original app copy. Sources for the short Kanye West post excerpts include [Hot 97](https://www.hot97.com/news/kanye-west-is-back-on-twitter-speaking-facts-photos/), [GOOD](https://www.good.is/kanye-returns-to-twitter-with-advice/) and the [2018 post archive](https://yecombinator.com/years/2018). The posts are bundled with the app for offline use.

Each active goal for today counts once, even before its first alert. Days off and paused goals are excluded. Each style has fourteen rotating messages. The widget switches to an all-done state after the last checkmark. Undo or a fresh journal interval brings the count back up.

## Set up reminders

Choose the starter pair or add a goal. Set its title, notification message, reminder days, interval and time window. Allow notifications and, if offered, **Alarms & reminders** under **Settings**. Try **Test in 1 min** with the phone locked.

## Two reminder modes

| Example | Reset rule | What happens |
| --- | --- | --- |
| Job switch | Daily goal | Reminders stop when you check it off. It opens again on the next scheduled day. |
| Hourly journal | Each interval | Each new interval opens a fresh check-in. Saving a note checks off only the current interval. |

Both examples start at 7 AM and end at 11 PM every day, for up to 17 reminders per goal. Intervals range from 15 to 1,440 minutes. Times use the phone’s time zone. The first time anchors the schedule. The last minute is inclusive when it falls on an interval. Select the same first and last time for one alert per day. Choose **Use full day** for a 24-hour window.

Tap a notification to add a note, reply directly, or check off the goal. The **Journal** tab lets you review, edit or delete saved entries.

## Upgrading from 1.0 or 1.1

Install the signed update over the existing app. The app keeps the same package and database schema. Your goals, check-ins and schedules stay in place. Older widgets default to Doctor Doom. The wallpaper feature and its permission have been removed. If an earlier image remains on the lock screen, select a different image in your phone’s wallpaper settings.

## Storage and delivery

The app has no internet permission, login, ads, analytics or cloud sync. Goals and entries are in app-private SQLite. Android backup is disabled. Uninstalling removes local history. The widget shows the count, a short built-in message and an optional title. Journal text and notification prompts stay off it.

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

The checks exercise daily and interval resets, timing boundaries, late wake-ups, weekdays, full-day reminders, counts, privacy and style selection. The offline build creates `app/build/standalone/GoalPulse-unsigned.apk`. Sign it with Android Studio or apksigner before installing. Keep the signing key private and reuse it for updates.

For layout regression checks, run `./tools/render-preview.sh` with ImageMagick installed. It checks all four styles at seven widths, including hidden titles, long names and three-digit counts. The desktop renders are written to `app/build/checks`. Android fonts and launcher spacing can differ.

### Device checks

- Add two goals and verify the count drops from two to one after a notification check-in. Tap the widget to see the remaining goal first.
- Complete both and check that the all-done view appears. Undo one and verify that the count returns. Try the title privacy switch.
- Confirm a journal task reopens at its next interval. Pause a goal and verify it leaves the count.
- Resize and remove the widget, then verify reminders still arrive. Reboot and unlock to check rescheduling.

[Android widgets](https://developer.android.com/develop/ui/views/appwidgets) · [Alarm scheduling](https://developer.android.com/develop/background-work/services/alarms) · [Notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)
