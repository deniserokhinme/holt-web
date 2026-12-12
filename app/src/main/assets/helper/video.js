// Holt Web helper, every frame: reports that the page has a video, with its address when it's a
// real one (not blob:), and pauses videos when the app hands the video to another app.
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

  browser.runtime.onMessage.addListener((m) => {
    if (m.type !== "pause") return;
    for (const v of document.querySelectorAll("video, audio")) {
      try { v.pause(); } catch (e) {}
    }
  });
})();
