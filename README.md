# GoalPulse

An offline-first Android app for answering one question each hour. **How did you spend the last hour on your main goal?** It starts with Job switch. You can rename the goal at any time.

<img src="app/src/main/res/drawable-nodpi/widget_preview.png" width="320" alt="Dark Lord widget with a task, progress and a Complete button">

## Getting started

1. Install the [signed APK from the latest release](https://github.com/Anuragmaurya-code/GoalPulse/releases/latest). On a first install choose **Start hourly check-ins**.
2. Allow notifications. For precise timing, open **Settings → Alarms & reminders** and allow GoalPulse. The app uses approximate alarms if that access is unavailable.
3. Tap **Test now** or **Test in 1 min** in Settings. For a pop-up on an unlocked phone, enable floating notifications for the **Goal reminders** channel. Device settings, notification permissions and Do Not Disturb can affect delivery.
4. Open **Widget → Add 2 × 1 widget**, or long-press the launcher and select **Widgets → GoalPulse**.

## Optional TickTick Inbox sync

Version 2.10 adds an optional connection. The app keeps working offline without a TickTick account. Android now grants internet and network-state access so GoalPulse can reach TickTick when you connect it.

1. On [TickTick Web](https://ticktick.com/webapp/), open your avatar → **Settings → Account & Security → API Token** and create a token. [TickTick’s instructions](https://help.ticktick.com/articles/7438129581631995904) explain how. Treat the token like a password.
2. Open **GoalPulse → Settings → TickTick Inbox → Connect TickTick**. Paste the token directly into the protected dialog and tap **Connect & sync**. The first import starts immediately.
3. At **10 AM** local time the app refreshes today’s Inbox. At **10 PM** it imports tomorrow’s tasks into the evening plan. Today remains visible until midnight. Your written review stays separate. Open the evening editor to review and edit the plan.
4. **Sync now** in Settings follows the same date rule. **Sync today from TickTick** in Today always refreshes today. The 10 AM hourly alert also offers **Sync now**. **Sync from TickTick** inside an editor imports for its displayed task date, including while you are typing. Imports are saved immediately, independently of cancelling a draft.

Only open Inbox tasks scheduled for the chosen day are added. A task uses its start date, falling back to its due date. Notes, undated tasks, other lists and unrelated days are excluded. The app imports titles, never descriptions. Names may appear in notifications, on the widget and on the lock screen. A longer list stays in Today. Skipped entries that exceed the plan limit are reported.

Matching uses the Inbox task ID and calendar date. Unchanged local rows and checkmarks are preserved. A matching manual row stays local until you confirm the link. Renaming or removing an imported line in GoalPulse detaches it for the day. A missing or rescheduled remote task does not erase your local record. Explicit TickTick completions on linked rows are reflected on refresh.

**Recover a missing checkmark in 2.10.1.** With **Also complete in TickTick** enabled, tap **Today → Sync today from TickTick**. If a checked task is still open in your Inbox, tap **Send checkmark** below the task. Review both names and the date. Choose **Link & send** for a local task or **Send** for an existing link. For an unchecked local task, use **Link task** to connect it without completing it. Capitalization and extra spaces are ignored. Duplicate titles on either side are excluded from suggestions.

**Also complete in TickTick** starts off. Enabling it automatically sends new checkmarks on linked tasks, including actions from the widget or notification. Older checkmarks require confirmation. Before sending, GoalPulse checks that the original item is still open on the same date with the same title. Offline checks are queued. Undo cancels a pending checkmark where possible. It never reopens a completed TickTick item. There is no remote creation, deletion or editing of tasks.

The app connects directly to TickTick’s Open API over HTTPS. The token is encrypted with Android Keystore on this device. GoalPulse has no server. Hourly notes, manual tasks and journal text stay on the phone. **Disconnect TickTick** removes the token, links and pending syncs while keeping your local entries. Revoke your token in TickTick to invalidate it there.

Quiet hours mute alerts without stopping the imports. Android may delay background work while offline, asleep or battery restricted. The next wake-up checks for missed syncs. To verify the connection, add a dated test task to your TickTick Inbox and tap **Sync today from TickTick** twice. It should appear once.

## Dark Lord theme

Version 2.9.0 gives GoalPulse a dark jade and antique gold theme. Voldemort appears in the app header, the home widget and the lock wallpaper. The Today portrait follows your hourly check-ins. With tasks, the widget and wallpaper follow checklist progress. Your hourly strip still uses its original colours.

- Open the app once after updating. The first launch of the Dark Lord theme selects **Lord Voldemort** for the widget and hourly reminders. Choose another companion any time in **Widget**. The app remembers your new selection. The Dark Lord app artwork and wallpaper stay in place.
- Open **Settings → Preview & test wallpaper** to see your own checklist. If automatic lock wallpaper updates are already on, the new design applies automatically. Otherwise turn on **10 PM report + 9 AM refresh** for ongoing updates or choose **Apply now** for a single change.
- The portrait sits between a compact split clock and date. The castle fades in below the hourly totals. Clock styles, cropping and notifications vary by device. The launcher icon stays fixed.

## Daily checklist

Open **Today → Add tasks** and enter one task per line. Use **Edit tasks** to split an older single-line plan or change the order. Old plans and review notes stay on the device. Existing lines start unchecked on upgrade. Changing the order preserves ticks on unchanged lines, including repeated titles. A rewritten task starts unchecked.

- Tap a checkbox to finish a task or reopen it. The highlighted row shows the current task. A task tick never logs an hour.
- Expand the ongoing progress notification. **Complete** checks the displayed task. **Next task** cycles through the unfinished items without completing them. A date and revision check protects against stale taps. Quiet hours and **Settings → Ongoing progress notification** still apply.
- The home widget shows progress and reacts to task completion. On a full card, tap **Complete** to check the displayed task. Tap the face to open Today. The small portrait and widgets with hidden names open Today.
- **Journal → Daily** compares yesterday and today side by side. Use the dated entries below to correct a checkmark or edit a plan and review.
- At 10 PM, the evening check-in lists your results. Write a summary or tap **Use checked tasks**, then enter the next day’s tasks. **Carry unfinished tasks** adds only missing items to the draft. Review the draft before saving. Tomorrow stays separate until midnight.

## Hourly focus

There are 17 check-ins every day, on the hour from 7 AM through 11 PM in the phone’s local time. Each prompt refers to the preceding hour. The 7 AM check-in is for 6–7 AM.

- Open **Today** or tap **Log** on a reminder. Scroll the activity list or search by part of a name. Select one main activity, optionally write a note, and tap Save.
- To create an activity, type a new name and tap **＋ Add**. Choose Productive, Personal or Wasted. Save the check-in to keep it in the list for future goals. Saved activity names appear in Today, the Journal and the daily report.
- DSA, Backend / Spring Boot, System Design, Job Applications and Interview Preparation count as productive. Office / Personal and Wasted Hour have separate totals. One choice records one block. The app does not measure time in other apps.
- Use **Missed** or tap a time in the timeline to catch up. At 8 PM you can log 5 PM for the 4–5 PM block. The 8 PM check-in stays open. All elapsed slots for today are available, even if you set up GoalPulse later in the day.
- Open counts include this hour when it is due. A blank hour becomes missed when the next hour begins. A missed check-in never counts as a wasted hour.
- Edit or remove today’s entries until midnight. After that the day starts fresh and saved hours stay in **Journal → Hourly log**. Future hours and past days are closed for entry.

### Quiet hours

Open **Settings → Quiet hours** and tap **From** and **Until** to pick local times. The suggested window is 7 AM to 9 AM. It starts **Off** on both new installs and upgrades. Editing the times alone keeps it off.

- **Once** mutes the current window if it has started, or the next window if it has not. It then returns to Off. Pick this before bed for one late morning.
- **Daily** repeats the window until you choose **Off**. An end time earlier than the start runs into the next day.
- **Off** ends a mute immediately and keeps your chosen times for next time.

A 7 AM to 9 AM mute skips the 7 AM and 8 AM alerts and their repeats. The 9 AM check-in runs as usual. The Today screen shows when the mute ends. You can still log muted hours, and empty hours still count as missed. GoalPulse never completes an entry for you.

The mute covers progress cards, floating reminders, separate goals and the evening review. Unfinished reviews return quietly. The widget, journal and lock screen keep updating. Android battery limits may delay the first alert after quiet hours.

### Five-minute reminders

**Settings → Repeat every 5 minutes** is on by default in hourly focus. Tap a reminder to open its check-in. Saving that hour stops its reminders. Just opening the editor, cancelling, or logging a different hour leaves it pending.

- At 5 PM the app asks about 4–5 PM. While that entry is open, your companion follows up at 5:05, 5:10 and every five minutes through 5:55. His portrait and message change on the same notification. Saving at 5:08 cancels the follow-ups from 5:10 onward.
- At 6 PM the new check-in takes over. The old one stays in **Today → Missed** until midnight. A delayed wake sends at most one current alert. Turn off repeats to receive just the hourly prompts.
- **Settings → Ongoing progress notification** controls the quiet task card. With no daily plan, it shows the hourly summary instead.
- At 11 PM the last reminder includes your daily report. Saving 11 PM stops retries and leaves the updated report available. Midnight clears the notification and starts a new day.

Android controls floating banners. They appear briefly on unlocked phones. GoalPulse requests an ongoing notification in the notification panel while an hour is open. Android 14 and later can let you swipe it away. A swipe does not log time or stop the next reminder. Power saving and deep sleep can delay or skip five-minute alerts, even with precise alarm access. See [Android notification behaviour](https://developer.android.com/develop/ui/compose/notifications) and [Doze limits](https://developer.android.com/training/monitoring-device-state/doze-standby).

### Persistent floating reminder

Open **Settings → Floating reminder → Allow display over other apps**. Choose GoalPulse on the Android permission screen and allow access. Keep notifications enabled. **Preview for 15 seconds** shows a sample without creating a log. Turn off **Float after 6 missed check-ins** to disable the overlay.

- Only earlier, unlogged hours count as missed. With all entries blank, noon has five missed check-ins and one current check-in. The floating reminder starts at 1 PM with six missed.
- The reminder shows the missed count, your companion and the current check-in time. Drag it to move it. Tap to log. Inside GoalPulse it docks at the top to keep the editor usable. Cancelling leaves it active.
- Saving the current hour or filling any blank hour clears the floating reminder for this hour. The next hour checks the count again. Five-minute alerts for the current hour still follow their own setting. Midnight clears the count.
- This feature uses Android's optional **Display over other apps** access. The small window handles touches only on the reminder. It never reads the underlying screen. It hides on lock and may be hidden by Android or by protected apps. The ordinary notification remains available without overlay access. Battery management or stopping the app can interrupt the overlay. The next alarm or launch checks again.

## Daily journal

At 10 PM local time, an ongoing notification opens the evening check-in. Write what you completed today and plan tomorrow’s checklist. Both fields need text. You can also finish early from **Today → Evening check-in**. Logging an hour or opening the notification leaves the review pending.

- **Today → Add tasks** or **Edit tasks** lets you change the current day without renaming your main goal. The daily goal appears when logging an hour.
- **Journal → Daily** groups plans and results by date and lets you edit them later. An unfinished evening still refers to its original date after midnight. If several evenings are pending, the latest appears first.
- The evening reminder stays pending until both fields are saved. It requests protection from **Clear all**. [Android 14 and newer](https://developer.android.com/about/versions/14/behavior-changes-all#non-dismissable-notifications) can still allow a swipe while unlocked. When Android reports a dismissal, GoalPulse checks the journal again and quietly restores an unfinished reminder. Quiet hours still apply. Android notification permissions and battery limits can affect delivery.

### Test the 10 PM reminder now

1. Open **Settings → Evening check-in → Test goal reminder** outside quiet hours.
2. Open your notification panel and swipe **Test · Evening check-in**. It should stay or return quietly. If the quiet return is blocked, use **Enable unfinished check-ins** in the same settings card.
3. Tap the notification. Cancel or leave one field blank to check that the reminder stays. Enter both practice answers and tap **Finish test** to clear it.

The practice card has its own five-minute limit and **Stop test** button. It leaves real check-ins, the journal, wallpaper and 10 PM schedule unchanged. The regular **Test now** and **Test in 1 min** buttons still test hourly reminders.

## Lock screen report

Enable **Settings → 10 PM report + 9 AM refresh**. Use **Preview & test wallpaper → Apply now** to try a single update. The home wallpaper stays unchanged.

Today’s checklist starts below a compact clock. Up to six rows fit above yesterday’s completed and unfinished columns. Longer lists keep the current task in view and show how many more there are. Open Today for full titles. At 100%, the progress ring and heading turn gold.

The lock wallpaper is an image. Use Today, the notification or widget to check a task and the app redraws the image. A large clock or expanded notifications may cover it. Task names can be read by anyone holding the phone. Hourly notes stay private.

Automatic updates run on edits, at **10 PM**, **midnight** and **9 AM**. The checklist changes dates only at midnight. The hourly strip retains the existing report schedule, colours, time totals and productivity percentage.

## Widget

There is one 2 × 1 widget. The artwork fills its slot, including older square placements. To reclaim a second row, drag the widget's resize handle up or remove and add the widget again. The launcher controls the resize outline and cell spacing. Choose **Settings → Widget style**. All placements use that choice. **Show a goal name** controls title visibility on the widget. Notes stay in the app.

| Style | What appears |
| --- | --- |
| Doctor Doom | Twelve illustrated scenes, from a ticking watch to a facepalm, trophy or coffee break. Open **Explore 12 moods** to see them. |
| Lord Voldemort | Twelve facial expressions, including a suspicious glance, an hourglass, a facepalm, a disintegrating scream, a crown and a tea break. |
| Virat Kohli | Monochrome cricket portraits with original prompts. |
| Kanye West | Monochrome portraits with short excerpts from his 2018 posts. |
| Terminal | A grid that fills with progress. |

With a daily checklist the count tracks tasks. Without one, the hourly focus count tracks open check-ins. The progress bar shows the fraction of elapsed slots logged. Doom and Voldemort react to unlogged hours, productive streaks and the activity you select. The launcher chooses exact sizing. Long names may be shortened.

### App icon

The launcher uses the fixed GoalPulse logo. Earlier launcher entries remain available for existing installations. There is no icon switching or mood shortcut setup. For a live portrait, select Lord Voldemort and resize the GoalPulse widget to **1 × 1**. Widen it to show the progress card.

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

- Upgrade from 2.10.0 with an already checked local task matching an open Inbox title. Verify a refresh preserves the tick, Cancel sends nothing and Link & send completes only the selected task once.\n- Upgrade from 2.9.0 and verify existing checkmarks, the Dark Lord theme and reminders. Check that TickTick starts off. Test an import twice, the evening editor, quiet hours, delayed sync, separate completion consent and disconnect with a test account.
- Upgrade from 2.8.0 with an existing checklist, clock and lock wallpaper. Verify the new portrait, remaining tasks and marks. Confirm the wallpaper refreshes without changing the home background. Switch widget style and restart to verify the choice sticks.
- Upgrade from 2.7.1 with a saved goal. Edit the plan into several lines. Tick, reorder, switch the current task, undo, and verify the journal, widget and lock wallpaper. Save an evening review and carry open items forward. Check the calendar rollover, quiet hours and old notification actions.

- Upgrade from 2.7.0 and try the evening test. Swipe while unlocked, cancel the form, retry with one field and finish with both. Verify that a pending real review survives the practice session, returns after quiet hours and clears only when saved. Check the test also expires on its own.
- Upgrade from 2.6.1 and check that quiet hours are Off. Pick Once for 7–9 AM. Verify that the reminder and progress cards disappear, the 9 AM check-in returns, and the setting turns Off. Try a Daily range across midnight and confirm that you can still log entries.

- Update over 2.6.0 with automatic reports enabled. Confirm the new layout appears, both goals and the result are intact, and the home wallpaper stays the same. Check a two-line goal, an empty day and a long entry in the preview.
- Update from 2.5.3 with a pinned mood shortcut. Verify it opens the app with a fixed logo and the widget still reacts to check-ins.
- Test an incomplete 10 PM check-in through midnight. Complete it after midnight, edit both dates, and confirm the 9 AM wallpaper uses the correct plan, outcome and new goal.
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
