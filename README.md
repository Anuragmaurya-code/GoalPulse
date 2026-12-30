# GoalPulse

An offline Android app for answering one question each hour. **How did you spend the last hour on your main goal?** It starts with Job switch. You can rename the goal at any time.

<img src="app/src/main/res/drawable-nodpi/widget_preview.png" width="320" alt="Doctor Doom pointing to his watch beside the job switch reminder">

## Getting started

1. Install the [signed APK from the latest release](https://github.com/Anuragmaurya-code/GoalPulse/releases/latest). On a first install choose **Start hourly check-ins**.
2. Allow notifications. For precise timing, open **Settings → Alarms & reminders** and allow GoalPulse. The app uses approximate alarms if that access is unavailable.
3. Tap **Test now** or **Test in 1 min** in Settings. For a pop-up on an unlocked phone, enable floating notifications for the **Goal reminders** channel. Device settings, notification permissions and Do Not Disturb can affect delivery.
4. Open **Widget → Add 2 × 1 widget**, or long-press the launcher and select **Widgets → GoalPulse**.

## Hourly focus

There are 17 check-ins every day, on the hour from 7 AM through 11 PM in the phone’s local time. Each prompt refers to the preceding hour. The 7 AM check-in is for 6–7 AM.

- Open **Today** or tap **Log** on a reminder. Scroll the activity list or search by part of a name. Select one main activity, optionally write a note, and tap Save.
- To create an activity, type a new name and tap **＋ Add**. Choose Productive, Personal or Wasted. Save the check-in to keep it in the list for future goals. Saved activity names appear in Today, the Journal and the daily report.
- DSA, Backend / Spring Boot, System Design, Job Applications and Interview Preparation count as productive. Office / Personal and Wasted Hour have separate totals. One choice records one block. The app does not measure time in other apps.
- Use **Missed** or tap a time in the timeline to catch up. At 8 PM you can log 5 PM for the 4–5 PM block. The 8 PM check-in stays open. All elapsed slots for today are available, even if you set up GoalPulse later in the day.
- Open counts include this hour when it is due. A blank hour becomes missed when the next hour begins. A missed check-in never counts as a wasted hour.
- Edit or remove today’s entries until midnight. After that the day starts fresh and saved hours stay in **Journal → Hourly log**. Future hours and past days are closed for entry.

### Five-minute reminders

**Settings → Repeat every 5 minutes** is on by default in hourly focus. Tap a reminder to open its check-in. Saving that hour stops its reminders. Just opening the editor, cancelling, or logging a different hour leaves it pending.

- At 5 PM the app asks about 4–5 PM. While that entry is open, your companion follows up at 5:05, 5:10 and every five minutes through 5:55. His portrait and message change on the same notification. Saving at 5:08 cancels the follow-ups from 5:10 onward.
- At 6 PM the new check-in takes over. The old one stays in **Today → Missed** until midnight. A delayed wake sends at most one current alert. Turn off repeats to receive just the hourly prompts.
- **Settings → Ongoing progress notification** controls a separate quiet summary. Expand it to see the next scheduled reminder. The summary can stay visible after you log an hour.
- At 11 PM the last reminder includes your daily report. Saving 11 PM stops retries and leaves the updated report available. Midnight clears the notification and starts a new day.

Android controls floating banners. They appear briefly on unlocked phones. GoalPulse requests an ongoing notification in the notification panel while an hour is open. Android 14 and later can let you swipe it away. A swipe does not log time or stop the next reminder. Power saving and deep sleep can delay or skip five-minute alerts, even with precise alarm access. See [Android notification behaviour](https://developer.android.com/develop/ui/compose/notifications) and [Doze limits](https://developer.android.com/training/monitoring-device-state/doze-standby).

### Persistent floating reminder

Open **Settings → Floating reminder → Allow display over other apps**. Choose GoalPulse on the Android permission screen and allow access. Keep notifications enabled. **Preview for 15 seconds** shows a sample without creating a log. Turn off **Float after 6 missed check-ins** to disable the overlay.

- Only earlier, unlogged hours count as missed. With all entries blank, noon has five missed check-ins and one current check-in. The floating reminder starts at 1 PM with six missed.
- The reminder shows the missed count, your companion and the current check-in time. Drag it to move it. Tap to log. Inside GoalPulse it docks at the top to keep the editor usable. Cancelling leaves it active.
- Saving the current hour or filling any blank hour clears the floating reminder for this hour. The next hour checks the count again. Five-minute alerts for the current hour still follow their own setting. Midnight clears the count.
- This feature uses Android's optional **Display over other apps** access. The small window handles touches only on the reminder. It never reads the underlying screen. It hides on lock and may be hidden by Android or by protected apps. The ordinary notification remains available without overlay access. Battery management or stopping the app can interrupt the overlay. The next alarm or launch checks again.

## Lock screen report

In **Settings → Preview & test wallpaper**, preview today's progress without changing anything. **Apply now** replaces your lock screen once. Enable **10 PM report + 9 AM refresh** for automatic updates in hourly focus. Existing daily wallpaper users get both times automatically. This is off by default. Only the lock screen is targeted. The report displays your goal, date, totals and a timeline. Anyone with the phone can see those details. Notes and activity names stay off the wallpaper.

At 10 PM local time, GoalPulse captures the 16 elapsed check-ins from 6–7 AM through 9–10 PM. Four productive hours out of 16 show as 25%. Blank hours are unlogged, including the 10 PM entry if you have yet to save it. At 9 AM the following day, the same dated report is applied again. Local changes to the goal or log leave the saved snapshot intact. Applying a corrected preview after 10 PM updates the copy used at 9 AM. A daytime preview leaves the next scheduled update intact. The 11 PM notification still covers the full day.

If the phone is off or asleep, the next wake or app launch can catch up the latest due report. On an upgrade with no saved snapshot, the first refresh reconstructs the prior 10 PM report from local logs. Android or a managed device can restrict wallpaper changes. Turning off automatic updates leaves the current wallpaper in place. To restore an earlier image, select it in your phone's wallpaper settings.

## Widget

There is one 2 × 1 widget. The artwork fills its slot, including older square placements. To reclaim a second row, drag the widget's resize handle up or remove and add the widget again. The launcher controls the resize outline and cell spacing. Choose **Settings → Widget style**. All placements use that choice. **Show a goal name** controls title visibility on the widget. Notes stay in the app.

| Style | What appears |
| --- | --- |
| Doctor Doom | Twelve illustrated scenes, from a ticking watch to a facepalm, trophy or coffee break. Open **Explore 12 moods** to see them. |
| Lord Voldemort | Twelve facial expressions, including a suspicious glance, an hourglass, a facepalm, a disintegrating scream, a crown and a tea break. |
| Virat Kohli | Monochrome cricket portraits with original prompts. |
| Kanye West | Monochrome portraits with short excerpts from his 2018 posts. |
| Terminal | A grid that fills with progress. |

In hourly focus, the count is the number of open check-ins. The progress bar shows the fraction of elapsed slots logged. Doom and Voldemort react to unlogged hours, productive streaks and the activity you select. The launcher chooses exact sizing. Long names may be shortened.

### Home screen icons

**Regular app icon.** Drag GoalPulse from the drawer to Home for a fixed logo. GoalPulse preserves the launcher entry that was active when you updated, even if it used a Voldemort portrait in 2.5.2. A mood change never disables that entry. Both the drawer and this regular icon use the GoalPulse checkmark.

**Live portrait.** Select **Widget → Lord Voldemort → Match home icon to mood**. Choose **Pin mood icon** and confirm the Home placement once. This separate shortcut opens GoalPulse and updates its picture with each mood. If your old shortcut is missing but the launcher still reports it as pinned, use **Pin again**. Keep any existing shortcut that still works. The app never requests another placement in the background.

**Borderless portrait.** If your launcher frames or badges shortcuts, add the GoalPulse widget and resize it to **1 × 1**. Widen it again to show the goal card.

Turning off matching or choosing another style restores the regular logo on the shortcut. The gallery and five-minute alert previews leave both icons alone.

### Choosing a companion

Choose **Widget → Lord Voldemort** to change the widget, Today, the hourly notifications, five-minute follow-ups and quiet progress card. You can do this without placing a widget. **Explore 12 moods** previews each illustration and a sample line. **Settings → Test now** cycles through notification examples without changing your log. Select Doctor Doom to switch back. The three other widget styles keep Doom for hourly reminders.

Voldemort’s reminders pair a changing quip with a practical next step. Expand the notification to see it. For **Job switch** the suggestions include DSA practice, interview answers and applications. Renaming the goal switches to general prompts. In separate goals mode, Voldemort adds a portrait and a short line to the expanded reminder while keeping your custom question and actions.

The portraits are generated illustrations. This is an independent fan project. The cricket prompts are original app copy. Sources for the short Kanye West post excerpts include [Hot 97](https://www.hot97.com/news/kanye-west-is-back-on-twitter-speaking-facts-photos/), [GOOD](https://www.good.is/kanye-returns-to-twitter-with-advice/) and the [2018 post archive](https://yecombinator.com/years/2018). The posts are bundled with the app for offline use.

## Updating from 1.x

Install over the existing signed app to retain data. **Do not uninstall first**. Version 2 adds a new hourly log alongside your existing goals and entries. Hourly focus starts by default with the Job switch goal. Separate schedules pause so the two modes do not send duplicate alerts. Previous records stay under **Journal → Separate goals**.

- **Settings → Change main goal** changes the title for upcoming logs. Saved hours keep their original titles.
- **Settings → Use separate goals** resumes the earlier goal list and custom schedules. Use **Settings → Use hourly focus** to switch back. Both modes keep their history.
- In separate goals mode, a daily checkmark lasts until midnight. Each interval resets at the next scheduled alert. Separate goals retain custom days, times, messages, inline replies and notification checkmarks. The new same-day timeline belongs to hourly focus.

## Reliability and privacy

The app has no internet permission, login, analytics, ads or cloud sync. SET_WALLPAPER is used only for the optional lock screen report. SYSTEM_ALERT_WINDOW is used only for the floating check-in reminder and its preview. GoalPulse does not request your existing wallpaper. The SQLite database is private to the app. Android backup is disabled. Uninstalling clears local history.

AlarmManager schedules the next local alert with an inexact fallback. It reschedules after reboot and unlock, app updates and clock or time-zone changes. A delayed wake posts the current prompt instead of sending a backlog. The timeline keeps earlier gaps available. On POCO and Xiaomi devices, if alerts arrive late, check Background autostart and battery restrictions for GoalPulse. Reopen the app after a force stop.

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

For layout regression checks, run `./tools/render-preview.sh` with ImageMagick installed. It checks all five styles at thirteen widths, including hidden titles, long names and three-digit counts. The desktop renders are written to `app/build/checks`. Android fonts and launcher spacing can differ.

### Device checks

- Install 2.5.2, choose Lord Voldemort and place both a dragged drawer icon and the pinned mood shortcut on Home. Update in place. Verify the active launcher component stays enabled and both icons open from their original cells after a new hour, check-in, style change and midnight. Only the shortcut should change its portrait. Repeat on a fresh install. The twelve resources can be regenerated with `./tools/package-icons.sh` and ImageMagick.

- Upgrade over 2.1.0 and verify existing activities. Add an activity, search for it again and check its totals after relaunch.
- Preview the wallpaper, then test Apply now on a test device. Check that the home wallpaper ID stays unchanged. Enable daily updates and check the lock wallpaper at 10 PM, midnight, 9 AM and 10 PM the following day.
- Test five and six missed hours, moving the overlay, opening and cancelling, a saved catch-up and the next hour. Check the settings switch and a device without overlay access.
- Update from 2.0.0. Open the reminder, cancel the editor, and check that the reminder stays active. At the next five-minute boundary the same card should show a new message. Save the current entry and verify there is no further alert until the next hour.
- Turn off repeats and leave the progress card on. Check that the next alert is on the hour. Turn repeats back on with the progress card off and check that follow-ups work independently.
- Upgrade over 1.2.0 with a saved check-in. Confirm that it remains in the separate journal.
- At 8 PM fill in 5 PM. Check the current slot is still open and both times can be logged independently. Try editing and removing a check-in.
- Confirm the 11 PM report and fresh timeline after midnight. Leave an editor open across midnight and verify it cannot backdate an entry.
- Switch widget styles, test alerts with the screen locked and restart the device to check rescheduling.

[Android widgets](https://developer.android.com/develop/ui/views/appwidgets) · [Alarm scheduling](https://developer.android.com/develop/background-work/services/alarms) · [Notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)
