// Holt Web helper, every frame: reports that the page has a video, with its address when it's a
// real one (not blob:), pauses videos when the app hands the video to another app, and plays,
// pauses or seeks a video for the remote: the full-screen one, or (Video controls on a normal
// page) the one on screen that plays, e.g. an ad over the player's own buttons.
(() => {
  function check(e) {
    const v = e.target;
    if (!(v instanceof HTMLVideoElement)) return;
    const src = v.currentSrc || v.src || "";
    const url = /^https?:/i.test(src) ? src : "";
    browser.runtime.sendMessage({ type: "video-element", url }).catch(() => {});
  }

  // Media events don't bubble, but capture sees them.
  document.addEventListener("loadedmetadata", check, true);
  document.addEventListener("play", check, true);

  // The video this frame shows full screen: the full-screen element itself, or its biggest video.
  // A frame whose full-screen element is an iframe leaves it to that frame.
  function fullScreenVideo() {
    const el = document.fullscreenElement;
    if (!el || el.tagName === "IFRAME" || el.tagName === "FRAME") return null;
    if (el instanceof HTMLVideoElement) return el;
    let best = null;
    let area = 0;
    for (const v of el.querySelectorAll("video")) {
      const r = v.getBoundingClientRect();
      const a = r.width * r.height;
      if (a > area) { best = v; area = a; }
    }
    return best;
  }

  // How much of the video is on screen (px²).
  function visibleArea(v) {
    const r = v.getBoundingClientRect();
    const w = Math.min(r.right, innerWidth) - Math.max(r.left, 0);
    const h = Math.min(r.bottom, innerHeight) - Math.max(r.top, 0);
    return w > 0 && h > 0 ? w * h : 0;
  }

  // The video the remote drives in this frame, with a score to compare it with other frames'.
  // Full screen ([full]): only the full-screen one. Otherwise the biggest on screen, and one that
  // plays counts 4× (an ad plays while the film under it waits, a small muted preview stays small).
  function target(full) {
    const fs = fullScreenVideo();
    if (fs) return { v: fs, score: 1e12 };
    if (full || document.fullscreenElement) return null;
    let best = null;
    for (const v of document.querySelectorAll("video")) {
      const area = visibleArea(v);
      if (area < 120 * 68) continue;
      const score = area * (!v.paused && !v.ended ? 4 : 1);
      if (!best || score > best.score) best = { v, score };
    }
    return best;
  }

  function media(m) {
    const t = target(m.full);
    if (!t) return;
    const v = t.v;
    if (m.action === "toggle") {
      if (v.paused || v.ended) v.play().catch(() => {});
      else v.pause();
    } else if (m.action === "seek") {
      const end = isFinite(v.duration) ? v.duration : Infinity;
      v.currentTime = Math.max(0, Math.min(end, v.currentTime + (m.delta || 0)));
    }
    // "state": nothing to do, just say how the video is.
    browser.runtime.sendMessage({
      type: "media-state",
      paused: v.paused, // play() and pause() change it right away
      time: v.currentTime,
      duration: isFinite(v.duration) ? v.duration : 0,
    }).catch(() => {});
  }

  browser.runtime.onMessage.addListener((m) => {
    if (m.type === "pause") {
      for (const v of document.querySelectorAll("video, audio")) {
        try { v.pause(); } catch (e) {}
      }
    } else if (m.type === "media-probe") {
      // background.js asks every frame and sends the command to the best one.
      let t = null;
      try { t = target(m.full); } catch (e) {}
      if (t) browser.runtime.sendMessage({ type: "media-candidate", id: m.id, score: t.score }).catch(() => {});
    } else if (m.type === "media") {
      try { media(m); } catch (e) {}
    }
  });
})();
