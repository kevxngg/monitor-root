/* Language of the page. The texts are in strings.js, written by tools/docs/build.py.
   The language follows the phone or browser (navigator.languages); the picker in the
   top bar overrides it and is remembered. Arabic switches the page to right-to-left. */
(function () {
  var DATA = window.SITE_STRINGS, NAMES = DATA.names, EN_NAMES = DATA.english, T = DATA.texts;
  var RTL = { ar: true };

  var nodes = [].slice.call(document.querySelectorAll("[data-i18n]"));
  var KEY = "monitor-site-lang";

  function supported(code) { return !!T[code]; }
  function detect() {
    // ?lang=xx (old /es/ links) wins once and is remembered
    var q = /[?&]lang=([a-z]{2})/i.exec(location.search);
    if (q && history.replaceState) history.replaceState(null, "", location.pathname + location.hash);
    if (q && supported(q[1].toLowerCase())) { try { localStorage.setItem(KEY, q[1].toLowerCase()); } catch (e) {} return q[1].toLowerCase(); }
    try { var saved = localStorage.getItem(KEY); if (saved && supported(saved)) return saved; } catch (e) {}
    var list = navigator.languages && navigator.languages.length ? navigator.languages : [navigator.language || "en"];
    for (var i = 0; i < list.length; i++) {
      var base = String(list[i]).toLowerCase().split("-")[0];
      if (base === "in") base = "id";
      if (supported(base)) return base;
    }
    return "en";
  }
  var lang = detect(), version = null, date = null;
  function t(k) { return T[lang][k] || T.en[k] || ""; }

  function apply() {
    var html = document.documentElement;
    html.lang = lang;
    html.dir = RTL[lang] ? "rtl" : "ltr";
    var guide = "guide/" + (lang === "en" ? "" : lang + "/");
    nodes.forEach(function (el) { el.textContent = t(el.dataset.i18n); });
    document.querySelectorAll("[data-i18n-label]").forEach(function (el) { el.setAttribute("aria-label", t(el.dataset.i18nLabel)); });
    document.querySelectorAll("[data-i18n-alt]").forEach(function (el) { el.setAttribute("alt", t(el.dataset.i18nAlt)); });
    document.querySelectorAll("[data-shot]").forEach(function (el) { el.setAttribute("src", "img/l10n/" + lang + "/" + el.dataset.shot + ".jpg"); });
    document.querySelectorAll("[data-guide]").forEach(function (el) { el.setAttribute("href", guide + (el.dataset.guide ? el.dataset.guide + "/" : "")); });
    document.querySelectorAll("[data-i18n-ph]").forEach(function (el) { el.placeholder = t(el.dataset.i18nPh); el.setAttribute("aria-label", el.placeholder); });
    document.querySelectorAll("[data-date]").forEach(function (el) { el.textContent = date ? "· " + GH.day(date, lang) + " ·" : "·"; });
    var finder = document.querySelector(".finder");
    if (finder) { finder.dataset.index = "guide/search/" + lang + ".json"; finder.dataset.base = guide; finder.dataset.none = t("d_none"); }
    document.querySelectorAll("[data-version]").forEach(function (el) { el.textContent = version ? t("v_ver").replace("{v}", version) : t("v_latest"); });
    var note = document.querySelector(".patch__note"); if (note) note.hidden = lang === "en";
    var cur = document.querySelector(".lang__cur"); if (cur) cur.textContent = NAMES[lang];
    var menu = document.querySelector(".lang__menu"); if (menu) menu.setAttribute("aria-label", t("lang_label"));
    document.querySelectorAll(".lang__opt").forEach(function (o) { o.setAttribute("aria-selected", String(o.dataset.lang === lang)); });
    document.title = t("title");
    window.dispatchEvent(new Event("sitelang"));
  }

  function pick(code) { lang = code; try { localStorage.setItem(KEY, lang); } catch (e) {} apply(); }

  // Custom menu: a native <select> list can't be styled.
  var box = document.querySelector(".lang"), btn = document.getElementById("lang"), menu = box && box.querySelector(".lang__menu");
  if (box && btn && menu) {
    var check = '<svg class="lang__check" viewBox="0 0 24 24" aria-hidden="true"><path d="m5 12 5 5 9-10" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"/></svg>';
    Object.keys(NAMES).forEach(function (code) {
      var li = document.createElement("li");
      li.className = "lang__opt"; li.setAttribute("role", "option"); li.dataset.lang = code; li.id = "lang-" + code;
      li.innerHTML = '<span class="lang__code"></span><span class="lang__name"><span></span>' + (code === "en" ? "" : '<small lang="en" dir="ltr"></small>') + "</span>" + check;
      li.querySelector(".lang__code").textContent = code;
      var nm = li.querySelector(".lang__name > span"); nm.textContent = NAMES[code]; nm.lang = code; if (RTL[code]) nm.dir = "rtl";
      var sm = li.querySelector("small"); if (sm) sm.textContent = EN_NAMES[code];
      menu.appendChild(li);
    });
    var opts = [].slice.call(menu.children), active = -1, hideTimer;
    function setActive(i) {
      active = (i + opts.length) % opts.length;
      opts.forEach(function (o, k) { o.classList.toggle("is-active", k === active); });
      opts[active].scrollIntoView({ block: "nearest" });
      menu.setAttribute("aria-activedescendant", opts[active].id);
    }
    function open() {
      clearTimeout(hideTimer); menu.hidden = false; void menu.offsetWidth;
      box.classList.add("is-open"); btn.setAttribute("aria-expanded", "true");
      setActive(opts.findIndex(function (o) { return o.dataset.lang === lang; }));
      menu.focus({ preventScroll: true });
    }
    function close(focusBtn) {
      if (!box.classList.contains("is-open")) return;
      box.classList.remove("is-open"); clearTimeout(hideTimer);
      hideTimer = setTimeout(function () { menu.hidden = true; }, 200);
      btn.setAttribute("aria-expanded", "false");
      opts.forEach(function (o) { o.classList.remove("is-active"); });
      if (focusBtn) btn.focus();
    }
    function choose(code) { pick(code); close(true); }
    btn.addEventListener("click", function () { box.classList.contains("is-open") ? close() : open(); });
    btn.addEventListener("keydown", function (e) { if (e.key === "ArrowDown" || e.key === "ArrowUp") { e.preventDefault(); open(); } });
    menu.addEventListener("click", function (e) { var o = e.target.closest(".lang__opt"); if (o) choose(o.dataset.lang); });
    menu.addEventListener("keydown", function (e) {
      if (e.key === "ArrowDown") { e.preventDefault(); setActive(active + 1); }
      else if (e.key === "ArrowUp") { e.preventDefault(); setActive(active - 1); }
      else if (e.key === "Home") { e.preventDefault(); setActive(0); }
      else if (e.key === "End") { e.preventDefault(); setActive(opts.length - 1); }
      else if (e.key === "Enter" || e.key === " ") { e.preventDefault(); if (active >= 0) choose(opts[active].dataset.lang); }
      else if (e.key === "Escape" || e.key === "Tab") close(e.key === "Escape");
    });
    document.addEventListener("pointerdown", function (e) { if (!box.contains(e.target)) close(); });
  }
  window.SiteI18n = { setVersion: function (v, d) { version = v; date = d; apply(); }, t: t, names: NAMES, lang: function () { return lang; }, choose: pick };
  apply();
})();
