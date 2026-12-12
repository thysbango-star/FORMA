#!/usr/bin/env python3
"""Build rovian-catalog.json from each app's real GitHub release.

For every app in catalog/apps.json with a repo, finds the release (the given tag, or the latest
non-prerelease release), downloads each matching asset, and records its version, URL, size and
SHA-256. An app with no matching asset for a platform is left out for that platform, so the
installer can only offer what really exists. Signs the catalogue with Ed25519 when the
CATALOG_SIGNING_KEY environment variable holds a PEM private key; otherwise writes it unsigned.

Needs the GitHub CLI (gh) with a token, and openssl for signing.
"""
import datetime, fnmatch, hashlib, json, os, subprocess, sys, tempfile

def gh_json(*args):
    return json.loads(subprocess.check_output(["gh", "api", *args]))

def release(repo, tag):
    try:
        return gh_json(f"repos/{repo}/releases/tags/{tag}") if tag else gh_json(f"repos/{repo}/releases/latest")
    except subprocess.CalledProcessError:
        return None

def sha256_of(repo, tag, name, work):
    subprocess.check_call(["gh", "release", "download", tag, "-R", repo, "-p", name, "-D", work, "--clobber"])
    h = hashlib.sha256()
    with open(os.path.join(work, name), "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    os.remove(os.path.join(work, name))
    return h.hexdigest()

def main(src, out):
    spec = json.load(open(src))
    apps = []
    work = tempfile.mkdtemp()
    for app in spec["apps"]:
        entry = {"id": app["id"], "name": app["name"], "required": bool(app.get("required"))}
        packages, status = {}, {}
        if app.get("repo"):
            rel = release(app["repo"], app.get("tag"))
            for platform, pattern in app.get("assets", {}).items():
                asset = next((a for a in (rel or {}).get("assets", []) if fnmatch.fnmatch(a["name"], pattern)), None)
                if not asset:
                    status[platform] = "coming_soon"
                    continue
                packages[platform] = {
                    "version": rel["tag_name"],
                    "published": rel.get("published_at"),
                    "file": asset["name"],
                    "url": asset["browser_download_url"],
                    "size": asset["size"],
                    "sha256": sha256_of(app["repo"], rel["tag_name"], asset["name"], work),
                }
        if app.get("status"):
            status["all"] = app["status"]
        if packages:
            entry["packages"] = packages
        if status:
            entry["status"] = status
        apps.append(entry)
    catalog = {
        "version": 1,
        "generated": datetime.datetime.now(datetime.timezone.utc).replace(microsecond=0).isoformat(),
        "apps": apps,
    }
    body = json.dumps(catalog, indent=2, sort_keys=False).encode()
    with open(out, "wb") as f:
        f.write(body)
    key = os.environ.get("CATALOG_SIGNING_KEY", "").strip()
    if key:
        with tempfile.NamedTemporaryFile("w", delete=False) as k:
            k.write(key + "\n")
        subprocess.check_call(["openssl", "pkeyutl", "-sign", "-inkey", k.name, "-rawin", "-in", out, "-out", out + ".sig"])
        os.remove(k.name)
        print("signed", out + ".sig")
    else:
        print("CATALOG_SIGNING_KEY not set: catalogue written unsigned", file=sys.stderr)
    print(json.dumps(catalog, indent=2))

if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "catalog/apps.json",
         sys.argv[2] if len(sys.argv) > 2 else "rovian-catalog.json")
