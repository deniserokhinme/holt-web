// Holt Web helper, every frame: reports that the page has a video, with its address when it's a
// real one (not blob:), pauses videos when the app hands the video to another app, and plays,
// pauses or seeks the full-screen video for the remote.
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

  function media(m) {
    const v = fullScreenVideo();
    if (!v) return;
    if (m.action === "toggle") {
      if (v.paused || v.ended) v.play().catch(() => {});
      else v.pause();
    } else if (m.action === "seek") {
      const end = isFinite(v.duration) ? v.duration : Infinity;
      v.currentTime = Math.max(0, Math.min(end, v.currentTime + (m.delta || 0)));
    }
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
    } else if (m.type === "media") {
      try { media(m); } catch (e) {}
    }
  });
})();
