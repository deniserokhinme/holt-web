// Holt Web helper, background: finds the video a page plays, so the app can hand it to another
// player. Streaming players (hls.js, dash.js, …) give <video> a blob: address that no other app can
// open, but they download a playlist (.m3u8 / .mpd) first, and that one can be opened.
// What's found goes to the page's top frame (content.js), which tells the app.

const PLAYLISTS = {
  "application/vnd.apple.mpegurl": "hls",
  "application/x-mpegurl": "hls",
  "audio/mpegurl": "hls",
  "audio/x-mpegurl": "hls",
  "application/dash+xml": "dash",
};

// Sites whose video addresses only work inside their own player (pieces, signed per request).
// (A YouTube page itself goes to an app that opens its address: the app decides, not this list.)
const SKIP_HOSTS = /(^|\.)(googlevideo\.com|youtube\.com|ytimg\.com|doubleclick\.net)$/;

function kindOf(url, type) {
  type = (type || "").split(";")[0].trim().toLowerCase();
  if (PLAYLISTS[type]) return PLAYLISTS[type];
  const path = url.split(/[?#]/)[0].toLowerCase();
  if (path.endsWith(".m3u8")) return "hls";
  if (path.endsWith(".mpd")) return "dash";
  if (type.startsWith("video/") || /\.(mp4|m4v|webm|mkv|mov)$/.test(path)) return "file";
  return null;
}

function usable(url) {
  if (!/^https?:/i.test(url)) return false;
  try { return !SKIP_HOSTS.test(new URL(url).hostname); } catch (e) { return false; }
}

// A YouTube video embedded in another site: its own page address, which an app may open
// (the app checks that: see ExternalPlayer).
function youtubeId(url) {
  const m = url.match(/^https?:\/\/(?:www\.)?youtube(?:-nocookie)?\.com\/embed\/([\w-]{11})/);
  return m ? m[1] : null;
}

function send(tabId, url, kind) {
  browser.tabs.sendMessage(tabId, { type: "video-found", url, kind }, { frameId: 0 }).catch(() => {});
}

function report(tabId, url, kind) {
  if (tabId < 0 || !kind || !usable(url)) return;
  send(tabId, url, kind);
}

browser.webRequest.onHeadersReceived.addListener(
  (d) => {
    if (d.statusCode >= 400) return;
    if (d.type === "sub_frame") {
      const id = youtubeId(d.url);
      if (id && d.tabId >= 0) send(d.tabId, "https://www.youtube.com/watch?v=" + id, "link");
      return;
    }
    const header = (d.responseHeaders || []).find((h) => h.name.toLowerCase() === "content-type");
    report(d.tabId, d.url, kindOf(d.url, header && header.value));
  },
  { urls: ["<all_urls>"], types: ["media", "xmlhttprequest", "other", "sub_frame"] },
  ["responseHeaders"],
);

browser.runtime.onMessage.addListener((m, sender) => {
  const tabId = sender.tab ? sender.tab.id : -1;
  if (tabId < 0) return;
  if (m.type === "video-element") {
    // A <video> in any frame: the page has a video (an app may open the page); its address, if real.
    browser.tabs.sendMessage(tabId, { type: "has-video" }, { frameId: 0 }).catch(() => {});
    if (m.url) report(tabId, m.url, kindOf(m.url, "") || "file");
  } else if (m.type === "pause-all") {
    // The video goes to another player: stop it here, in every frame.
    browser.tabs.sendMessage(tabId, { type: "pause" }).catch(() => {});
  } else if (m.type === "media") {
    // The remote plays / pauses / seeks a video. Every frame says what it has (video.js), and
    // only the best one gets the command: a player and its ad are often in different frames.
    // Commands that come while the frames are asked go to the same one, all in order ("seekTo"
    // then "play": neither may be lost); only a question still waiting ("state") is dropped,
    // as every command answers it.
    const old = probes.get(tabId);
    if (old) {
      old.list = old.list.filter((w) => w.action !== "state");
      old.list.push(m);
      return;
    }
    const probe = { id: ++probeSeq, best: null, list: [m] };
    probe.timer = setTimeout(() => finishProbe(tabId, probe), 200);
    probes.set(tabId, probe);
    browser.tabs.sendMessage(tabId, { type: "media-probe", id: probe.id, full: !!m.full }).catch(() => {});
  } else if (m.type === "media-candidate") {
    const probe = probes.get(tabId);
    if (probe && probe.id === m.id && (!probe.best || m.score > probe.best.score)) {
      probe.best = { score: m.score, frameId: sender.frameId };
    }
  } else if (m.type === "media-state") {
    clearTimeout(mediaWait.get(tabId));
    mediaWait.delete(tabId);
    browser.tabs.sendMessage(tabId, m, { frameId: 0 }).catch(() => {});
  } else if (m.type === "video-progress") {
    // Continue watching: the app hears it from the top frame; "resume" goes back to this frame.
    progressFrames.set(tabId, sender.frameId);
    browser.tabs.sendMessage(tabId, m, { frameId: 0 }).catch(() => {});
  } else if (m.type === "resume") {
    const frameId = progressFrames.get(tabId);
    if (frameId !== undefined) {
      browser.tabs.sendMessage(tabId, { type: "resume", time: m.time }, { frameId }).catch(() => {});
    }
  }
});

// The frame whose video last reported its progress, per tab.
const progressFrames = new Map();

const probes = new Map();
let probeSeq = 0;
const mediaWait = new Map();

// A closed tab: nothing is kept for it.
browser.tabs.onRemoved?.addListener((tabId) => {
  progressFrames.delete(tabId);
  const probe = probes.get(tabId);
  if (probe) clearTimeout(probe.timer);
  probes.delete(tabId);
  clearTimeout(mediaWait.get(tabId));
  mediaWait.delete(tabId);
});

// No frame with a video (or its answer never comes): the app hears "none".
function noMedia(tabId) {
  browser.tabs.sendMessage(tabId, { type: "media-state", none: true }, { frameId: 0 }).catch(() => {});
}

function finishProbe(tabId, probe) {
  if (probes.get(tabId) === probe) probes.delete(tabId);
  if (!probe.best) return noMedia(tabId);
  clearTimeout(mediaWait.get(tabId));
  mediaWait.set(tabId, setTimeout(() => { mediaWait.delete(tabId); noMedia(tabId); }, 600));
  for (const m of probe.list) {
    browser.tabs.sendMessage(
      tabId,
      { type: "media", action: m.action, delta: m.delta, full: !!m.full },
      { frameId: probe.best.frameId },
    ).catch(() => {});
  }
}
