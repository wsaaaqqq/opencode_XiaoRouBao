#!/usr/bin/env python3
"""Create/update the Gitee release and upload the APK asset using GITEE_TOKEN."""
import json
import os
import subprocess
import sys
import tempfile
import urllib.error
import urllib.parse
import urllib.request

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

# Upload APK with curl streaming. Gitee can be slow for ~50 MB assets from CI,
# so do not buffer the whole file in Python or use a short socket timeout.
upload_url = f"{api}/releases/{release_id}/attach_files?access_token={urllib.parse.quote(token)}"
apk_abs = os.path.abspath(apk_path)
with tempfile.TemporaryDirectory(prefix="gitee-upload-") as tmp:
    config_path = os.path.join(tmp, "curl.cfg")
    response_path = os.path.join(tmp, "response.json")
    fd = os.open(config_path, os.O_WRONLY | os.O_CREAT | os.O_TRUNC, 0o600)
    with os.fdopen(fd, "w") as config:
        config.write(f'url = "{upload_url}"\n')
        config.write(f'header = "Authorization: token {token}"\n')
        config.write('header = "Accept: application/json"\n')
        config.write(
            f'form = "file=@{apk_abs};filename={asset_name};type=application/vnd.android.package-archive"\n'
        )
    proc = subprocess.run(
        [
            "curl",
            "-sS",
            "--fail-with-body",
            "--connect-timeout",
            "30",
            "--max-time",
            "1800",
            "--retry",
            "3",
            "--retry-delay",
            "10",
            "--retry-all-errors",
            "--config",
            config_path,
            "-X",
            "POST",
            "-o",
            response_path,
        ],
        capture_output=True,
        text=True,
    )
    body = ""
    if os.path.exists(response_path):
        with open(response_path, "r", errors="replace") as f:
            body = f.read()
    if proc.returncode != 0:
        raise SystemExit(
            f"Gitee attach upload failed (curl exit {proc.returncode}): {proc.stderr[:500]} {body[:500]}"
        )
    try:
        result = json.loads(body)
    except json.JSONDecodeError as e:
        raise SystemExit(f"Gitee attach upload returned non-JSON: {body[:500]} ({e})")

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
