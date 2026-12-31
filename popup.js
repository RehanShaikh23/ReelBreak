"use strict";

const tracking = document.querySelector("#tracking");
const slider = document.querySelector("#threshold");
const interval = document.querySelector("#interval");
const languages = document.querySelectorAll('[name="language"]');
const test = document.querySelector("#test");
const message = document.querySelector("#message");
const next = document.querySelector("#next");
const state = {};

function notify(text) {
  message.textContent = text;
  message.hidden = !text;
}

function showInterval() {
  const value = slider.valueAsNumber;
  const percentage = (value - slider.min) / (slider.max - slider.min);
  slider.style.setProperty("--filled", `${percentage * 100}%`);
  interval.value = `${value} Reels`;
  slider.setAttribute("aria-valuetext", interval.value);
  if (state.isPaused) {
    next.textContent = "Tracking paused";
  } else {
    const left = value - (state.scrollCount % value);
    const emphasis = document.createElement("strong");
    emphasis.textContent = `${left} ${left === 1 ? "Reel" : "Reels"}`;
    next.replaceChildren("Next break in ", emphasis);
  }
}

function render() {
  tracking.setAttribute("aria-checked", String(!state.isPaused));
  document.querySelector("#status").textContent = state.isPaused ? "Paused" : "Tracking";
  document.querySelector("#today").value = state.todayCount.toLocaleString();
  document.querySelector(".stats").classList.toggle("large", state.todayCount >= 1000);
  if (!slider.matches(":active")) slider.value = state.threshold;
  showInterval();
  for (const input of languages) input.checked = input.value === state.memeLanguage;
}

async function update(type, options = {}) {
  try {
    const result = await chrome.runtime.sendMessage({ type, ...options });
    if (!result?.state) throw new Error("Storage unavailable");
    Object.assign(state, result.state);
    render();
  } catch {
    notify("Couldn’t save settings. Reopen ReelBreak to try again.");
  }
}

chrome.storage.onChanged.addListener((changes, area) => {
  if (area !== "local" || !state.threshold) return;
  for (const [key, change] of Object.entries(changes)) state[key] = change.newValue;
  render();
});

slider.addEventListener("input", showInterval);
slider.addEventListener("change", () => update("threshold", { value: slider.valueAsNumber }));
for (const input of languages) {
  input.addEventListener("change", () => update("language", { value: input.value }));
}
tracking.addEventListener("click", () => update("togglePause"));
document.querySelector("#reset").addEventListener("click", () => update("reset", { includeToday: true }));

test.addEventListener("click", async () => {
  test.disabled = true;
  notify("");
  try {
    // Chrome provides the active tab ID without the broad "tabs" permission.
    const [tab] = await chrome.tabs.query({ active: true, currentWindow: true });
    const response = await chrome.tabs.sendMessage(tab.id, { type: "testMeme" });
    if (!response?.shown) throw new Error("No preview");
    window.close();
  } catch {
    notify("Open Instagram in this tab to test a video meme. If it’s already open, reload it once.");
  } finally {
    test.disabled = false;
  }
});

function refreshDay() {
  update("read");
  const midnight = new Date();
  midnight.setHours(24, 0, 0, 0);
  setTimeout(refreshDay, Math.max(100, midnight.getTime() - Date.now()));
}
refreshDay();
