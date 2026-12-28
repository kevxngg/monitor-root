/* The app window of the home page: a working illustration with simulated values, in four pages.
   It only draws while it is on screen and not paused. */
(function () {
  var win = document.querySelector(".app");
  if (!win) return;
  var reduce = matchMedia("(prefers-reduced-motion: reduce)").matches;
  var t = window.SiteI18n.t, $ = function (s) { return win.querySelector(s); };
  var N = 60, page = "perf", paused = false, seen = true, last = performance.now(), sort = "cpu";

  function walk(start, min, max, jitter, spike) {
    var v = start, out = [];
    function next() {
      v += (Math.random() - 0.5) * jitter;
      if (Math.random() < spike) v += Math.random() * (max - min) * 0.5;
      v = Math.max(min, Math.min(max, v * 0.92 + start * 0.08));
      return v;
    }
    for (var i = 0; i < N + 2; i++) out.push(next());
    return { data: out, next: function () { out.push(next()); out.shift(); } };
  }
  var RES = {
    cpu: { s: walk(18, 3, 95, 11, 0.08), name: "CPU", hue: null },
    mem: { s: walk(46, 44, 50, 0.6, 0), name: "a_mem", hue: "#8E8CF5" },
    disk: { s: walk(4, 0, 60, 4, 0.06), name: "a_disk", hue: "#30D158" },
    wifi: { s: walk(22, 0, 90, 14, 0.1), name: "Wi‑Fi", hue: "#FF6FB5" },
    gpu: { s: walk(12, 0, 70, 8, 0.07), name: "GPU", hue: "#BF5AF2" }
  };
  var cur = "cpu";
  function now(k) { var d = RES[k].s.data; return d[d.length - 1]; }
  function ghz() { return (1.2 + now("cpu") / 100 * 1.6).toFixed(2) + " GHz"; }
  function label(k) { var n = RES[k].name; return /^a_/.test(n) ? t(n) : n; }
  function line(k) {
    var v = Math.round(now(k));
    return k === "cpu" ? v + "% " + ghz() : k === "mem" ? "3.4/7.4 GB (" + v + "%)" : k === "wifi" ? "↓ " + v * 12 + " ↑ " + v + " Kbps" : v + "%";
  }
  function accent() { return getComputedStyle(win).getPropertyValue("--acc").trim(); }
  function color(k) { return RES[k].hue || accent(); }

  // A smooth curve through the readings, moved left by the part of a second gone by
  function curve(cv, data, c, shift, grid) {
    var r = window.devicePixelRatio || 1, w = cv.clientWidth, h = cv.clientHeight;
    if (!w || !h) return;
    if (cv.width !== Math.round(w * r) || cv.height !== Math.round(h * r)) { cv.width = Math.round(w * r); cv.height = Math.round(h * r); }
    var x = cv.getContext("2d");
    x.setTransform(r, 0, 0, r, 0, 0); x.clearRect(0, 0, w, h);
    if (grid) {
      x.strokeStyle = getComputedStyle(win).getPropertyValue("--w-line"); x.lineWidth = 1;
      for (var g = 1; g < 4; g++) { x.beginPath(); x.moveTo(0, Math.round(h * g / 4) + 0.5); x.lineTo(w, Math.round(h * g / 4) + 0.5); x.stroke(); }
    }
    var n = data.length - 2, step = w / (n - 1), y = function (v) { return h - 2 - v / 100 * (h - 6); };
    function path() {
      x.beginPath();
      for (var i = 0; i < data.length; i++) {
        var px = (i - shift) * step, py = y(data[i]);
        if (!i) x.moveTo(px, py);
        else { var qx = (i - 1 - shift) * step, m = (qx + px) / 2; x.bezierCurveTo(m, y(data[i - 1]), m, py, px, py); }
      }
    }
    path(); x.lineTo(w + step * 2, h); x.lineTo(-step, h); x.closePath();
    var f = x.createLinearGradient(0, 0, 0, h); f.addColorStop(0, c); f.addColorStop(1, "transparent");
    x.globalAlpha = 0.34; x.fillStyle = f; x.fill();
    x.globalAlpha = 1; path(); x.strokeStyle = c; x.lineWidth = grid ? 2 : 1.4; x.lineJoin = "round"; x.stroke();
  }
  window.DemoCurve = curve;

  // ---------- Performance ----------
  var side = $(".app__side");
  Object.keys(RES).forEach(function (k) {
    var b = document.createElement("button");
    b.type = "button"; b.className = "res"; b.dataset.k = k;
    b.innerHTML = "<canvas></canvas><span><b></b><small></small></span>";
    b.addEventListener("click", function () { cur = k; texts(); draw(0); });
    side.append(b);
  });
  var cards = [].slice.call(side.children);
  function perf() {
    cards.forEach(function (b) {
      b.classList.toggle("on", b.dataset.k === cur); b.setAttribute("aria-pressed", String(b.dataset.k === cur));
      b.querySelector("b").textContent = label(b.dataset.k); b.querySelector("small").textContent = line(b.dataset.k);
    });
    $(".app__what").textContent = label(cur);
    $(".app__now").textContent = line(cur);
    $("#b-use").textContent = Math.round(now(cur)) + "%";
    $("#b-speed").textContent = ghz();
    $("#b-temp").textContent = (34 + now("cpu") / 8).toFixed(1) + " °C";
  }

  // ---------- Processes and network ----------
  // name, icon color, system, usual CPU, MB, usual KB/s, MB today
  var PROCS = [
    ["Monitor", "#4C9DFF", 0, 2.1, 204, 0, 1], ["Chrome", "#E8A33D", 0, 4.8, 497, 210, 318], ["YouTube", "#FF4E45", 0, 6.4, 412, 880, 1240],
    ["Spotify", "#1ED760", 0, 1.4, 236, 42, 96], ["Telegram", "#37AEE2", 0, 0.7, 188, 12, 41], ["Maps", "#34A853", 0, 0.4, 301, 3, 22],
    ["System UI", "#8A94A3", 1, 1.9, 322, 0, 0], ["surfaceflinger", "#8A94A3", 1, 2.6, 74, 0, 0], ["system_server", "#8A94A3", 1, 1.6, 468, 1, 6]
  ].map(function (p) { return { n: p[0], c: p[1], sys: p[2], bc: p[3], cpu: p[3], mem: p[4], bn: p[5], net: p[5], day: p[6] }; });
  function jitter() {
    PROCS.forEach(function (p) {
      p.cpu = Math.max(0, p.bc * (0.5 + Math.random()));
      p.net = p.bn * (0.3 + Math.random() * 1.4);
      p.mem = Math.max(20, p.mem + (Math.random() - 0.5) * 4);
    });
  }
  function rate(k) { return k >= 1000 ? (k / 1000).toFixed(1) + " MB/s" : Math.round(k) + " KB/s"; }
  function cell(row, text, heat) {
    var td = document.createElement("td"); td.textContent = text; td.dir = "ltr";
    if (heat > 0.02) td.style.setProperty("--heat", Math.min(1, heat).toFixed(2));
    row.append(td);
  }
  function head(p) {
    var th = document.createElement("th"), i = document.createElement("i");
    th.scope = "row"; i.style.background = p.c; i.textContent = p.n[0].toUpperCase(); th.append(i, p.n);
    return th;
  }
  function rows() {
    var body = $("#procs"); body.textContent = "";
    [0, 1].forEach(function (sys) {
      var list = PROCS.filter(function (p) { return p.sys === sys; }).sort(function (a, b) { return sort === "name" ? a.n.localeCompare(b.n) : b[sort] - a[sort]; });
      var g = document.createElement("tr"), th = document.createElement("th");
      g.className = "grp"; th.scope = "rowgroup"; th.textContent = t(sys ? "a_android" : "a_apps") + " (" + list.length + ")"; g.append(th);
      cell(g, sum(list, "cpu").toFixed(1) + " %"); cell(g, Math.round(sum(list, "mem")) + " MB"); cell(g, rate(sum(list, "net")));
      body.append(g);
      list.forEach(function (p) {
        var tr = document.createElement("tr"); tr.append(head(p));
        cell(tr, p.cpu.toFixed(1) + " %", p.cpu / 12); cell(tr, Math.round(p.mem) + " MB", p.mem / 700); cell(tr, rate(p.net), p.net / 1500);
        body.append(tr);
      });
    });
    win.querySelectorAll("[data-sort]").forEach(function (b) { b.parentNode.setAttribute("aria-sort", b.dataset.sort === sort ? (sort === "name" ? "ascending" : "descending") : "none"); });
    var net = $("#nets"); net.textContent = "";
    PROCS.filter(function (p) { return p.day; }).sort(function (a, b) { return b.net - a.net; }).forEach(function (p) {
      var tr = document.createElement("tr"); tr.append(head(p));
      cell(tr, "↓ " + rate(p.net), p.net / 1500); cell(tr, "↑ " + rate(p.net / 9), p.net / 9000); cell(tr, p.day >= 1000 ? (p.day / 1000).toFixed(1) + " GB" : p.day + " MB");
      net.append(tr);
    });
  }
  function sum(l, k) { return l.reduce(function (s, p) { return s + p[k]; }, 0); }
  win.querySelectorAll("[data-sort]").forEach(function (b) { b.addEventListener("click", function () { sort = b.dataset.sort; rows(); }); });

  // ---------- System history ----------
  var DAY = [], at = 0.72;
  for (var i = 0; i < 146; i++) {
    var hour = i / 6, busy = hour < 7 ? 3 : hour < 9 ? 22 : hour < 13 ? 14 : hour < 15 ? 34 : hour < 20 ? 18 : 40;
    DAY.push(Math.max(2, Math.min(92, busy + Math.sin(i * 1.7) * busy * 0.35 + Math.sin(i * 0.41) * 6 + (i % 23 === 0 ? 22 : 0))));
  }
  var TOP = [["Spotify", "Telegram"], ["Chrome", "Maps"], ["YouTube", "System UI"]];
  var chart = $(".hist__chart"), tip = $(".hist__tip"), slider = $(".hist__range");
  function history() {
    curve($("#day"), DAY, accent(), 0, true);
    var v = DAY[Math.round(at * 143)], min = Math.round(at * 1439), w = chart.clientWidth;
    var clock = String(Math.floor(min / 60)).padStart(2, "0") + ":" + String(min % 60).padStart(2, "0");
    $(".hist__line").style.left = at * 100 + "%";
    tip.style.left = Math.max(0, Math.min(w - tip.offsetWidth, at * w - tip.offsetWidth / 2)) + "px";
    tip.querySelector("b").textContent = clock + " · " + Math.round(v) + " %";
    tip.querySelector("small").textContent = (31 + v / 6).toFixed(0) + " °C · " + Math.round(96 - at * 58) + " %";
    var names = TOP[v < 12 ? 0 : v < 30 ? 1 : 2];
    tip.querySelector("span").textContent = names.join(" · ");
    slider.setAttribute("aria-valuetext", clock + ", " + Math.round(v) + " %");
  }
  slider.addEventListener("input", function () { at = slider.value / 1000; history(); });

  // ---------- Pages, pause, language ----------
  var tabs = [].slice.call(document.querySelectorAll("[data-page]"));
  function go(p, focus) {
    page = p;
    tabs.forEach(function (b) { var on = b.dataset.page === p; b.setAttribute("aria-selected", String(on)); b.tabIndex = on ? 0 : -1; if (on && focus) b.focus(); });
    win.querySelectorAll("[data-view]").forEach(function (v) { v.hidden = v.dataset.view !== p; });
    $(".app__title").textContent = t({ proc: "a_proc", perf: "a_perf", net: "a_net", hist: "f_hist" }[p]);
    texts(); draw(0);
  }
  tabs.forEach(function (b, i) {
    b.addEventListener("click", function () { go(b.dataset.page); });
    b.addEventListener("keydown", function (e) {
      var d = e.key === "ArrowRight" ? 1 : e.key === "ArrowLeft" ? -1 : 0;
      if (document.documentElement.dir === "rtl") d = -d;
      if (d) { e.preventDefault(); go(tabs[(i + d + tabs.length) % tabs.length].dataset.page, true); }
    });
  });
  var hold = document.querySelector(".hold");
  function holdText() { hold.querySelector("span").textContent = t(paused ? "a_resume" : "a_pause"); hold.classList.toggle("is-paused", paused); }
  hold.addEventListener("click", function () { paused = !paused; last = performance.now(); holdText(); run(); });
  function texts() { if (page === "perf") perf(); else if (page === "hist") history(); else rows(); }
  function draw(shift) {
    if (page !== "perf") return;
    curve($("#big"), RES[cur].s.data, color(cur), shift, true);
    cards.forEach(function (b) { curve(b.querySelector("canvas"), RES[b.dataset.k].s.data, color(b.dataset.k), shift, false); });
  }
  function tick() { Object.keys(RES).forEach(function (k) { RES[k].s.next(); }); jitter(); if (page !== "hist") texts(); }

  var raf = 0;
  function frame(ts) {
    raf = 0;
    if (paused || !seen || document.hidden) return;
    if (ts - last > 4000) last = ts;
    while (ts - last >= 1000) { last += 1000; tick(); }
    if (!reduce) draw((ts - last) / 1000); else draw(0);
    window.dispatchEvent(new CustomEvent("demoframe", { detail: { data: RES.cpu.s.data, shift: (ts - last) / 1000 } }));
    raf = requestAnimationFrame(frame);
  }
  function run() { if (!raf && !paused && seen && !document.hidden && !reduce) raf = requestAnimationFrame(frame); }
  if ("IntersectionObserver" in window) {
    var spots = [].slice.call(document.querySelectorAll(".app, .flow")), on = new Set();
    var io = new IntersectionObserver(function (es) {
      es.forEach(function (e) { if (e.isIntersecting) on.add(e.target); else on.delete(e.target); });
      seen = on.size > 0; run();
    });
    spots.forEach(function (s) { io.observe(s); });
  }
  document.addEventListener("visibilitychange", run);
  window.addEventListener("resize", function () { texts(); draw(0); });
  window.addEventListener("sitelang", function () { holdText(); go(page); });
  window.Demo = { look: function (vars) { Object.keys(vars).forEach(function (k) { win.style.setProperty(k, vars[k]); }); texts(); draw(0); }, still: function () { return RES.cpu.s.data; } };
  holdText(); go("perf"); run();
})();
