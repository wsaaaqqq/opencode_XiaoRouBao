#!/usr/bin/env python3
"""Create/update the Gitee release and upload the APK asset using GITEE_TOKEN."""
import json
import os
import sys
import urllib.error
import urllib.parse
import urllib.request
import uuid

apk_path, tag, version_name, version_code, sha, expected_url = sys.argv[1:7]
owner = os.environ.get("GITEE_OWNER", "haitao666")
repo = os.environ.get("GITEE_REPO", "opencode_XiaoRouBao")
token = os.environ.get("GITEE_TOKEN", "")
asset_name = os.path.basename(apk_path)
if not token:
    raise SystemExit("GITEE_TOKEN is empty")
api = f"https://gitee.com/api/v5/repos/{owner}/{repo}"
headers = {"Authorization": f"token {token}", "Accept": "application/json"}


def authorized(url):
    parsed = urllib.parse.urlsplit(url)
    query = urllib.parse.parse_qsl(parsed.query)
    if not any(key == "access_token" for key, _ in query):
        query.append(("access_token", token))
    return urllib.parse.urlunsplit(
        (parsed.scheme, parsed.netloc, parsed.path, urllib.parse.urlencode(query), parsed.fragment)
    )


def request(url, method="GET", data=None, content_type=None, allow_not_found=False):
    url = authorized(url)
    req = urllib.request.Request(url, data=data, method=method, headers=dict(headers))
    if content_type:
        req.add_header("Content-Type", content_type)
    try:
        with urllib.request.urlopen(req, timeout=180) as r:
            body = r.read()
            return r.status, json.loads(body.decode()) if body else None
    except urllib.error.HTTPError as e:
        if allow_not_found and e.code == 404:
            return 404, None
        print(
            f"Gitee API {method} {url.split('?')[0]} -> HTTP {e.code}: {e.read().decode(errors='replace')[:400]}",
            file=sys.stderr,
        )
        raise


# Find release by tag; Gitee may return JSON null or HTTP 404 for a missing release.
_, release = request(
    f"{api}/releases/tags/{urllib.parse.quote(tag)}",
    allow_not_found=True,
)
if not isinstance(release, dict):
    body = json.dumps(
        {
            "tag_name": tag,
            "name": f"小肉包 Android {version_name}",
            "body": f"小肉包 Android {version_name} ({version_code})\n\nSHA-256: `{sha}`",
            "target_commitish": "main",
            "prerelease": False,
        }
    ).encode()
    _, release = request(
        f"{api}/releases?access_token={urllib.parse.quote(token)}",
        method="POST",
        data=body,
        content_type="application/json",
    )
release_id = release.get("id")
if not release_id:
    raise SystemExit(f"Gitee release create failed: {release}")

# Replace any existing asset with the same name so workflow re-runs stay idempotent.
_, detail = request(f"{api}/releases/{release_id}")
for item in (detail or {}).get("attach_files") or []:
    if item.get("name") == asset_name:
        attach_id = item.get("id")
        if attach_id:
            request(
                f"{api}/releases/{release_id}/attach_files/{attach_id}?access_token={urllib.parse.quote(token)}",
                method="DELETE",
            )

# Upload APK as multipart/form-data.
boundary = "----nopc" + uuid.uuid4().hex
with open(apk_path, "rb") as f:
    apk_bytes = f.read()
parts = [
    (
        f"--{boundary}\r\n"
        f"Content-Disposition: form-data; name=\"file\"; filename=\"{asset_name}\"\r\n"
        "Content-Type: application/vnd.android.package-archive\r\n\r\n"
    ).encode(),
    apk_bytes,
    f"\r\n--{boundary}--\r\n".encode(),
]
upload_url = f"{api}/releases/{release_id}/attach_files?access_token={urllib.parse.quote(token)}"
req = urllib.request.Request(
    upload_url,
    data=b"".join(parts),
    method="POST",
    headers={
        "Authorization": f"token {token}",
        "Content-Type": f"multipart/form-data; boundary={boundary}",
        "Accept": "application/json",
    },
)
try:
    with urllib.request.urlopen(req, timeout=300) as r:
        result = json.loads(r.read().decode())
except urllib.error.HTTPError as e:
    raise SystemExit(
        f"Gitee attach upload failed: HTTP {e.code}: {e.read().decode(errors='replace')[:500]}"
    )

_, detail = request(f"{api}/releases/{release_id}")
files = (detail or {}).get("attach_files") or []
url = None
for item in files:
    if item.get("name") == asset_name:
        url = item.get("browser_download_url") or item.get("browserDownloadUrl")
        if not url:
            url = item.get("browser_download_url")
        break
if not url and isinstance(result, dict):
    url = result.get("browser_download_url") or result.get("browserDownloadUrl")
print(f"Gitee APK url: {url or '(not reported)'}")
print(f"Manifest mirror: {expected_url}")
if url and url != expected_url:
    print("WARNING: Gitee asset URL differs from manifest mirrorUrls", file=sys.stderr)
print(f"Gitee release {tag} ready, sha256={sha}")
