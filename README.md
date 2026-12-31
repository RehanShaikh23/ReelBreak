# ReelBreak

## Android preview

[Download the Android swipe counter](https://github.com/RehanShaikh23/ReelBreak/releases/tag/android-v0.1.0-preview.1) for Android 8.0 or newer. It shows a floating count over Instagram Reels with your permission. See the [setup and phone test guide](android/README.md). Meme playback is currently exclusive to the Chrome extension.

## Load in Chrome

1. Open `chrome://extensions` and turn on **Developer mode**.
2. Click **Load unpacked** and select the folder containing `manifest.json`. If using a ZIP, extract it first.
3. Open Instagram or refresh an existing Instagram tab. Pin ReelBreak from Chrome’s extensions menu for quick access.

No build step, API key, or installation command is required.

## Use it

- Open the toolbar popup to set a break every 3–50 Reels. The default is 10, with both Indian and English memes enabled.
- **Test Meme** plays the next clip on the active Instagram tab, even while tracking is paused. It advances the meme rotation and leaves the Reel counters unchanged.
- Each threshold triggers one random, previously unseen clip. **Both** cycles through all 100. **Indian** and **English** each cycle through 50. Changing languages keeps the viewing history. Once a selection runs out, its next cycle begins with a different clip from the one just played.
- ReelBreak pauses the visible Reel and tries to play the meme with sound. If Chrome blocks audible autoplay, the clip starts muted. Choose **Play with sound** to hear it from the beginning. The video plays once. Use its controls to pause, replay or adjust the volume.
- On `/reels` and `/reels/<id>`, click the notch to pause, resume, or restart the current streak. A quick reset preserves today’s total. **Reset** in the toolbar popup clears both counters.
- The first identified Reel counts once. The notch shows progress in the current interval. With a threshold of 10, Reel 11 displays 1 / 10 and Reel 20 triggers a break with a streak of 20.
- **Close & Continue** or **Escape** stops the meme and attempts to resume the previously playing Reel. **I'm Done (Close Tab)** closes the Instagram tab.

## Counting and storage

ReelBreak follows visible Instagram tabs, filters repeated IDs and applies a 500 ms cooldown. On the bare feed it looks for a permalink near the playing video and otherwise uses the video source. Detection depends on Instagram exposing a distinct ID or video source for each Reel.

The extension uses the `storage` permission. Its service worker serializes counter updates across tabs. Settings, counters, a local calendar date and the IDs of played memes stay in Chrome local storage. Instagram Reel IDs and video sources stay in memory on the page. Today's total starts over at local midnight. The streak continues until reset. Neither reset clears meme history.

## Assets

The collection includes 50 Indian memes with Hinglish captions and 50 English or nonverbal reaction memes with English captions. These are live-action clips from [MemesTube](https://memestube.co.in/) and [ClipKaboom](https://clipkaboom.com/). Each entry in [memes.json](memes.json) links to its source page. The captions are original ReelBreak jokes.

The clips retain their source audio. Longer videos were trimmed for short breaks and the audio levels were balanced. All media plays locally from WebM files with VP9 video and Opus audio. Source watermarks are preserved.

This copy is intended for personal use. The clips belong to their respective rights holders. Permission for publication, redistribution or Chrome Web Store release has not been verified.

To add a clip, place its WebM file in `memes/` and add an entry to [memes.json](memes.json) with a unique ID, language, title, caption, dimensions, source link and relative `videoUrl`. Reload the extension and refresh Instagram after changing files.

Public Sans is bundled under the [SIL Open Font License](fonts/OFL.txt). The extension icons are ready to use in four PNG sizes, with editable artwork in [icons/reelbreak.svg](icons/reelbreak.svg).
