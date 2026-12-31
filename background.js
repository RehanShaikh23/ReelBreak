// All writes go through this worker so open Instagram tabs cannot overwrite
// one another's counts or race with a reset in the popup.
const defaults = {
  scrollCount: 0,
  todayCount: 0,
  todayDate: "",
  threshold: 10,
  memeLanguage: "both",
  isPaused: false,
  lastMemeId: "",
  playedMemeIds: []
};

function localDate() {
  const now = new Date();
  return [now.getFullYear(), now.getMonth() + 1, now.getDate()].join("-");
}

let templates;
async function pickMeme(state) {
  if (!templates) {
    const response = await fetch(chrome.runtime.getURL("memes.json"));
    templates = await response.json();
  }
  const eligible = templates.filter(({ lang }) =>
    state.memeLanguage === "both" || lang === state.memeLanguage
  );
  const played = new Set(state.playedMemeIds);
  let pool = eligible.filter(({ id }) => !played.has(id));
  if (!pool.length) {
    // Start the next cycle only for the selected language. A language change
    // should preserve the other language's progress.
    for (const { id } of eligible) played.delete(id);
    pool = eligible;
  }
  if (pool.length > 1) pool = pool.filter(({ id }) => id !== state.lastMemeId);
  const meme = pool[Math.floor(Math.random() * pool.length)];
  played.add(meme.id);
  state.playedMemeIds = [...played];
  state.lastMemeId = meme.id;
  return meme;
}

async function handle(message, sender) {
  if (message.type === "closeTab" && sender.tab?.id != null) {
    await chrome.tabs.remove(sender.tab.id);
    return {};
  }

  const saved = await chrome.storage.local.get(Object.keys(defaults));
  const state = { ...defaults, ...saved };
  const today = localDate();
  if (state.todayDate !== today) {
    state.todayDate = today;
    state.todayCount = 0;
  }

  let meme;
  let counted = false;
  switch (message.type) {
    case "read":
      break;
    case "count":
      if (state.isPaused) break;
      counted = true;
      state.scrollCount++;
      state.todayCount++;
      if (state.scrollCount > 0 && state.scrollCount % state.threshold === 0) {
        meme = await pickMeme(state);
      }
      break;
    case "preview":
      meme = await pickMeme(state);
      break;
    case "togglePause":
      state.isPaused = !state.isPaused;
      break;
    case "reset":
      state.scrollCount = 0;
      if (message.includeToday) state.todayCount = 0;
      break;
    case "threshold":
      if (Number.isInteger(message.value)) {
        state.threshold = Math.min(50, Math.max(3, message.value));
      }
      break;
    case "language":
      if (["indian", "english", "both"].includes(message.value)) {
        state.memeLanguage = message.value;
      }
      break;
    default:
      throw new Error("Unknown ReelBreak action");
  }

  const updates = Object.fromEntries(
    Object.entries(state).filter(([key, value]) => saved[key] !== value)
  );
  if (Object.keys(updates).length) await chrome.storage.local.set(updates);
  return { state, counted, meme };
}

let queue = Promise.resolve();
chrome.runtime.onMessage.addListener((message, sender, sendResponse) => {
  const result = queue.then(() => handle(message, sender));
  queue = result.catch(() => {});
  result.then(sendResponse, error => {
    console.error("ReelBreak", error);
    sendResponse({ error: true });
  });
  return true;
});
