#!/usr/bin/env python3
"""Build rovian-catalog.json from each app's real GitHub release.

For every app in catalog/apps.json with a repo, finds the release (the given tag, or the latest
non-prerelease release), downloads each matching asset, and records its version, URL, size and
SHA-256. An app with no matching asset for a platform is left out for that platform, so the
installer can only offer what really exists. Signs the catalogue with Ed25519 when the
CATALOG_SIGNING_KEY environment variable holds a PEM private key; otherwise writes it unsigned.

Android packages also carry the APK's own package name, versionCode, versionName, target SDK and the
permissions it asks for (read with aapt2), so apps compare versions by number instead of by tag text. Each app also gets its release
notes, and "building" while a build is running on its main branch, so the Rovian app can say an
update is on its way. Hashes and versions from the previous catalogue are reused for assets that
haven't changed, so hourly runs stay cheap.

Needs the GitHub CLI (gh) with a token, and openssl for signing.
"""
import datetime, fnmatch, glob, hashlib, json, os, re, subprocess, sys, tempfile, urllib.request

def gh_json(*args):
    return json.loads(subprocess.check_output(["gh", "api", *args]))

def release(repo, tag):
    try:
        return gh_json(f"repos/{repo}/releases/tags/{tag}") if tag else gh_json(f"repos/{repo}/releases/latest")
    except subprocess.CalledProcessError:
        return None

def aapt2():
    sdk = os.environ.get("ANDROID_HOME") or os.environ.get("ANDROID_SDK_ROOT") or "/usr/local/lib/android/sdk"
    found = sorted(glob.glob(os.path.join(sdk, "build-tools", "*", "aapt2")))
    return found[-1] if found else None

def apk_info(path):
    """package name, versionCode and versionName from the APK itself."""
    tool = aapt2()
    if not tool:
        return {}
    try:
        out = subprocess.check_output([tool, "dump", "badging", path], stderr=subprocess.DEVNULL, text=True)
    except subprocess.CalledProcessError:
        return {}
    m = re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']*)'", out)
    if not m:
        return {}
    perms = sorted(set(re.findall(r"uses-permission(?:-sdk-23)?: name='([^']+)'", out)))
    sdk = re.search(r"targetSdkVersion:'(\d+)'", out)
    return {"package": m.group(1), "versionCode": int(m.group(2)), "versionName": m.group(3),
            "permissions": perms, "targetSdk": int(sdk.group(1)) if sdk else None}

def inspect(repo, tag, name, work, android):
    """SHA-256 of a release asset, plus the APK's version for Android."""
    subprocess.check_call(["gh", "release", "download", tag, "-R", repo, "-p", name, "-D", work, "--clobber"])
    path = os.path.join(work, name)
    h = hashlib.sha256()
    with open(path, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""):
            h.update(chunk)
    info = apk_info(path) if android else {}
    os.remove(path)
    return h.hexdigest(), info

def previous_catalog():
    """The catalogue already published, to reuse hashes for assets that haven't changed."""
    repo = os.environ.get("GITHUB_REPOSITORY", "thysbango-star/FORMA")
    try:
        with urllib.request.urlopen(f"https://raw.githubusercontent.com/{repo}/catalog/rovian-catalog.json", timeout=20) as r:
            old = json.load(r)
        return {(a["id"], p): pkg for a in old.get("apps", []) for p, pkg in a.get("packages", {}).items()}
    except Exception:
        return {}

def building(repo):
    """The newest build running (or queued) on the repo's main branch, if any."""
    for state in ("in_progress", "queued"):
        try:
            runs = gh_json(f"repos/{repo}/actions/runs?branch=main&status={state}&per_page=5").get("workflow_runs", [])
        except subprocess.CalledProcessError:
            return None
        # Only an app build counts as "on its way": not this catalogue's own runs, films or other housekeeping.
        runs = [r for r in runs if r.get("event") in ("push", "workflow_dispatch")
                and not re.search(r"catalog|film|pages", (r.get("path") or "") + " " + (r.get("name") or ""), re.I)]
        if runs:
            r = runs[0]
            return {"since": r.get("run_started_at") or r.get("created_at"), "title": (r.get("display_title") or "")[:140]}
    return None

def notes_of(rel):
    body = (rel or {}).get("body") or ""
    body = re.sub(r"\r\n?", "\n", body).strip()
    return body[:4000]

def main(src, out):
    spec = json.load(open(src))
    apps = []
    work = tempfile.mkdtemp()
    old = previous_catalog()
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
                android = platform == "android"
                prev = old.get((app["id"], platform), {})
                if prev.get("assetId") == asset["id"] and prev.get("updated") == asset.get("updated_at") and prev.get("sha256") \
                        and (not android or (prev.get("versionCode") and "permissions" in prev)):
                    sha, info = prev["sha256"], {k: prev[k] for k in ("package", "versionCode", "versionName", "permissions", "targetSdk") if k in prev}
                else:
                    sha, info = inspect(app["repo"], rel["tag_name"], asset["name"], work, android)
                packages[platform] = {
                    "version": rel["tag_name"],
                    "published": rel.get("published_at"),
                    "file": asset["name"],
                    "url": asset["browser_download_url"],
                    "size": asset["size"],
                    "sha256": sha,
                    "assetId": asset["id"],
                    "updated": asset.get("updated_at"),
                    **info,
                }
            if rel and notes_of(rel):
                entry["notes"] = notes_of(rel)
            b = building(app["repo"])
            if b:
                entry["building"] = b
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
