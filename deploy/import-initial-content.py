"""One-time import into a new blog database, through the loopback admin API.

Rejects unknown existing articles. Only removes the known V13 seed after the
selected article and all public BOS images have been verified. Never logs credentials.
"""
import argparse
import hashlib
import json
from http.cookies import SimpleCookie
from pathlib import Path
import urllib.error
import urllib.parse
import urllib.request
import uuid


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--bundle", required=True)
    parser.add_argument("--environment-file", required=True)
    parser.add_argument("--result", required=True)
    args = parser.parse_args()
    folder = Path(args.bundle).resolve().parent
    bundle = json.loads(Path(args.bundle).read_text(encoding="utf-8-sig"))
    assert bundle["format"] == 1 and bundle["postCount"] == 1 and len(bundle["posts"]) == 1
    post = bundle["posts"][0]
    assert post["slug"] == "thoughts-on-eventual-consistency"
    manifest = json.loads((folder / "manifest.json").read_text(encoding="utf-8"))
    sha = lambda data: hashlib.sha256(data).hexdigest()
    assert sha(post["contentMarkdown"].encode()) == manifest["markdownSha256"]
    media = []
    for asset in bundle["assets"]:
        file = (folder / asset["file"]).resolve()
        assert file.is_relative_to(folder / "media")
        data = file.read_bytes()
        assert len(data) == asset["size"] and sha(data) == asset["sha256"]
        media.append((asset, file.name, data))

    env = {}
    for line in Path(args.environment_file).read_text().splitlines():
        if line.strip() and not line.lstrip().startswith("#"):
            key, value = line.split("=", 1)
            env[key] = value.strip().strip('"')
    origin = "http://127.0.0.1:8080"
    opener = urllib.request.build_opener(urllib.request.ProxyHandler({}))
    cookies = {}
    cookie_checks = {}

    def api(endpoint, method="GET", payload=None, multipart=None, csrf=True):
        headers = {}
        body = None
        if cookies:
            headers["Cookie"] = "; ".join(key + "=" + value for key, value in cookies.items())
        if method not in ("GET", "HEAD") and csrf and "XSRF-TOKEN" in cookies:
            headers["X-XSRF-TOKEN"] = urllib.parse.unquote(cookies["XSRF-TOKEN"])
        if payload is not None:
            body = json.dumps(payload, ensure_ascii=False).encode()
            headers["Content-Type"] = "application/json; charset=utf-8"
        if multipart is not None:
            name, data = multipart
            boundary = "blog-import-" + uuid.uuid4().hex
            body = ("--" + boundary + '\r\nContent-Disposition: form-data; name="file"; filename="'
                    + name + '"\r\nContent-Type: image/png\r\n\r\n').encode() + data
            body += ("\r\n--" + boundary + "--\r\n").encode()
            headers["Content-Type"] = "multipart/form-data; boundary=" + boundary
        request = urllib.request.Request(origin + endpoint, data=body, headers=headers, method=method)
        try:
            response = opener.open(request, timeout=90)
        except urllib.error.HTTPError as error:
            raise RuntimeError("Admin API failed: " + endpoint + " HTTP " + str(error.code)) from None
        with response:
            for header in response.headers.get_all("Set-Cookie", []):
                parsed = SimpleCookie()
                parsed.load(header)
                for key, value in parsed.items():
                    cookies[key] = value.value
                    cookie_checks[key] = {"secure": bool(value["secure"]),
                                          "httpOnly": bool(value["httponly"]),
                                          "sameSite": value["samesite"]}
            raw = response.read()
            return json.loads(raw) if raw else None

    api("/api/auth/login", "POST", {"username": env["BLOG_ADMIN_USERNAME"],
                                   "password": env["BLOG_ADMIN_PASSWORD"]}, csrf=False)
    api("/api/auth/me")
    existing = api("/api/admin/posts")
    allowed = {"eventually-consistent-revisited", post["slug"]}
    assert all(row["slug"] in allowed for row in existing), "Target contains unrelated articles; refusing import"
    # This script is for the first import. A completed import should be reviewed rather than overwritten.
    assert all(row["slug"] != post["slug"] for row in existing), "Selected article already exists"
    assert len(existing) <= 1
    categories = api("/api/admin/categories")
    category = next((row for row in categories if row["slug"] == post["category"]["slug"]), None)
    if category is None:
        source = post["category"]
        category = api("/api/admin/categories", "POST", {key: source.get(key) for key in
                       ("name", "slug", "icon", "description")})

    replacements = {}
    for asset, name, data in media:
        uploaded = api("/api/admin/uploads/images", "POST", multipart=(name, data))
        url = uploaded["url"]
        assert url.startswith("https://etge209.bj.bcebos.com/blog-images/")
        assert uploaded["size"] == len(data)
        with opener.open(url, timeout=30) as response:
            downloaded = response.read(len(data) + 1)
            assert response.status == 200 and response.headers.get_content_type() == "image/png"
            assert sha(downloaded) == asset["sha256"], "Public BOS image differs from source"
        replacements[asset["sourceUrl"]] = url

    markdown = post["contentMarkdown"]
    for old, new in replacements.items():
        markdown = markdown.replace(old, new)
    assert "/uploads/" not in markdown
    payload = {key: post.get(key) for key in ("title", "slug", "summary", "coverUrl", "status", "commentsEnabled")}
    payload["coverUrl"] = replacements.get(payload["coverUrl"], payload["coverUrl"]) or ""
    payload.update(contentMarkdown=markdown, categoryId=category["id"])
    created = api("/api/admin/posts", "POST", payload)
    public = api("/api/posts/" + post["slug"])
    assert public["contentMarkdown"] == markdown and public["title"] == post["title"]
    assert public["status"] == "PUBLISHED" and public["commentsEnabled"] is False
    profile = {key: value for key, value in bundle["siteProfile"].items() if key != "id"}
    for key in ("avatarUrl", "bootCoverImageUrl"):
        profile[key] = replacements.get(profile.get(key), profile.get(key))
    api("/api/admin/site-profile", "PUT", profile)
    for row in existing:
        assert row["slug"] == "eventually-consistent-revisited"
        api("/api/admin/posts/" + str(row["id"]), "DELETE")
    final = api("/api/admin/posts")
    assert len(final) == 1 and final[0]["slug"] == post["slug"]
    assert api("/api/site-profile")["displayName"] == profile["displayName"]
    result = {"postCount": 1, "slug": post["slug"], "id": created["id"],
              "markdownSha256": sha(markdown.encode()), "imageMappings": replacements,
              "publicImagesVerified": True, "cookies": cookie_checks}
    Path(args.result).write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding="utf-8")
    print(json.dumps({"postCount": 1, "slug": post["slug"], "images": len(replacements), "verified": True}))


if __name__ == "__main__":
    main()
