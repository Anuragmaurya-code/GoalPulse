# GoalPulse

GoalPulse is a free, offline Android reminder app. Write a prompt, pick a time window and decide when a checkmark should reset. An optional lock-screen wallpaper shows your priorities together and marks unfinished goals **UNDONE**.

<p>
  <img src="docs/Lagoon.png" alt="Lagoon wallpaper with two goals at 9 AM" width="28%">
  <img src="docs/Iris.png" alt="Iris wallpaper at the next check-in" width="28%">
  <img src="docs/Ember.png" alt="Ember wallpaper with eight goals on a shorter screen" width="28%">
</p>

These examples use the app’s wallpaper layout rendered on a desktop. Android adds its own clock, notifications and lock controls.

## Try it

1. Choose **Use these two goals** for a starter pair, or create your own.
2. Allow notifications. In **Setup**, allow **Alarms & reminders** for precise timing if your phone offers that setting. Use **Test now** or **Test in 1 min** to check delivery with the phone locked.
3. Edit a goal on **Today** to set the title, notification message, interval, first and last times, weekdays and lock-screen pin.
4. Open **Lock screen**, choose a colour and position, then tap **Enable lock screen**. Save your existing wallpaper first if you want to use it again.
5. Tap a reminder to enter a note, reply from the notification, or check off the goal. Review, edit and remove saved entries under **Journal**.

| Example | Reset rule | What happens |
| --- | --- | --- |
| Job switch | Daily goal | The prompt repeats until you check off the goal. The next scheduled day starts unchecked. |
| Hourly journal | Each interval | Each scheduled time starts a new check-in. A note or tick completes just that interval. |

Both examples start at 7 AM and end at 11 PM every day. That gives 17 possible alerts per goal. Intervals can be 15 to 1,440 minutes. Times follow the phone’s time zone and stay within a single day. The first time anchors the schedule. The last time is inclusive when it falls on an interval. Select the same start and end time for one reminder a day. Use **Use full day** for a 24-hour schedule.

## Wallpaper and privacy

- The wallpaper shows up to eight pinned, active goals scheduled for the current day. Unpinning keeps notifications enabled. Pausing a goal hides it and stops its alerts.
- The image refreshes hourly, including overnight, and when relevant goals or checkmarks change. The wallpaper itself is a static image. Check off goals in the app or notification.
- Anyone looking at your lock screen can see the pinned titles, times and completion status. Journal text and notification messages stay out of the image. Your phone’s notification privacy settings control notification previews.
- Enabling updates replaces the lock-screen image using Android’s `FLAG_LOCK`. Turning updates off can keep the image or clear it if it still belongs to GoalPulse. Clearing may reveal the home wallpaper. GoalPulse cannot recover the previous lock image.
- There is no internet permission, login, advertising, analytics or cloud sync. Goals and entries are stored in app-private SQLite. Android backup is disabled. Uninstalling removes local history. Change the lock wallpaper before uninstalling if it contains personal information.

## Delivery on Android

One AlarmManager wake-up handles simultaneous goals. Each goal reuses its notification so unanswered prompts do not accumulate. Delayed wake-ups process only the latest eligible prompt inside the selected window. Reboot, app updates and time changes trigger rescheduling.

Android can delay reminders when exact alarms are unavailable or battery restrictions apply. Open the app again after a force stop. After a reboot, unlock the phone to make local data available. Some manufacturers restrict third-party lock-screen images.

On POCO or Xiaomi devices, check **Settings → Apps → Permissions → Background autostart** and the app’s battery settings if reminders arrive late. If wallpaper rotation replaces the image, disable Wallpaper Carousel or Glance and use **Refresh now**. Menu names vary by version.

## Build and test

Requires Android 8.0 or newer. The source uses Java and the Android framework with no external runtime libraries.

For Android Studio or Gradle, use JDK 17, Android SDK 35 and build tools 35.0.0. The first Gradle build may download the toolchain.

```sh
./gradlew :app:assembleDebug
```

The debug package has a separate application ID and can coexist with the release. For a standalone build without Gradle downloads, install JDK 17, the SDK components above, Bash and zip, then set ANDROID_HOME and run the commands below.

```sh
./tools/test.sh
./tools/build-local.sh
```

The checks exercise daily and interval resets, boundary times, late wake-ups, weekdays, full-day reminders, and wallpaper layouts. The desktop previews appear in `app/build/checks`. The offline build creates `app/build/standalone/GoalPulse-unsigned.apk`. Sign it with Android Studio or apksigner before installing. Keep your signing key and password private and reuse the same key for updates.

### Device checks

- Set both examples a few minutes ahead. Lock the phone and verify that both prompts arrive.
- Reply to the journal and mark the daily goal done. Check that both states change on the wallpaper, then verify the journal resets at the next interval.
- Try **Undo**, pause a goal, and confirm the wallpaper changes. Check that your home wallpaper stays intact.
- Restart, unlock the device and confirm the next reminder arrives without reopening GoalPulse.

[Android alarm scheduling](https://developer.android.com/develop/background-work/services/alarms) · [WallpaperManager](https://developer.android.com/reference/android/app/WallpaperManager) · [Notification permission](https://developer.android.com/develop/ui/views/notifications/notification-permission)
