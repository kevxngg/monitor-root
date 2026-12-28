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
  var links = [].slice.call(document.querySelectorAll(".tabs a[href^='#'], .dock a[href^='#']"));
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

  // ---------- The look of the demo ----------
  // Values of the app: Accents.kt and Themes.kt (background, card, text, dim text, accent)
  var ACCENTS = [[212, 85], [184, 85], [145, 85], [82, 85], [43, 85], [24, 85], [2, 85], [332, 85], [266, 85], [215, 10]];
  var THEMES = [["0B1220", "141E33", "E8EEF9", "9DADC8", "6EA8FF"], ["2E3440", "3B4252", "ECEFF4", "B6C0D1", "88C0D0"], ["21222C", "282A36", "F8F8F2", "A9B0CC", "BD93F9"],
    ["0F1A14", "18261D", "E6F0E8", "9DB3A3", "7BCB8B"], ["1E1714", "2A211C", "F3E9E0", "BBA99A", "E0A46C"], ["282828", "32302F", "EBDBB2", "BDAE93", "FABD2F"],
    ["002B36", "073642", "EEE8D5", "9AACAD", "3DBDB3"], ["000000", "000000", "FFFFFF", "E0E0E0", "FFE000"], ["EEE8D5", "FDF6E3", "073642", "526A72", "1A639A"],
    ["EFE6D6", "FAF4E8", "33291F", "6B5D4C", "8A4B1F"], ["E9E6F5", "F7F5FD", "241F38", "5E5779", "6246C9"], ["E0EFE9", "F3FAF7", "15302A", "4B665E", "0B6E55"]];
  var dots = document.querySelector("[data-accents]"), themes = document.querySelector("[data-themes]"), langs = document.querySelector("[data-langs]");
  function press(box, on) { [].forEach.call(box.children, function (b) { b.setAttribute("aria-pressed", String(b === on)); }); }
  function button(box, click) {
    var b = document.createElement("button"); b.type = "button"; b.setAttribute("aria-pressed", "false");
    b.addEventListener("click", function () { click(b); }); box.append(b);
    return b;
  }
  var light = false;
  ACCENTS.forEach(function (a) {
    var b = button(dots, function (me) { press(dots, me); Demo.look({ "--acc": "hsl(" + a[0] + " " + a[1] + "% " + (light ? 38 : 62) + "%)" }); });
    b.style.background = "hsl(" + a[0] + " " + a[1] + "% 58%)";
  });
  THEMES.forEach(function (c, i) {
    var b = button(themes, function (me) {
      press(themes, me); press(dots, null); light = i > 7;
      Demo.look({ "--w-bg": "#" + c[0], "--w-card": "#" + c[1], "--w-text": "#" + c[2], "--w-sub": "#" + c[3], "--acc": "#" + c[4], "--w-line": light ? "rgba(0,0,0,.12)" : "rgba(255,255,255,.1)" });
    });
    b.innerHTML = "<i></i><span></span>";
    b.firstChild.style.background = "linear-gradient(135deg, #" + c[1] + " 55%, #" + c[4] + " 55%)";
  });
  Object.keys(SiteI18n.names).forEach(function (code) {
    var b = button(langs, function () { SiteI18n.choose(code); });
    b.textContent = SiteI18n.names[code]; b.lang = code;
  });
  function names() {
    [].forEach.call(dots.children, function (b, i) { b.setAttribute("aria-label", SiteI18n.t("a_c" + i)); b.title = SiteI18n.t("a_c" + i); });
    [].forEach.call(themes.children, function (b, i) { b.lastChild.textContent = SiteI18n.t("a_t" + i); });
    press(langs, langs.children[Object.keys(SiteI18n.names).indexOf(SiteI18n.lang())]);
    figures();
  }

  // The same readings, once a second and without stopping
  var off = document.querySelector("[data-flow=off]"), on = document.querySelector("[data-flow=on]");
  function flow(data, shift) { DemoCurve(off, data, "#8A94A3", 0, true); DemoCurve(on, data, "#4C9DFF", shift, true); }
  window.addEventListener("demoframe", function (e) { flow(e.detail.data, e.detail.shift); });
  flow(Demo.still(), 0);
  window.addEventListener("resize", function () { flow(Demo.still(), 0); });

  // ---------- What GitHub says ----------
  var got = {};
  function figures() {
    document.querySelectorAll("[data-gh]").forEach(function (el) {
      var v = got[el.dataset.gh];
      if (v == null) return;
      el.textContent = v.toLocaleString(SiteI18n.lang());
    });
    var box = document.querySelector(".figures");
    box.hidden = ["downloads", "stars", "releases", "commits"].some(function (k) { return got[k] == null; });
    if (got.stars != null) document.querySelector(".stars").hidden = false;
  }
  GH.releases().then(function (list) {
    if (!list.length) return;
    got.releases = list.length; got.downloads = list.reduce(function (s, r) { return s + r.n; }, 0);
    SiteI18n.setVersion(list[0].v, list[0].date);
    document.querySelector(".patch__body").innerHTML = GH.notes(list[0].body);
    // Only the start of the notes: the rest is in the changelog
    var first = document.querySelector(".patch__body ul");
    if (first) {
      while (first.nextElementSibling) first.nextElementSibling.remove();
      while (first.children.length > 6) first.lastElementChild.remove();
    }
  }).catch(function () {});
  GH.repo().then(function (r) { got.stars = r.stars; figures(); }).catch(function () {});
  GH.commits().then(function (n) { got.commits = n; figures(); }).catch(function () {});
  window.addEventListener("sitelang", names);
  names();
})();
