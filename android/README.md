# ReelBreak for Android

ReelBreak counts swipes in the official Instagram Reels viewer on Android 8.0 or newer. Version 0.2 adds automatic video breaks and an in-app preview. The app packages the [same 100 local clips as the extension](../README.md#assets).

## Try it on a phone

1. Open the [Android preview](https://github.com/RehanShaikh23/ReelBreak/releases/tag/android-v0.2.0-preview.1) on your phone and find the APK under **Assets**. Only install a build you trust. If Android blocks installation, stop and see [installation issues](#installation-issues) below.
2. Open **ReelBreak** and tap **Test meme** for an immediate preview. It works before you grant accessibility access and leaves your swipe count unchanged. For automatic breaks, tap **Set up ReelBreak**. Review the disclosure. If you agree, turn on **ReelBreak** under **Accessibility → Installed apps** or **Downloaded apps**. Menu names vary by phone.
3. If the app is already installed but the service switch is unavailable, review [Google’s guidance on restricted settings](https://support.google.com/android/answer/12623953). Accessibility can expose sensitive information on your screen. Only grant access if you understand the permission and trust the build.
4. Return to ReelBreak. Look for **Active**. Turn on **Meme breaks** and set the slider to 3 swipes for a quick test. Read the number of swipes to the next meme. An upgrade keeps your previous count.
5. Tap **Open Instagram**, switch to the full-screen Reels tab and wait for the counter. Swipe to the next multiple of three, letting each Reel settle. A video should appear. Tap **Continue watching** to resume counting. Switching apps should close the break.
6. Reopen ReelBreak to check the total or tap **Turn off ReelBreak** to stop the service. You can also disable the service directly in Android settings.

## Meme breaks

Breaks are on by default every 10 swipes. Choose any interval from 3 to 50. The counter stays cumulative. For example, with 17 swipes at an interval of 10, the next break is at 20. Turn off **Meme breaks** to keep only the counter.

Choose **Indian**, **English** or **Both**. Automatic breaks and previews share one rotation. A clip plays once and can be paused, replayed or muted. When Android denies audio focus, the clip plays silently. Instagram controls its own underlying playback and may continue in the background. ReelBreak does not tap or pause Instagram on your behalf.

## Installation issues

**Play Protect mentions identity theft or financial fraud during installation.** Keep Play Protect enabled. [Google documents this warning](https://developers.google.com/android/play-protect/warning-dev-guidance) for apps downloaded through a browser, messenger or file manager that declare sensitive capabilities. ReelBreak uses an accessibility service to recognize Reel transitions. Re-signing or renaming a download does not remove that capability. The accessibility toggle only applies after installation.

For a test on your own development phone, use the [Android developer workflow](https://developer.android.com/studio/run/device) with a source checkout you trust. For distribution to testers, use [Google Play internal testing](https://support.google.com/googleplay/android-developer/answer/9845334) with a signed release bundle and the applicable accessibility declaration. If Android flags the app as harmful, stop the test and record the exact warning for review.

**A different installation error appears.** Report the full message, phone model and Android version. A package conflict, incompatible Android version and device management restriction each require a different fix.

## If the count looks wrong

After a test, look at **Detection check** for the furthest step reached since the last reset or service restart. When reporting a problem, include the phone model, Android and Instagram versions, that status, and the expected and observed counts. No screen recording or personal content is needed.

Instagram does not provide ReelBreak with a unique Reel identifier. The service checks for a large, visible Reels viewer using Instagram view IDs, then groups scroll and page selection events into swipes. Opening a viewer establishes a baseline. A page change in either direction counts. A series of very fast swipes can merge. When Android supplies no page index, the fallback uses scroll motion, which can count an incomplete swipe. Different Instagram builds may hide or rename the viewer or provide different scroll events. Instagram Lite and the browser are outside this preview.

## Privacy and permissions

Android accessibility access is powerful. This service requests window access to identify the viewer. It subscribes only to the official Instagram package, checks the active window package to remove overlays after leaving the app, and inspects Instagram view IDs, bounds and scroll metadata. It does not extract screen text or images, inject taps, or send data. Swipes pass through the small counter. During a break, the player accepts touches for its controls. The APK requests neither internet access nor the separate draw-over-other-apps permission.

Private preferences store consent, the count, meme settings and played meme IDs. Reset clears the count and keeps the clip rotation. The detection status stays in memory. No account, analytics SDK or server is involved.

## Build and test

Keep the repository’s `memes.json` and `memes/` beside the `android/` directory. Gradle copies only that catalog and the WebM clips into generated assets. Open `android/` in Android Studio or use JDK 17 or 21, Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` or use Android Studio’s local SDK configuration. From this directory on Windows run

```powershell
.\gradlew.bat testPreviewUnitTest lintPreview assemblePreview
```

On macOS or Linux use `./gradlew` with the same tasks. The result is `app/build/outputs/apk/preview/app-preview.apk`. The preview is non-debuggable and signed with the builder’s local Android debug key for testing. Different signing keys require uninstalling the previous preview before installing a local build, which clears its counter.

If a Windows test run reports a missing Robolectric JAR with `%20` in the cache path, use the existing Maven cache’s short path for that run.

```powershell
$cache = (New-Object -ComObject Scripting.FileSystemObject).GetFolder("$env:USERPROFILE\.m2\repository").ShortPath
$previous = $env:JAVA_TOOL_OPTIONS
try {
    $env:JAVA_TOOL_OPTIONS = "$previous -Dmaven.repo.local=$cache"
    .\gradlew.bat testPreviewUnitTest lintPreview assemblePreview
} finally {
    $env:JAVA_TOOL_OPTIONS = $previous
}
```

The tests cover the swipe state machine and simulate screens, swipe events and the overlay on Android 13 and 16. They cannot reproduce a device’s security verdict or Instagram’s live UI.

For a development test, open the project in Android Studio, select the **preview** build variant and choose your own authorized test device. Review the app and run it from source. Leave Play Protect enabled and stop if the phone reports a security block. A successful installation still requires separate consent in ReelBreak and the Android Accessibility settings.
