# ReelBreak for Android

The Android preview displays a floating swipe count over the official Instagram app on Android 8.0 or newer. This first build focuses on counting. The Chrome extension and its media are separate.

## Try it on a phone

1. Open the [Android preview](https://github.com/RehanShaikh23/ReelBreak/releases/tag/android-v0.1.0-preview.1) on your phone. Download the APK from **Assets** and open it to install. Only install a build you trust.
2. Open **ReelBreak** and tap **Set up ReelBreak**. Review the accessibility disclosure. If you agree, continue to Android settings and turn on **ReelBreak** under **Accessibility → Installed apps** or **Downloaded apps**. Menu names vary by phone.
3. Android may restrict accessibility for apps installed outside a store. If the switch is disabled, review [Google’s restricted settings guidance](https://support.google.com/android/answer/12623953). Only if you trust the APK and understand the permission, use **Settings → Apps → ReelBreak → ⋮ → Allow restricted settings**, then return to Accessibility.
4. Return to ReelBreak. Look for **Active**. Reset the count if needed and tap **Open Instagram**. Open the full-screen Reels tab and wait for the counter.
5. Swipe to the next Reel five times, allowing each one to settle. The counter should go from 0 to 5. Swipe back once to reach 6. Scroll the Home feed and switch apps. The counter should disappear and the total should stay at 6.
6. Reopen ReelBreak to check the total or tap **Turn off ReelBreak** to stop the service. You can also disable the service directly in Android settings.

## If the count looks wrong

After a test, look at **Detection check** for the furthest step reached since the last reset or service restart. When reporting a problem, include the phone model, Android and Instagram versions, that status, and the expected and observed counts. No screen recording or personal content is needed.

Instagram does not provide ReelBreak with a unique Reel identifier. The service checks for a large, visible Reels viewer using Instagram view IDs, then groups scroll and page selection events into swipes. Opening a viewer establishes a baseline. A page change in either direction counts. A series of very fast swipes can merge. When Android supplies no page index, the fallback uses scroll motion, which can count an incomplete swipe. Different Instagram builds may hide or rename the viewer or provide different scroll events. Instagram Lite and the browser are outside this preview.

## Privacy and permissions

Android accessibility access is powerful. This service requests window access to identify the viewer. It subscribes only to the official Instagram package, checks the active window package to remove its counter after leaving the app, and inspects Instagram view IDs, bounds and scroll metadata. It does not extract screen text or images, inject taps, or send data. The overlay is touch-through. The APK requests neither internet access nor the separate draw-over-other-apps permission.

Only the consent flag and total since reset are stored in private preferences. Reset clears the total. The detection status stays in memory. No account, analytics SDK or server is involved.

## Build and test

Open the `android` directory in Android Studio or use JDK 17 or 21, Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` or use Android Studio’s local SDK configuration. From this directory on Windows run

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

The tests cover the swipe state machine and simulated Android events and screens. A physical Instagram session is still needed to validate detection for your Instagram version.
