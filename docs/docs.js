/* The documentation: menu on phones, language offer, copy buttons, and what comes from GitHub. */
(function () {
  var body = document.body, lang = document.documentElement.lang, KEY = "monitor-site-lang";
  // Links to the sections of the former one-page guide
  if (!body.dataset.slug && location.hash) {
    var old = { look: "settings" }, id = location.hash.slice(1);
    id = old[id] || id;
    if (document.querySelector('.dnav a[href="' + id + '/"]')) location.replace(id + "/");
  }

  var menu = document.querySelector(".dmenu"), nav = document.getElementById("dnav");
  function toggle(on) { body.classList.toggle("nav-open", on); menu.setAttribute("aria-expanded", String(on)); }
  menu.addEventListener("click", function () { toggle(!body.classList.contains("nav-open")); });
  document.addEventListener("keydown", function (e) { if (e.key === "Escape" && body.classList.contains("nav-open")) { toggle(false); menu.focus(); } });
  document.querySelector(".dwrap").addEventListener("click", function (e) { if (e.target === e.currentTarget || !nav.contains(e.target)) toggle(false); });
  var cur = nav.querySelector("[aria-current]");
  if (cur && nav.scrollHeight > nav.clientHeight) nav.scrollTop = cur.offsetTop - nav.clientHeight / 2;

  var picker = document.querySelector(".glang");
  document.addEventListener("pointerdown", function (e) { if (!picker.contains(e.target)) picker.open = false; });
  picker.querySelectorAll("a").forEach(function (a) { a.addEventListener("click", function () { save(a.lang); }); });
  function save(code) { try { localStorage.setItem(KEY, code); } catch (e) {} }

  // This page exists in the reader's language: offered once, unless they chose or refused
  var saved = null, langs = window.DOC_LANGS || {}, offer = document.querySelector(".offer");
  try { saved = localStorage.getItem(KEY); } catch (e) {}
  var want = saved || (navigator.languages || [navigator.language || ""]).map(function (l) { l = l.toLowerCase().split("-")[0]; return l === "in" ? "id" : l; })
    .filter(function (l) { return langs[l]; })[0];
  var target = want && want !== lang && picker.querySelector('a[lang="' + want + '"]');
  if (target && langs[want]) {
    offer.lang = want; if (want === "ar") offer.dir = "rtl"; else offer.dir = "ltr";
    offer.querySelector("span").textContent = langs[want][1];
    var go = offer.querySelector("a"); go.textContent = langs[want][2]; go.href = target.href;
    go.addEventListener("click", function () { save(want); });
    offer.querySelector("button").addEventListener("click", function () { save(lang); offer.hidden = true; });
    offer.hidden = false;
  }

  document.querySelectorAll("[data-copy]").forEach(function (b) {
    var text = b.textContent;
    b.addEventListener("click", function () {
      navigator.clipboard.writeText(b.parentNode.querySelector("code").textContent).then(function () {
        b.textContent = b.dataset.done;
        setTimeout(function () { b.textContent = text; }, 1600);
      }).catch(function () {});
    });
  });

  // The section being read
  var links = [].slice.call(document.querySelectorAll(".dtoc a"));
  if (links.length) {
    var heads = links.map(function (a) { return document.getElementById(a.hash.slice(1)); });
    var onScroll = function () {
      var now = 0;
      heads.forEach(function (h, i) { if (h && h.getBoundingClientRect().top < 140) now = i; });
      links.forEach(function (a, i) { a.classList.toggle("is-on", i === now); });
    };
    addEventListener("scroll", onScroll, { passive: true }); onScroll();
  }

  function failed(el) {
    var a = document.createElement("a"), p = document.createElement("p");
    a.href = "https://github.com/kevxngg/monitor-root/releases"; a.textContent = "GitHub Releases";
    p.lang = lang; p.dir = document.documentElement.dir || "ltr";
    p.append(el.dataset.fail + " ", a); el.replaceChildren(p);
  }
  var sum = document.querySelector("[data-sum]"), log = document.querySelector("[data-log]");
  if (sum) GH.releases().then(function (r) {
    if (!r[0] || !r[0].sha) throw 0;
    sum.querySelector("code").textContent = r[0].sha + "  " + (r[0].file || "MonitorRoot.apk") + "  (" + r[0].v + ")";
  }).catch(function () { failed(sum); });
  if (log) GH.releases().then(function (list) {
    log.innerHTML = list.map(function (r, i) {
      return '<details' + (i ? "" : " open") + '><summary><b></b><time></time></summary><div>' + GH.notes(r.body) + "</div></details>";
    }).join("");
    [].forEach.call(log.children, function (el, i) {
      el.id = "v" + list[i].v; el.querySelector("b").textContent = list[i].v; el.querySelector("time").textContent = GH.day(list[i].date, lang);
    });
    var at = location.hash && document.getElementById(location.hash.slice(1));
    if (at) { at.open = true; at.scrollIntoView(); }
  }).catch(function () { failed(log); });
})();
