(() => {
  "use strict";

  const COOLDOWN = 500;
  const REELS_PATH = /^\/reels(?:\/([^/]+))?\/?$/;
  const url = path => chrome.runtime.getURL(path);
  const events = new AbortController();
  const listen = (target, type, action, options = {}) =>
    target.addEventListener(type, action, { ...options, signal: events.signal });
  const state = {};
  let lastPath;
  let lastReelId;
  let currentId;
  // On /reels/ the restored video can arrive well after the first route check.
  let restoringReel = REELS_PATH.test(location.pathname) &&
    performance.getEntriesByType("navigation")[0]?.type === "reload";
  let lastCountedAt = -Infinity;
  let cooldownTimer;
  let videoTimer;
  let resumeVideo;
  let pendingBreak = null;

  function element(tag, className, text) {
    const node = document.createElement(tag);
    node.className = className;
    if (text) node.textContent = text;
    return node;
  }

  // Keep Instagram styles, element IDs and keyboard shortcuts out of the controls.
  const host = element("div", "");
  host.id = "reelbreak-root";
  host.hidden = true;
  const root = host.attachShadow({ mode: "closed" });
  const style = document.createElement("link");
  style.rel = "stylesheet";
  style.href = url("content.css");
  style.onload = () => { host.hidden = false; };

  const notch = element("div", "notch");
  const toggle = element("button", "summary");
  toggle.setAttribute("aria-expanded", "false");
  toggle.setAttribute("aria-controls", "quick");
  const dot = element("span", "dot");
  const counter = element("span", "counter");
  counter.setAttribute("aria-live", "polite");
  const track = element("span", "track");
  const fill = element("span", "fill");
  track.append(fill);
  toggle.append(dot, counter, track, element("span", "chevron"));

  const quick = element("div", "quick");
  quick.id = "quick";
  quick.inert = true;
  const controls = element("div", "controls");
  const reset = element("button", "reset", "Reset count");
  reset.title = "Restart the streak and keep today’s total";
  const pause = element("button", "pause");
  controls.append(reset, pause);
  quick.append(controls);
  notch.append(toggle, quick);

  const dialog = element("dialog", "break");
  dialog.setAttribute("aria-labelledby", "caption");
  dialog.setAttribute("aria-describedby", "streak");
  const brand = element("div", "brand");
  const logo = element("img", "logo");
  logo.src = url("icons/48.png");
  logo.alt = "";
  const preview = element("span", "preview", "Preview");
  brand.append(logo, "ReelBreak", preview);
  const player = element("div", "player");
  const clip = element("video", "meme");
  clip.playsInline = true;
  clip.controls = true;
  clip.disablePictureInPicture = true;
  clip.setAttribute("aria-describedby", "caption");
  const playButton = element("button", "play-clip");
  playButton.hidden = true;
  player.append(clip, playButton);
  let playAttempt = 0;
  let resumeClip = false;
  const badge = element("p", "streak");
  badge.id = "streak";
  const caption = element("h2", "caption");
  caption.id = "caption";
  const proceed = element("button", "proceed", "Close & Continue");
  proceed.autofocus = true;
  const done = element("button", "done", "I'm Done (Close Tab)");
  dialog.append(brand, player, badge, caption, proceed, done);
  root.append(style, notch, dialog);
  document.documentElement.append(host);

  async function request(type) {
    try {
      const result = await chrome.runtime.sendMessage({ type });
      if (!result?.state) throw new Error("No response from ReelBreak");
      return result;
    } catch (error) {
      if (!chrome.runtime.id) dispose();
      else console.warn("ReelBreak:", error.message);
      return null;
    }
  }

  function expand(open) {
    notch.classList.toggle("expanded", open);
    toggle.setAttribute("aria-expanded", String(open));
    quick.inert = !open;
  }

  function render() {
    const { scrollCount, threshold, isPaused } = state;
    // Keep the completed interval full until the next Reel starts a new one.
    const count = scrollCount ? ((scrollCount - 1) % threshold) + 1 : 0;
    const ratio = count / threshold;
    notch.dataset.level = isPaused ? "paused" : ratio >= .9 ? "red" : ratio >= .7 ? "amber" : "green";
    counter.textContent = `${count} / ${threshold}`;
    fill.style.transform = `scaleX(${ratio})`;
    pause.textContent = isPaused ? "Resume" : "Pause";
    toggle.setAttribute("aria-label",
      `ReelBreak${isPaused ? " paused" : ""}, ${count} of ${threshold} Reels. Quick controls`);
    toggle.title = isPaused ? "Tracking paused · Quick controls" : "ReelBreak · Quick controls";
  }

  function bounce() {
    if (matchMedia("(prefers-reduced-motion: reduce)").matches) return;
    notch.animate(
      [1, 1.12, .97, 1.02, 1].map(scale => ({ transform: `scale(${scale})` })),
      { duration: 410, easing: "ease-out" }
    );
  }

  listen(toggle, "click", () => expand(quick.inert));
  listen(reset, "click", () => request("reset"));
  listen(pause, "click", () => request("togglePause"));
  listen(document, "pointerdown", event => {
    if (event.target !== host && !quick.inert) expand(false);
  }, { capture: true });
  listen(root, "keydown", event => {
    event.stopPropagation();
    if (event.key === "Escape" && !dialog.open) {
      expand(false);
      toggle.focus();
    }
  });
  listen(root, "keyup", event => event.stopPropagation());

  // Reels often has several preloaded videos. Pick the one actually in view.
  function visibleVideo() {
    let best;
    let bestScore = 0;
    for (const video of document.querySelectorAll("video")) {
      const box = video.getBoundingClientRect();
      const width = Math.min(innerWidth, box.right) - Math.max(0, box.left);
      const height = Math.min(innerHeight, box.bottom) - Math.max(0, box.top);
      if (width <= 0 || height <= 0) continue;
      const score = width * height * (video.paused ? 1 : 1.5);
      if (score > bestScore) {
        bestScore = score;
        best = video;
      }
    }
    return best;
  }

  function pauseVideo(video) {
    if (video && !video.paused) {
      resumeVideo = video;
      video.pause();
    }
  }

  function offerPlayback(label) {
    playButton.textContent = label;
    playButton.hidden = false;
  }

  async function playClip() {
    const attempt = ++playAttempt;
    resumeClip = document.hidden;
    if (resumeClip) return;
    try {
      await clip.play();
    } catch (error) {
      // Discard promises from a closed, replaced, or backgrounded video.
      if (attempt !== playAttempt || error.name === "AbortError") return;
      if (error.name !== "NotAllowedError") {
        offerPlayback("Retry video");
        return;
      }
      // A scroll alone may not grant permission to autoplay audible media.
      offerPlayback("Play with sound");
      if (!clip.muted) {
        clip.muted = true;
        playClip();
      }
    }
  }

  listen(playButton, "click", () => {
    playButton.hidden = true;
    if (clip.error) clip.load();
    clip.currentTime = 0;
    clip.muted = false;
    if (clip.volume === 0) clip.volume = 1;
    playClip();
  });
  listen(clip, "volumechange", () => {
    if (!clip.muted && !clip.error) playButton.hidden = true;
  });
  listen(clip, "error", () => {
    if (dialog.open && clip.error) offerPlayback("Retry video");
  });

  function stopClip() {
    playAttempt++;
    resumeClip = false;
    clip.pause();
    clip.removeAttribute("src");
    clip.load();
    playButton.hidden = true;
  }

  function showBreak({ meme, state: snapshot }, isTest) {
    clearTimeout(cooldownTimer);
    expand(false);
    preview.hidden = !isTest;
    const count = snapshot.scrollCount;
    badge.textContent = `You've scrolled ${count} ${count === 1 ? "Reel" : "Reels"}`;
    caption.textContent = meme.caption;
    if (dialog.open) stopClip();
    pauseVideo(visibleVideo());
    clip.setAttribute("aria-label", meme.title);
    clip.style.aspectRatio = `${meme.width} / ${meme.height}`;
    clip.muted = false;
    clip.src = url(meme.videoUrl);
    if (!dialog.open) dialog.showModal();
    playClip();
  }

  function dismiss(resume) {
    if (!dialog.open) return;
    stopClip();
    dialog.close();
    const video = resumeVideo;
    resumeVideo = null;
    if (resume && video?.isConnected && visibleVideo() === video) {
      video.play().catch(() => {}); // Respect autoplay policy.
    }
  }

  listen(proceed, "click", () => dismiss(true));
  listen(dialog, "cancel", event => {
    event.preventDefault();
    dismiss(true);
  });
  listen(dialog, "wheel", event => {
    if (dialog.scrollHeight <= dialog.clientHeight) event.preventDefault();
  }, { passive: false });
  listen(done, "click", event => {
    if (!event.isTrusted) return;
    stopClip();
    chrome.runtime.sendMessage({ type: "closeTab" })
      .then(result => {
        if (result?.error) location.assign("https://www.instagram.com/");
      })
      .catch(() => location.assign("https://www.instagram.com/"));
  });

  async function countReel(id) {
    if (document.hidden || dialog.open || state.isPaused || currentId !== id || lastReelId === id) return;
    lastReelId = id;
    lastCountedAt = performance.now();
    const result = await request("count");
    if (!result?.counted || !REELS_PATH.test(location.pathname)) return;
    bounce();
    if (result.meme) {
      if (document.hidden) pendingBreak = result;
      else showBreak(result, false);
    }
  }

  function observeReel(id, skip = false) {
    if (!id || currentId === id) return;
    clearTimeout(cooldownTimer);
    currentId = id;
    if (restoringReel || skip || state.isPaused || dialog.open) {
      restoringReel = false;
      lastReelId = id;
      return;
    }
    // Keep only the final destination of a rapid swipe through several Reels.
    if (performance.now() - lastCountedAt < COOLDOWN) {
      cooldownTimer = setTimeout(() => countReel(id), COOLDOWN);
    } else {
      countReel(id);
    }
  }

  // On the bare /reels feed wait for the permalink or a settled playing video.
  // Never infer a transition from a changing video src on an ID-based URL.
  function sampleFeed() {
    clearTimeout(videoTimer);
    if (!state.threshold || !/^\/reels\/?$/.test(location.pathname) || document.hidden) return;
    videoTimer = setTimeout(() => {
      const video = visibleVideo();
      if (!video || video.paused || document.hidden || location.pathname !== lastPath) return;
      const post = video.closest("article, [role='article']");
      const link = post?.querySelector('a[href^="/reel/"], a[href^="/reels/"]');
      const id = link?.pathname.match(/^\/reels?\/([^/]+)/)?.[1];
      if (id) observeReel(id, currentId === "media:" + video.currentSrc);
      else if (video.currentSrc) observeReel("media:" + video.currentSrc);
    }, COOLDOWN);
  }

  function syncPath() {
    if (document.hidden || !state.threshold) return;
    const path = location.pathname;
    if (path === lastPath) return;
    lastPath = path;
    clearTimeout(videoTimer);
    clearTimeout(cooldownTimer);
    const route = REELS_PATH.exec(path);
    notch.classList.toggle("visible", Boolean(route));
    notch.inert = !route;
    if (!route) {
      currentId = null;
      restoringReel = false;
      pendingBreak = null;
      expand(false);
      dismiss(false);
    } else if (route[1]) {
      const sameVideo = currentId?.startsWith("media:") &&
        currentId === "media:" + visibleVideo()?.currentSrc;
      observeReel(route[1], sameVideo);
    } else {
      sampleFeed();
    }
  }

  listen(document, "play", event => {
    if (!(event.target instanceof HTMLVideoElement)) return;
    if (dialog.open && visibleVideo() === event.target) pauseVideo(event.target);
    else sampleFeed();
  }, { capture: true });
  listen(document, "scrollend", sampleFeed, { capture: true });
  listen(window, "popstate", syncPath);
  listen(window, "pageshow", syncPath);
  if (window.navigation) listen(window.navigation, "currententrychange", syncPath);
  listen(document, "visibilitychange", () => {
    if (document.hidden) {
      if (dialog.open && !clip.paused) {
        playAttempt++;
        resumeClip = true;
        clip.pause();
      }
      return;
    }
    syncPath();
    if (pendingBreak) {
      showBreak(pendingBreak, false);
      pendingBreak = null;
    } else if (dialog.open && resumeClip) playClip();
    sampleFeed();
  });
  const observer = new MutationObserver(() => {
    if (location.pathname !== lastPath) syncPath();
  });
  observer.observe(document.documentElement, { childList: true, subtree: true });
  // Catch silent history updates and remove stale UI after extension reloads.
  const watchdog = setInterval(() => {
    if (!chrome.runtime.id) dispose();
    else syncPath();
  }, 1000);

  function dispose() {
    events.abort();
    observer.disconnect();
    clearInterval(watchdog);
    clearTimeout(cooldownTimer);
    clearTimeout(videoTimer);
    dismiss(true);
    host.remove();
  }

  chrome.storage.onChanged.addListener((changes, area) => {
    if (area !== "local" || !state.threshold) return;
    for (const [key, change] of Object.entries(changes)) state[key] = change.newValue;
    if (changes.isPaused || changes.scrollCount?.newValue === 0) {
      clearTimeout(cooldownTimer);
      lastReelId = currentId;
      pendingBreak = null;
      if (dialog.open && preview.hidden) dismiss(true);
    }
    render();
  });
  chrome.runtime.onMessage.addListener((message, sender, respond) => {
    if (message.type !== "testMeme") return;
    request("preview").then(result => {
      if (result?.meme) showBreak(result, true);
      respond({ shown: Boolean(result?.meme) });
    });
    return true;
  });
  request("read").then(result => {
    if (!result) return;
    Object.assign(state, result.state);
    render();
    syncPath();
  });
})();
