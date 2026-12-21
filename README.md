# OrbitFeed

An Android and iPhone home screen widget for following public X accounts. Put up to six accounts in a feed and give each author a different list of keywords. Matching posts get a red outline, even in the combined timeline.

**[Download the signed Android APK](https://github.com/AlexiAxAxA/OrbitFeed/releases/download/v1/OrbitFeed-1.apk)** · [Release notes and SHA-256](https://github.com/AlexiAxAxA/OrbitFeed/releases/latest) · [iPhone project](#iphone) · English

## Account picker and refresh

Tap **Accounts ▾** to jump to one author or return to **All accounts**. Pull down in the app to reveal the animated gradient **new** strip. On Android, hold it open for two seconds and release to request fresh posts. On the Android home screen, tap **Accounts ▾** to open the picker inside the widget. Slowly pull down on the newest post so the **new** area takes at least two seconds to open. With one account, the name replaces the picker and **X All** is hidden. On iPhone, use the refresh arrow.

<p>
  <img src="docs/pull.png" height="420" alt="Android pull down gesture showing the gradient new loader">
  <img src="docs/accounts.png" height="420" alt="Android emulator showing the quick account selector">
  <img src="docs/edge.png" height="420" alt="Android home screen widget showing new above the first post">
  <img src="docs/iphone.png" height="420" alt="iPhone simulator showing the animated new indicator and a WidgetKit layout with sample posts">
</p>

The Android 15 emulator shows the in-app gesture, inline widget picker and pull above the first post. The iPhone simulator shows an in-app preview of the widget with fictional posts.

![OrbitFeed illustrated guide showing the author selector, media preview, red keyword outline and setup steps](docs/overview.svg)

## iPhone

**[Download the Xcode project](https://github.com/AlexiAxAxA/OrbitFeed/releases/download/v1/OrbitFeed-iPhone-Xcode.zip)** · iOS 18+ · SwiftUI and WidgetKit

OrbitFeed for iPhone includes a companion app and medium and large widgets. The ZIP contains source and an Xcode project. Installation on a physical iPhone requires a Mac, Xcode and Apple signing with App Groups. This release has no App Store or TestFlight build.

1. Unzip the project and open `OrbitFeed.xcodeproj`. For a simulator, choose the OrbitFeed scheme and an iPhone running iOS 18 or later.
2. For a device, change the project build setting `ORBIT_ID` to a unique reverse-domain identifier and select your signing team for both targets. Enable the same App Group named `group.<ORBIT_ID>` for the app and widget. The extension adds `.widget` to your app identifier.
3. Run OrbitFeed, tap **+**, enter an X handle and tap **Add**. Set comma-separated keywords and tap **Save**.
4. Add OrbitFeed from the iPhone widget gallery. Tap the account name to choose an author or **Show all**. Tap the refresh arrow for an update. Medium shows one post and large shows up to three. Tap a post to open it on X.
5. In the app, pull down at the top and release to refresh. The animated **new** strip appears during the gesture and the request. The iPhone app and widgets share a single feed and the selected author. Photos appear in the app, while the widget uses a compact text layout.

To generate the project from this repository, install XcodeGen and run `cd ios && xcodegen generate`. The [iPhone workflow](.github/workflows/iphone.yml) builds both targets and checks the account intents with fictional data. The widget requests an hourly timeline. iOS determines the actual update time.

## Android setup

1. Download the APK on your Android device, open it and follow the installer prompts.
2. Open **OrbitFeed → Create a feed**. Type an X handle or profile URL and tap **＋**. Repeat for each account.
3. Tap **Words** beside an account. For example, enter `reset, resets, new model, rolling out`. The match ignores case and respects word boundaries, so `new` won't match `news`. Each entry works independently.
4. Choose a refresh interval and tap **Load**. You can also choose **Manual only**.
5. Tap **Add to home screen**. If your launcher doesn't offer direct pinning, long-press the home screen and choose **Widgets → OrbitFeed**. The most recently selected feed is used for a new widget.

Use **Feeds → New feed** to create separate widgets for different topics. To remove an account, tap **＋**, then **×** beside its handle and **Save**.

## Android controls

| Action | Home screen | Inside OrbitFeed |
| --- | --- | --- |
| Switch accounts | Tap Accounts ▾ or the author name, or use ‹ and › | Open Accounts ▾ or swipe through names |
| See the combined timeline | Tap All | Accounts ▾ → All accounts |
| Refresh | Take at least two seconds to pull **new** fully into view | Pull down until the **new** strip opens, hold for two seconds, then release. You can also tap the date |
| View media | Tap a post to open the original | Swipe sideways on a multi-photo preview |
| Edit accounts and words | Tap ＋ | Tap ＋ |

On Android, the timestamp shows the last successful update. Home screen widgets cannot observe a finger release. OrbitFeed uses the time between the launcher loading the two edges of the pull area. The interval must be 2–7 seconds. Quick swipes and stale requests are ignored. Pull requests are limited to one every 30 seconds per feed. The animation stops even if the network is unavailable.

The gesture is experimental. The widget starts with a regular newest-first list and only enables the pull area when the launcher reports the top post in position. Feeds with fewer than four posts and launchers that preload the pull area keep the regular list. The Android 11 emulator loaded both edges together, so OrbitFeed switched to the regular list. Use the app to refresh in those cases.

Posts appear newest first. The reader keeps up to 16 posts per author and shows up to 750 characters per post. The widget limits image previews to keep updates small. Tap a post for the full text or video. Videos never autoplay in the widget.

## Data and privacy

OrbitFeed is an independent reader with no affiliation with X. It uses public RSS feeds provided by **nitter.netbub.com**, falling back to **nitter.mizuki.st**. The requested account names are visible to these services. Profile photos and media previews load from **pbs.twimg.com**. Opening an original post sends its URL to your browser or X app.

Public RSS access can break, lag behind X or omit posts. Private accounts are unsupported. Replies and reposts are filtered where identifiable. A highlighted post is a text match and cannot confirm the state of your personal account.

No login, X API key, notification access or analytics SDK is required. Feed settings, rules and saved posts stay in app storage. On Android, thumbnails use a shared local cache capped at about 16 MiB. Removing a feed doesn't immediately clear shared images. Clear the app cache in Android settings to remove them.

On Android, only pinned feeds schedule background refresh. Choose 30 minutes, 1 hour (default), 2 hours or 6 hours. Android schedules network work when the battery is not low and can defer updates. The Android app requests internet access, network state and permission to restore scheduled work across reboots.

## Android compatibility and validation

The APK targets API 36 and declares a minimum of API 28. Android 9–11 use a RemoteViewsService adapter. Android 12+ use RemoteCollectionItems. The layout requests a resizable 4×4 widget. Launcher grids and pinning support vary.

The release build passed JVM tests, APK signature verification and alignment checks. Both public RSS endpoints returned a sample feed during development. The [Android workflow](.github/workflows/android.yml) runs a separate emulator build with a disposable signing key. Physical device compatibility and battery consumption still need field testing.

## Build Android locally

Use Python 3.10+, JDK 21, Android SDK Build Tools 36.0.0 and an installed SDK platform with API 36 or newer. Set `JAVA_HOME` and `ANDROID_HOME` to the corresponding installation directories. The build defaults to `android-36`. For the release build the installed platform folder was `android-37.0`.

```sh
export ANDROID_PLATFORM=android-37.0
python3 build.py
```

On Windows PowerShell, set `$env:ANDROID_PLATFORM = "android-37.0"` if using that platform and run `python -X utf8 build.py`.

The script compiles sources, runs the checks in [CoreTest](tests/CoreTest.java), packages the APK and verifies its signature. It generates a local signing identity in `.signing/` on first use. Keep this directory private and backed up. A local build has a different signature from the published release. Output is written to `dist/OrbitFeed-1.apk`.

## Credits

The animated **new** strip adapts a Uiverse loader by SelfMadeSystem. See [third-party notices](THIRD_PARTY_NOTICES.md).
