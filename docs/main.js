(function () {
  var reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
  var root = document.documentElement;

  // ---------- Backdrop video ----------
  var video = document.querySelector(".bg__video");
  if (video) {
    if (reduce) { video.removeAttribute("autoplay"); video.pause(); }
    else video.playbackRate = 0.9;
    // Paused while the tab is hidden: no work for a page nobody sees.
    document.addEventListener("visibilitychange", function () {
      if (reduce) return;
      if (document.hidden) video.pause(); else video.play().catch(function () {});
    });
  }

  // ---------- Scroll: the backdrop dims, the HUD gains its bar, the current tab lights up ----------
  var ticking = false;
  var links = [].slice.call(document.querySelectorAll(".tabs a, .dock a[href^='#']"));
  var targets = ["features", "install", "notes", "faq"].map(function (id) { return document.getElementById(id); });
  function onScroll() {
    var y = window.scrollY, h = window.innerHeight;
    root.style.setProperty("--dim", (Math.min(1, y / (h * 0.8)) * 0.58).toFixed(3));
    root.style.setProperty("--hud", y > 24 ? "1" : "0");
    var cur = null;
    targets.forEach(function (el) { if (el && el.getBoundingClientRect().top < h * 0.4) cur = el.id; });
    links.forEach(function (a) { a.classList.toggle("is-on", a.getAttribute("href") === "#" + cur); });
    ticking = false;
  }
  window.addEventListener("scroll", function () { if (!ticking) { ticking = true; requestAnimationFrame(onScroll); } }, { passive: true });
  onScroll();

  // ---------- Sections come in once ----------
  var items = document.querySelectorAll(".reveal");
  if (reduce || !("IntersectionObserver" in window)) items.forEach(function (el) { el.classList.add("is-in"); });
  else {
    var io = new IntersectionObserver(function (entries) {
      entries.forEach(function (e) { if (e.isIntersecting) { e.target.classList.add("is-in"); io.unobserve(e.target); } });
    }, { rootMargin: "0px 0px -8% 0px", threshold: 0.04 });
    items.forEach(function (el) { io.observe(el); });
  }

  // ---------- Live Performance window (simulated values) ----------
  var N = 60;
  function walk(start, min, max, jitter, spike) {
    var v = start, out = [];
    function next() {
      v += (Math.random() - 0.5) * jitter;
      if (Math.random() < spike) v += Math.random() * (max - min) * 0.5;
      v = Math.max(min, Math.min(max, v * 0.92 + start * 0.08));
      return v;
    }
    for (var i = 0; i < N; i++) out.push(next());
    return { data: out, next: function () { out.push(next()); out.shift(); } };
  }
  var series = {
    cpu: walk(14, 3, 95, 8, 0.08),
    mem: walk(46, 44, 50, 0.6, 0),
    disk: walk(2, 0, 60, 3, 0.05),
    wifi: walk(20, 0, 90, 12, 0.1),
    gpu: walk(6, 0, 70, 6, 0.06)
  };
  var css = getComputedStyle(root);
  var colors = {};
  ["cpu", "mem", "disk", "wifi", "gpu"].forEach(function (k) { colors[k] = css.getPropertyValue("--" + k).trim(); });

  function draw(canvas, values, c, grid) {
    var ctx = canvas.getContext("2d"), w = canvas.width, h = canvas.height;
    ctx.clearRect(0, 0, w, h);
    if (grid) {
      ctx.strokeStyle = c; ctx.globalAlpha = 0.16; ctx.lineWidth = 1;
      for (var i = 1; i < 10; i++) { var y = Math.round(h * i / 10) + 0.5; ctx.beginPath(); ctx.moveTo(0, y); ctx.lineTo(w, y); ctx.stroke(); }
      for (var j = 1; j < 20; j++) { var x = Math.round(w * j / 20) + 0.5; ctx.beginPath(); ctx.moveTo(x, 0); ctx.lineTo(x, h); ctx.stroke(); }
    }
    var step = w / (N - 1);
    function path() { values.forEach(function (v, i) { var x = i * step, y = h - (v / 100) * h; i ? ctx.lineTo(x, y) : ctx.moveTo(x, y); }); }
    ctx.beginPath(); path(); ctx.lineTo(w, h); ctx.lineTo(0, h); ctx.closePath();
    ctx.globalAlpha = 0.3; ctx.fillStyle = c; ctx.fill();
    ctx.globalAlpha = 1; ctx.beginPath(); path();
    ctx.strokeStyle = c; ctx.lineWidth = grid ? 2 : 1.5; ctx.stroke();
    ctx.strokeRect(0.5, 0.5, w - 1, h - 1);
  }
  var big = document.getElementById("big");
  var minis = document.querySelectorAll(".res canvas");
  function set(id, text) { var el = document.getElementById(id); if (el) el.textContent = text; }
  function render() {
    if (!big) return;
    draw(big, series.cpu.data, colors.cpu, true);
    minis.forEach(function (cv) { var k = cv.dataset.key; draw(cv, series[k].data, colors[k], false); });
    var cpu = series.cpu.data[N - 1], ghz = (1.2 + cpu / 100 * 1.6).toFixed(2);
    set("b-use", Math.round(cpu) + "%");
    set("b-speed", ghz + " GHz");
    set("s-cpu", Math.round(cpu) + "% " + ghz + " GHz");
    set("s-mem", "3.4/7.4 GB (" + Math.round(series.mem.data[N - 1]) + "%)");
    set("s-disk", "UFS " + Math.round(series.disk.data[N - 1]) + "%");
    set("s-wifi", "↓ " + Math.round(series.wifi.data[N - 1] * 12) + " ↑ " + Math.round(series.wifi.data[N - 1]) + " Kbps");
    set("s-gpu", Math.round(series.gpu.data[N - 1]) + "%");
  }
  render();
  if (!reduce) {
    var timer = setInterval(tick, 1000);
    function tick() { Object.keys(series).forEach(function (k) { series[k].next(); }); render(); }
    document.addEventListener("visibilitychange", function () {
      clearInterval(timer);
      if (!document.hidden) timer = setInterval(tick, 1000);
    });
  }

  // ---------- Latest release and its patch notes ----------
  function esc(x) { return x.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;"); }
  function notesHtml(md) {
    var out = "", open = false;
    md.split(/\r?\n/).forEach(function (line) {
      var l = line.trim();
      if (/^#{1,3} /.test(l)) {
        if (open) { out += "</ul>"; open = false; }
        var title = l.replace(/^#+ /, ""), cls = /fix/i.test(title) ? "is-fix" : /improv/i.test(title) ? "is-imp" : "";
        out += '<h3 class="' + cls + '">' + esc(title) + "</h3>";
      } else if (/^[-*] /.test(l)) {
        if (!open) { out += "<ul>"; open = true; }
        out += "<li>" + esc(l.slice(2)).replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>") + "</li>";
      }
    });
    if (open) out += "</ul>";
    return out;
  }
  fetch("https://api.github.com/repos/kevxngg/monitor-root/releases/latest", { headers: { Accept: "application/vnd.github+json" } })
    .then(function (r) { return r.ok ? r.json() : null; })
    .then(function (rel) {
      if (!rel) return;
      var m = /([\d.]+)\s*$/.exec(rel.name || "");
      if (m && window.SiteI18n) window.SiteI18n.setVersion(m[1]);
      var body = document.querySelector(".patch__body");
      if (body && rel.body) body.innerHTML = notesHtml(rel.body);
    })
    .catch(function () {});
})();
