/* Search in the documentation: Ctrl K or "/", in the home page and in the docs. The index of each
   language is a small file, loaded the first time the search is opened. */
(function () {
  var box = document.querySelector(".finder");
  if (!box || !box.showModal) return;
  var input = box.querySelector("input"), list = box.querySelector("ul"), loaded = {}, items = [], active = 0;
  function fold(s) { return s.toLowerCase().normalize("NFD").replace(/[\u0300-\u036f]/g, ""); }
  function load() {
    var url = box.dataset.index;
    loaded[url] = loaded[url] || fetch(url).then(function (r) { if (!r.ok) throw 0; return r.json(); }).then(function (rows) {
      return rows.map(function (r) { return { slug: r[0], page: r[1], id: r[2], head: r[3], text: r[4], fp: fold(r[1]), fh: fold(r[3]), ft: fold(r[4]) }; });
    });
    loaded[url].catch(function () { delete loaded[url]; });
    return loaded[url];
  }
  function find(rows, q) {
    var words = fold(q).split(/\s+/).filter(Boolean);
    if (!words.length) return rows.filter(function (r) { return !r.id; }).slice(0, 8);
    return rows.map(function (r) {
      var score = 0;
      for (var i = 0; i < words.length; i++) {
        var w = words[i], s = (r.id ? 0 : r.fp.indexOf(w) >= 0 ? 12 : 0) + (r.fh.indexOf(w) >= 0 ? 8 : 0) + (r.ft.indexOf(w) >= 0 ? 3 : 0);
        if (!s) return null;
        score += s;
      }
      return { r: r, s: score };
    }).filter(Boolean).sort(function (a, b) { return b.s - a.s; }).slice(0, 12).map(function (x) { return x.r; });
  }
  function piece(r, q) {
    var w = fold(q).split(/\s+/)[0] || "", at = w ? r.ft.indexOf(w) : -1, from = Math.max(0, at - 40);
    return (from ? "…" : "") + r.text.slice(from, from + 120) + (r.text.length > from + 120 ? "…" : "");
  }
  function mark(i) {
    active = i;
    items.forEach(function (el, k) { el.classList.toggle("is-on", k === i); });
    if (items[i]) items[i].scrollIntoView({ block: "nearest" });
  }
  function show() {
    var q = input.value;
    load().then(function (rows) {
      if (q !== input.value) return;
      list.textContent = "";
      items = find(rows, q).map(function (r) {
        var li = document.createElement("li"), a = document.createElement("a"), b = document.createElement("b"), s = document.createElement("span");
        a.href = box.dataset.base + r.slug + "/" + (r.id ? "#" + r.id : "");
        b.textContent = r.head ? r.page + " › " + r.head : r.page;
        s.textContent = piece(r, q);
        a.append(b, s); li.append(a); list.append(li);
        return a;
      });
      if (!items.length) { var li = document.createElement("li"); li.className = "finder__none"; li.textContent = box.dataset.none; list.append(li); }
      mark(0);
    }).catch(function () { list.textContent = ""; items = []; });
  }
  function open() { if (box.open) return; box.showModal(); input.value = ""; show(); input.focus(); }
  document.querySelectorAll("[data-find]").forEach(function (b) { b.addEventListener("click", open); });
  document.addEventListener("keydown", function (e) {
    var typing = /^(INPUT|TEXTAREA|SELECT)$/.test(e.target.tagName);
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "k") { e.preventDefault(); open(); }
    else if (e.key === "/" && !typing) { e.preventDefault(); open(); }
  });
  input.addEventListener("input", show);
  input.addEventListener("keydown", function (e) {
    if (e.key === "ArrowDown" || e.key === "ArrowUp") { e.preventDefault(); if (items.length) mark((active + (e.key === "ArrowDown" ? 1 : -1) + items.length) % items.length); }
    else if (e.key === "Enter" && items[active]) { e.preventDefault(); items[active].click(); }
  });
  box.addEventListener("click", function (e) { if (e.target === box || e.target.closest("a")) box.close(); });
})();
