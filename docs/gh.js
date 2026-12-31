/* What GitHub publishes about the project: releases, stars, commits. Asked once an hour per tab, and
   only when a page needs it. Every function returns a promise; it fails if GitHub does not answer. */
window.GH = (function () {
  var API = "https://api.github.com/repos/kevxngg/monitor-root";
  var asked = {};
  function cached(key, load) {
    try {
      var hit = JSON.parse(sessionStorage.getItem("gh-" + key));
      if (hit && Date.now() - hit.at < 36e5) return Promise.resolve(hit.data);
    } catch (e) {}
    return asked[key] = asked[key] || load().then(function (data) {
      try { sessionStorage.setItem("gh-" + key, JSON.stringify({ at: Date.now(), data: data })); } catch (e) {}
      return data;
    });
  }
  function get(path) {
    return fetch(API + path, { headers: { Accept: "application/vnd.github+json" } }).then(function (r) {
      if (!r.ok) throw new Error("GitHub " + r.status);
      return r;
    });
  }
  function trim(r) {
    // Each release has the same APK twice: with the version in its name, and with the fixed name older apps ask for
    var apks = r.assets.filter(function (a) { return /\.apk$/.test(a.name); });
    var apk = apks.filter(function (a) { return /^Monitor-Root-/.test(a.name); })[0] || apks[0] || {};
    var m = /([\d.]+)\s*$/.exec(r.name || "");
    return { v: m ? m[1] : r.tag_name, date: r.published_at, body: r.body || "", url: r.html_url, size: apk.size || 0,
      file: apk.name || "", get: apk.browser_download_url || "",
      sha: (apk.digest || "").replace("sha256:", ""), n: apks.reduce(function (s, a) { return s + a.download_count; }, 0) };
  }
  function releases() {
    return cached("releases", function () {
      function page(n) {
        return get("/releases?per_page=100&page=" + n).then(function (r) { return r.json(); }).then(function (list) {
          var mine = list.filter(function (r) { return !r.draft; }).map(trim);
          return list.length === 100 ? page(n + 1).then(function (more) { return mine.concat(more); }) : mine;
        });
      }
      return page(1);
    });
  }
  function repo() {
    return cached("repo", function () {
      return get("").then(function (r) { return r.json(); }).then(function (r) { return { stars: r.stargazers_count, forks: r.forks_count }; });
    });
  }
  function commits() {
    return cached("commits", function () {
      return get("/commits?per_page=1").then(function (r) {
        var m = /[?&]page=(\d+)>; rel="last"/.exec(r.headers.get("Link") || "");
        if (!m) throw new Error("no count");
        return +m[1];
      });
    });
  }
  function esc(x) { return x.replace(/&/g, "&amp;").replace(/</g, "&lt;").replace(/>/g, "&gt;").replace(/"/g, "&quot;"); }
  function inline(x) {
    return esc(x).replace(/\*\*(.+?)\*\*/g, "<strong>$1</strong>").replace(/`(.+?)`/g, "<code>$1</code>")
      .replace(/\[([^\]]+)\]\((https:\/\/[^)\s]+)\)/g, '<a href="$2">$1</a>');
  }
  /* Release notes: headings, lists and paragraphs; everything else is shown as text. */
  function notes(md) {
    var out = "", open = false;
    md.split(/\r?\n/).forEach(function (line) {
      var l = line.trim();
      if (!/^[-*] /.test(l) && open) { out += "</ul>"; open = false; }
      if (/^#{1,4} /.test(l)) {
        var title = l.replace(/^#+ /, "");
        out += '<h3 class="' + (/fix/i.test(title) ? "is-fix" : /improv/i.test(title) ? "is-imp" : "") + '">' + inline(title) + "</h3>";
      } else if (/^[-*] /.test(l)) {
        if (!open) { out += "<ul>"; open = true; }
        out += "<li>" + inline(l.slice(2)) + "</li>";
      } else if (l && !/^(---|<|!\[|\|)/.test(l)) out += "<p>" + inline(l) + "</p>";
    });
    return out + (open ? "</ul>" : "");
  }
  function day(iso, lang) { return new Date(iso).toLocaleDateString(lang, { year: "numeric", month: "short", day: "numeric" }); }
  /* The download buttons carry a fixed link, which always works. Once the release is known they give the file named with its version. */
  function links() {
    var all = document.querySelectorAll('a[href$="/releases/latest/download/MonitorRoot.apk"]');
    if (all.length) releases().then(function (list) {
      var url = list[0] && list[0].get;
      if (url && url.indexOf("https://github.com/kevxngg/monitor-root/releases/download/") === 0) all.forEach(function (a) { a.href = url; });
    }).catch(function () {});
  }
  if (document.readyState === "loading") document.addEventListener("DOMContentLoaded", links); else links();
  return { releases: releases, repo: repo, commits: commits, notes: notes, day: day };
})();
