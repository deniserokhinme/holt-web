// Holt Web helper: lets the TV app select text with the cursor and zoom the page.
// Coordinates from the app are CSS pixels relative to the viewport (like clientX/clientY).
(() => {
  let port;
  try { port = browser.runtime.connectNative("holtweb"); } catch (e) { return; }

  let anchor = null;

  // The last text field the user was in, with its caret: our Paste menu takes focus away from the
  // page, so by the time the text arrives the field is no longer focused.
  let lastField = null;
  let lastStart = null;
  let lastEnd = null;

  function isField(el) {
    if (!el) return false;
    if (el.isContentEditable) return true;
    if (el.tagName === "TEXTAREA") return !el.readOnly && !el.disabled;
    if (el.tagName !== "INPUT") return false;
    const t = (el.type || "text").toLowerCase();
    return ["text", "search", "url", "email", "tel", "password", "number"].includes(t) && !el.readOnly && !el.disabled;
  }

  function remember(el) {
    if (!isField(el)) return;
    lastField = el;
    try { lastStart = el.selectionStart; lastEnd = el.selectionEnd; } catch (e) { lastStart = lastEnd = null; }
  }

  document.addEventListener("focusin", (e) => remember(e.target), true);
  document.addEventListener("selectionchange", () => remember(document.activeElement), true);

  function paste(text) {
    let el = document.activeElement;
    if (!isField(el)) el = lastField && lastField.isConnected ? lastField : null;
    if (!el) return false;
    el.focus();
    if (el.isContentEditable) return document.execCommand("insertText", false, text);
    try {
      if (lastField === el && lastStart != null) el.setSelectionRange(lastStart, lastEnd);
    } catch (e) {}
    // insertText goes through the page's own input handling (React & co. see a real input event).
    if (document.execCommand("insertText", false, text)) return true;
    try {
      const start = el.selectionStart ?? el.value.length;
      const end = el.selectionEnd ?? start;
      el.setRangeText(text, start, end, "end");
    } catch (e) {
      el.value += text;
    }
    el.dispatchEvent(new InputEvent("input", { bubbles: true, inputType: "insertFromPaste", data: text }));
    el.dispatchEvent(new Event("change", { bubbles: true }));
    return true;
  }

  function caretAt(x, y) {
    const p = document.caretPositionFromPoint ? document.caretPositionFromPoint(x, y) : null;
    return p && p.offsetNode ? { node: p.offsetNode, offset: p.offset } : null;
  }

  function setZoom(value) {
    const root = document.documentElement;
    if (!root) return;
    root.style.zoom = value === 1 ? "" : String(value);
  }

  port.onMessage.addListener((m) => {
    const sel = window.getSelection();
    switch (m.type) {
      case "begin": {
        // Keep the word that the long press selected; extend from its start.
        if (sel && sel.rangeCount && !sel.isCollapsed) {
          const r = sel.getRangeAt(0);
          anchor = { node: r.startContainer, offset: r.startOffset };
        } else {
          anchor = caretAt(m.x, m.y);
        }
        port.postMessage({ type: "begun", ok: !!anchor });
        break;
      }
      case "extend": {
        if (!anchor || !sel) break;
        const focus = caretAt(m.x, m.y);
        if (!focus) break;
        try { sel.setBaseAndExtent(anchor.node, anchor.offset, focus.node, focus.offset); } catch (e) {}
        break;
      }
      case "finish": {
        anchor = null;
        port.postMessage({ type: "selection", text: sel ? sel.toString() : "" });
        // The text is ours now (the menu shows it): the page needn't stay highlighted.
        if (sel) sel.removeAllRanges();
        break;
      }
      case "cancel": {
        anchor = null;
        if (sel) sel.removeAllRanges();
        break;
      }
      case "paste": {
        let ok = false;
        try { ok = paste(m.text); } catch (e) {}
        port.postMessage({ type: "pasted", ok });
        break;
      }
      case "zoom": {
        if (document.documentElement) setZoom(m.value);
        else document.addEventListener("DOMContentLoaded", () => setZoom(m.value), { once: true });
        break;
      }
      case "pause": {
        // Through the background script: the video may be in another frame.
        browser.runtime.sendMessage({ type: "pause-all" }).catch(() => {});
        break;
      }
      case "media": {
        // The video, in whichever frame it is (video.js answers with media-state).
        browser.runtime.sendMessage({ type: "media", action: m.action, delta: m.delta || 0, full: !!m.full }).catch(() => {});
        break;
      }
      case "resume": {
        // Continue watching: the video that reported its progress jumps to m.time.
        browser.runtime.sendMessage({ type: "resume", time: m.time }).catch(() => {});
        break;
      }
    }
  });

  // A video found by the background script (background.js): tell the app, with the page title.
  // "has-video": the page has a video at all (even one only its own player can play). Sent again
  // on every video event: sites like YouTube change pages without reloading this script.
  browser.runtime.onMessage.addListener((m) => {
    if (m.type === "video-found") {
      port.postMessage({ type: "video", url: m.url, kind: m.kind, title: document.title || "" });
    } else if (m.type === "has-video") {
      port.postMessage({ type: "has-video" });
    } else if (m.type === "media-state" || m.type === "video-progress") {
      port.postMessage(m);
    }
  });

  port.postMessage({ type: "ready", host: location.hostname });
})();
