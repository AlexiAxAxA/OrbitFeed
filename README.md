# OrbitFeed

A standalone, resizable Android widget for following public X accounts. Put up to six accounts in a feed and give each author a different list of keywords. Matching posts get a red outline, even in the combined timeline.

**[Download the signed Android APK](https://github.com/AlexiAxAxA/OrbitFeed/releases/download/v1.0.0/OrbitFeed-1.0.0.apk)** · [Release notes and SHA-256](https://github.com/AlexiAxAxA/OrbitFeed/releases/latest) · Android 9+ · English

![OrbitFeed illustrated guide showing the author selector, media preview, red keyword outline and setup steps](docs/overview.svg)

## Set up your first feed

1. Download the APK on your Android device, open it and follow the installer prompts.
2. Open **OrbitFeed → Create a feed**. Type an X handle or profile URL and tap **＋**. Repeat for each account.
3. Tap **Words** beside an account. For example, enter `reset, resets, new model, rolling out`. The match ignores case and respects word boundaries, so `new` won't match `news`. Each entry works independently.
4. Choose a refresh interval and tap **Load**. You can also choose **Manual only**.
5. Tap **Add to home screen**. If your launcher doesn't offer direct pinning, long-press the home screen and choose **Widgets → OrbitFeed**. The most recently selected feed is used for a new widget.

Use **Feeds → New feed** to create separate widgets for different topics. To remove an account, tap **＋**, then **×** beside its handle and **Save**.

## Reading posts

| Action | Home screen | Inside OrbitFeed |
| --- | --- | --- |
| Switch accounts | Tap ‹ or › | Scroll the author strip and tap a name |
| See the combined timeline | Tap All | Tap All |
| Refresh | Tap the date at the top right | Pull down at the top, pull up at the end, or tap the date |
| View media | Tap a post to open the original | Swipe sideways on a multi-photo preview |
| Edit accounts and words | Tap ＋ | Tap ＋ |

Posts appear newest first. The reader keeps up to 16 posts per author and shows up to 750 characters per post. The widget limits image previews to keep updates small. Tap a post for the full text or video. Videos never autoplay in the widget.

## Data and privacy

OrbitFeed is an independent reader with no affiliation with X. It uses public RSS feeds provided by **nitter.netbub.com**, falling back to **nitter.mizuki.st**. The requested account names are visible to these services. Profile photos and media previews load from **pbs.twimg.com**. Opening an original post sends its URL to your browser or X app.

Public RSS access can break, lag behind X or omit posts. Private accounts are unsupported. Replies and reposts are filtered where identifiable. A highlighted post is a text match and cannot confirm the state of your personal account.

No login, X API key, notification access or analytics SDK is required. Feed settings, rules and saved posts stay in app storage. Thumbnails use a shared local cache capped at about 16 MiB. Removing a feed doesn't immediately clear shared images. Clear the app cache in Android settings to remove them.

Only pinned feeds schedule background refresh. Choose 30 minutes, 1 hour (default), 2 hours or 6 hours. Android schedules network work when the battery is not low and can defer updates. The app requests internet access, network state and permission to restore scheduled work across reboots.

## Compatibility and validation

The APK targets API 36 and declares a minimum of API 28. Android 9–11 use a RemoteViewsService adapter. Android 12+ use RemoteCollectionItems. The layout requests a resizable 4×4 widget. Launcher grids and pinning support vary.

The release build passed JVM tests, APK signature verification and alignment checks. Both public RSS endpoints returned a sample feed during development. This first standalone APK has not been tested on physical devices or emulators. Device compatibility and battery consumption still need field testing.

## Build locally

Use Python 3.10+, JDK 21, Android SDK Build Tools 36.0.0 and an installed SDK platform with API 36 or newer. Set `JAVA_HOME` and `ANDROID_HOME` to the corresponding installation directories. The build defaults to `android-36`. For the release build the installed platform folder was `android-37.0`.

```sh
export ANDROID_PLATFORM=android-37.0
python3 build.py
```

On Windows PowerShell, set `$env:ANDROID_PLATFORM = "android-37.0"` if using that platform and run `python -X utf8 build.py`.

The script compiles sources, runs the checks in [CoreTest](tests/CoreTest.java), packages the APK and verifies its signature. It generates a local signing identity in `.signing/` on first use. Keep this directory private and backed up. A local build has a different signature from the published release. Output is written to `dist/OrbitFeed-1.0.0.apk`.
