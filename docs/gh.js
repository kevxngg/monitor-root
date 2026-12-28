/* What GitHub publishes about the project: releases, stars, commits. Asked once an hour per tab, and
   only when a page needs it. Every function returns a promise; it fails if GitHub does not answer. */
window.GH = (function () {
  var API = "https://api.github.com/repos/kevxngg/monitor-root";
  function cached(key, load) {
    try {
      var hit = JSON.parse(sessionStorage.getItem("gh-" + key));
      if (hit && Date.now() - hit.at < 36e5) return Promise.resolve(hit.data);
    } catch (e) {}
    return load().then(function (data) {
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
    var apk = r.assets.filter(function (a) { return /\.apk$/.test(a.name); })[0] || {};
    var m = /([\d.]+)\s*$/.exec(r.name || "");
    return { v: m ? m[1] : r.tag_name, date: r.published_at, body: r.body || "", url: r.html_url, size: apk.size || 0,
      sha: (apk.digest || "").replace("sha256:", ""), n: r.assets.reduce(function (s, a) { return s + (/\.apk$/.test(a.name) ? a.download_count : 0); }, 0) };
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
  return { releases: releases, repo: repo, commits: commits, notes: notes, day: day };
})();
