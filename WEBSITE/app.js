(function () {
  const TRACKS = [
    { title: "Midnight Monsoon", artist: "Isai ML Spatial Demo · 24-bit" },
    { title: "Sapphire Horizon", artist: "Ilaiyaraaja Vibe · Lossless" },
    { title: "Electric Vellore", artist: "Innovation Hacks · 320 kbps" },
  ];

  // 1. Live Deep-Link Routing (/song/<id>, /invite/<code>, /party/<code>)
  const path = window.location.pathname.replace(/^\/+|\/+$/g, "");
  const banner = document.getElementById("deeplink-banner");
  const dlType = document.getElementById("deeplink-type");
  const dlMsg = document.getElementById("deeplink-msg");
  const dlOpenBtn = document.getElementById("deeplink-open-btn");
  const heroOpenBtn = document.getElementById("open-app-hero");
  let deepTarget = "isaiml://open";

  if (path.startsWith("song/") && path.length > 5) {
    const id = path.slice(5).split("/")[0];
    deepTarget = "isaiml://song/" + encodeURIComponent(id);
    dlType.textContent = "SHARED TRACK LINK";
    dlMsg.textContent = "Opening track " + id + " inside Isai ML…";
    banner.hidden = false;
  } else if (
    (path.startsWith("invite/") && path.length > 7) ||
    (path.startsWith("party/") && path.length > 6)
  ) {
    const seg = path.startsWith("invite/") ? path.slice(7) : path.slice(6);
    const code = seg.split("/")[0].toUpperCase();
    deepTarget = "isaiml://party/" + encodeURIComponent(code);
    dlType.textContent = "LISTEN TOGETHER INVITE";
    dlMsg.textContent = "Joining party room #" + code + " in Isai ML…";
    banner.hidden = false;
  }

  if (dlOpenBtn) dlOpenBtn.href = deepTarget;
  if (heroOpenBtn) heroOpenBtn.href = deepTarget;

  // Smart APK link: local preview uses ../APP/IsaiML.apk, hosted production uses /IsaiML.apk
  const apkBtn = document.getElementById("apk-download-btn");
  if (apkBtn && /^https?:/.test(window.location.protocol) && !/localhost|127\.0\.0\.1/.test(window.location.hostname)) {
    apkBtn.href = "/IsaiML.apk";
  }

  if (deepTarget !== "isaiml://open") {
    setTimeout(() => {
      window.location.href = deepTarget;
    }, 450);
  }

  // 2. Smooth 3D Perspective Tilt on Phone Stage
  const stage = document.getElementById("phone-stage");
  if (stage && window.matchMedia("(pointer: fine)").matches) {
    document.addEventListener("mousemove", (e) => {
      const rect = stage.getBoundingClientRect();
      const cx = rect.left + rect.width / 2;
      const cy = rect.top + rect.height / 2;
      const dx = Math.max(-1, Math.min(1, (e.clientX - cx) / 520));
      const dy = Math.max(-1, Math.min(1, (e.clientY - cy) / 520));
      stage.style.transform = `rotateY(${(dx * 11).toFixed(2)}deg) rotateX(${(-dy * 8).toFixed(2)}deg)`;
    });
    document.addEventListener("mouseleave", () => {
      stage.style.transform = "rotateY(0deg) rotateX(0deg)";
    });
  }

  // 3. Dock Tab Switching
  const dockButtons = document.querySelectorAll(".dock-btn");
  const views = document.querySelectorAll(".phone-view");
  dockButtons.forEach((btn) => {
    btn.addEventListener("click", () => {
      const target = btn.dataset.tab;
      dockButtons.forEach((b) => {
        const active = b === btn;
        b.classList.toggle("is-active", active);
        b.setAttribute("aria-selected", String(active));
      });
      views.forEach((v) => v.classList.toggle("is-active", v.dataset.view === target));
    });
  });

  // 4. Interactive Player + Gentle Ambient Audio Spectrum
  let trackIdx = 0;
  let playing = false;
  let progress = 34;
  let audioCtx = null;
  let droneGain = null;
  let phase = 0;

  const titleEl = document.getElementById("track-title");
  const artistEl = document.getElementById("track-artist");
  const artEl = document.getElementById("album-art");
  const playBtn = document.getElementById("play-toggle");
  const playGlyph = document.getElementById("play-glyph");
  const progFill = document.getElementById("progress-fill");
  const elapsedEl = document.getElementById("elapsed-time");
  const heartBtn = document.getElementById("heart-btn");
  const canvas = document.getElementById("spectrum-canvas");
  const ctx = canvas ? canvas.getContext("2d") : null;
  const lyricLines = document.querySelectorAll(".lyric-line");
  let lyricIdx = 1;

  function renderTrack() {
    titleEl.textContent = TRACKS[trackIdx].title;
    artistEl.textContent = TRACKS[trackIdx].artist;
  }

  function startAmbientTone() {
    try {
      if (!audioCtx) {
        const Ctx = window.AudioContext || window.webkitAudioContext;
        if (!Ctx) return;
        audioCtx = new Ctx();
        const osc1 = audioCtx.createOscillator();
        const osc2 = audioCtx.createOscillator();
        const filter = audioCtx.createBiquadFilter();
        droneGain = audioCtx.createGain();
        osc1.type = "sine";
        osc2.type = "triangle";
        osc1.frequency.value = 174.61;
        osc2.frequency.value = 261.63;
        filter.type = "lowpass";
        filter.frequency.value = 480;
        droneGain.gain.value = 0.0001;
        osc1.connect(filter);
        osc2.connect(filter);
        filter.connect(droneGain);
        droneGain.connect(audioCtx.destination);
        osc1.start();
        osc2.start();
      }
      if (audioCtx.state === "suspended") audioCtx.resume();
      droneGain.gain.setTargetAtTime(0.032, audioCtx.currentTime, 0.25);
    } catch (_) {}
  }

  function stopAmbientTone() {
    if (audioCtx && droneGain) {
      droneGain.gain.setTargetAtTime(0.0001, audioCtx.currentTime, 0.18);
    }
  }

  playBtn.addEventListener("click", () => {
    playing = !playing;
    playGlyph.textContent = playing ? "❚❚" : "▶";
    artEl.classList.toggle("is-playing", playing);
    if (playing) startAmbientTone();
    else stopAmbientTone();
  });

  document.getElementById("prev-btn").addEventListener("click", () => {
    trackIdx = (trackIdx - 1 + TRACKS.length) % TRACKS.length;
    progress = 10;
    renderTrack();
  });

  document.getElementById("next-btn").addEventListener("click", () => {
    trackIdx = (trackIdx + 1) % TRACKS.length;
    progress = 10;
    renderTrack();
  });

  heartBtn.addEventListener("click", () => heartBtn.classList.toggle("is-liked"));

  setInterval(() => {
    if (!playing) return;
    progress = progress >= 100 ? 0 : progress + 0.6;
    progFill.style.width = progress.toFixed(1) + "%";
    const totalSec = 224;
    const cur = Math.floor((progress / 100) * totalSec);
    elapsedEl.textContent = `${Math.floor(cur / 60)}:${String(cur % 60).padStart(2, "0")}`;
  }, 600);

  setInterval(() => {
    if (!lyricLines.length) return;
    lyricLines.forEach((l, i) => l.classList.toggle("is-now", i === lyricIdx));
    lyricIdx = (lyricIdx + 1) % lyricLines.length;
  }, 2800);

  function drawBars() {
    if (!ctx) return;
    const w = canvas.width;
    const h = canvas.height;
    ctx.clearRect(0, 0, w, h);
    const bars = 30;
    const gap = 4;
    const bw = (w - gap * (bars - 1)) / bars;
    const grad = ctx.createLinearGradient(0, h, w, 0);
    grad.addColorStop(0, "#22d3ee");
    grad.addColorStop(0.6, "#3b82f6");
    grad.addColorStop(1, "#f5c96b");
    ctx.fillStyle = grad;
    for (let i = 0; i < bars; i++) {
      const amp = playing ? 0.85 : 0.28;
      const v =
        0.16 +
        amp *
          Math.abs(Math.sin(phase * 1.9 + i * 0.42)) *
          (0.45 + 0.55 * Math.sin(phase * 0.8 + i * 0.2));
      const bh = Math.max(5, Math.min(h - 4, v * h));
      const x = i * (bw + gap);
      const y = (h - bh) / 2;
      ctx.beginPath();
      ctx.roundRect(x, y, bw, bh, 4);
      ctx.fill();
    }
    phase += playing ? 0.09 : 0.025;
    requestAnimationFrame(drawBars);
  }
  drawBars();

  // 5. Clock sync
  const clockEl = document.getElementById("status-time");
  function updateClock() {
    const d = new Date();
    clockEl.textContent = `${String(d.getHours()).padStart(2, "0")}:${String(d.getMinutes()).padStart(2, "0")}`;
  }
  updateClock();
  setInterval(updateClock, 30000);

  // 6. Interactive Deep-Link Builder
  const input = document.getElementById("share-input");
  const out = document.getElementById("generated-link");
  function showBuiltLink(kind) {
    const raw = (input.value || "dQw4w9WgXcQ").trim().replace(/[^a-zA-Z0-9_-]/g, "");
    const safe = raw || (kind === "song" ? "dQw4w9WgXcQ" : "LOKI27");
    if (kind === "song") {
      const url = `https://music.loganathanm.in/song/${safe}`;
      out.innerHTML = `<a href="${url}">${url}</a><span>→ maps to <code>isaiml://song/${safe}</code></span>`;
    } else {
      const code = safe.slice(0, 6).toUpperCase().padEnd(6, "X");
      const url = `https://music.loganathanm.in/invite/${code}`;
      out.innerHTML = `<a href="${url}">${url}</a><span>→ maps to <code>isaiml://party/${code}</code></span>`;
    }
  }
  document.getElementById("btn-test-song").addEventListener("click", () => showBuiltLink("song"));
  document.getElementById("btn-test-party").addEventListener("click", () => showBuiltLink("party"));
})();
