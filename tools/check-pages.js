// What is written here is CC0 (see NOTICE.md).
//
// Checks the manual as GitHub Pages would serve it (the docs/ folder published at
// https://<owner>.github.io/<repo>/): runs docs/book/book.js on every page with that
// location, then checks every link: on the site it must be a file under docs/,
// rewritten to github.com it must be a file in the repository.
//
//   node tools/check-pages.js <owner> <repo>       (from the repository root)
const fs = require("fs"), path = require("path"), vm = require("vm");
const repoRoot = process.cwd(), host = (process.argv[2] || "owner") + ".github.io", repo = process.argv[3] || "repo";
const js = fs.readFileSync(path.join(repoRoot, "docs/book/book.js"), "utf8");
const blob = `https://github.com/${host.split(".")[0]}/${repo}/blob/HEAD/`;
let pages = 0, links = 0, toGithub = 0, onPages = 0, bad = [];
function walk(d) { for (const f of fs.readdirSync(d)) { const p = path.join(d, f);
  if (fs.statSync(p).isDirectory()) walk(p); else if (p.endsWith(".html")) check(p); } }
function check(file) {
  const html = fs.readFileSync(file, "utf8");
  const root = (html.match(/<body data-root="([^"]*)"/) || [])[1];
  if (root === undefined) return;
  pages++;
  const rel = path.relative(path.join(repoRoot, "docs"), file).split(path.sep).join("/");
  const loc = new URL(`https://${host}/${repo}/${rel}`);
  const as = [...html.matchAll(/<a [^>]*href="([^"]*)"/g)].map(m => ({ raw: m[1].replace(/&amp;/g, "&"), href: null,
    getAttribute() { return this.raw; } }));
  const ctx = { location: loc, URL, window: {}, document: {
    body: { getAttribute: () => root }, getElementById: () => null, querySelector: () => null,
    querySelectorAll: () => as, addEventListener() {} } };
  vm.runInNewContext(js, ctx);
  for (const a of as) {
    if (/^(mailto:|#)/.test(a.raw)) continue;
    links++;
    let target = a.href !== null ? a.href : new URL(a.raw, loc).href;
    if (target.startsWith(blob)) {
      toGithub++;
      const p = decodeURIComponent(new URL(target).pathname.slice(blob.length - `https://github.com`.length));
      if (!fs.existsSync(path.join(repoRoot, p))) bad.push(`${rel}: ${a.raw} -> ${target} (no such repo file)`);
    } else if (target.startsWith(`https://${host}/`)) {
      onPages++;
      const u = new URL(target), pre = `/${repo}/`;
      if (!u.pathname.startsWith(pre)) { bad.push(`${rel}: ${a.raw} -> ${target} (outside the site)`); continue; }
      let p = path.join(repoRoot, "docs", decodeURIComponent(u.pathname.slice(pre.length)));
      if (p.endsWith("/")) p = path.join(p, "index.html");
      if (!fs.existsSync(p)) bad.push(`${rel}: ${a.raw} -> ${target} (not published)`);
    }
  }
}
walk(path.join(repoRoot, "docs/book"));
console.log(`pages ${pages}, links ${links}: ${onPages} on Pages, ${toGithub} to github.com, ${links - onPages - toGithub} external`);
console.log(`broken: ${bad.length}`); bad.slice(0, 15).forEach(b => console.log("  " + b));
if (bad.length) process.exit(1);
