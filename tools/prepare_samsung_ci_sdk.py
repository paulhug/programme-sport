#!/usr/bin/env python3
"""Fetch the owner's private AAR URL without logging it; fail closed before signing.

The URL is an Actions secret, not a workflow input. An optional, explicit object SHA
reuses the same private Git blob transport without changing that secret. Only this
repository receives its ephemeral read token; no redirects are followed.
No public mirror, ZIP extraction, SDK cache or SDK artifact is used.
"""
import hashlib
import os
import re
from pathlib import Path
import sys
import urllib.parse
import urllib.request
import urllib.error

SIZE = 501608
SHA256 = "f5d3d83cf00b97d0bb1b1db4da076e861eb1c3e6e704d89a34e68909d2f38654"
FILENAME = "samsung-health-data-api-1.1.0.aar"


class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        raise ValueError("Redirect refused")


def download_request(url, token):
    parsed = urllib.parse.urlsplit(url)
    if (parsed.netloc == "api.github.com"
            and re.fullmatch(r"/repos/paulhug/programme-sport/git/blobs/[0-9a-f]{40}", parsed.path)
            and not parsed.query):
        if not token:
            raise ValueError("Ephemeral repository token required")
        return (urllib.request.Request(url, headers={
                    "Authorization": "Bearer " + token,
                    "Accept": "application/vnd.github.raw+json",
                    "X-GitHub-Api-Version": "2022-11-28",
                }), NoRedirect())
    if parsed.netloc == "github.com" and parsed.path.startswith("/user-attachments/"):
        raise ValueError("Private web attachments unavailable to Actions tokens")
    return url, NoRedirect()


def validate_url(url):
    parsed = urllib.parse.urlsplit(url)
    if (parsed.scheme != "https" or not parsed.hostname or parsed.username is not None
            or parsed.password is not None or parsed.fragment
            or any(c.isspace() or ord(c) < 32 for c in url)):
        raise ValueError("Private direct HTTPS URL required")
    return url


def validate_aar(data):
    if len(data) != SIZE or hashlib.sha256(data).hexdigest() != SHA256:
        raise ValueError("Official SDK 1.1.0 AAR checksum mismatch")


def source_url(private_url, object_sha=""):
    if object_sha:
        if not re.fullmatch(r"[0-9a-f]{40}", object_sha):
            raise ValueError("Exact private Git object SHA required")
        return "https://api.github.com/repos/paulhug/programme-sport/git/blobs/" + object_sha
    return validate_url(private_url)


def main():
    destination = Path(os.environ["RUNNER_TEMP"]) / FILENAME
    try:
        url = source_url(os.environ.get("SAMSUNG_HEALTH_SDK_AAR_URL", ""),
                         os.environ.get("SAMSUNG_HEALTH_SDK_BLOB_SHA", ""))
        request, redirects = download_request(url, os.environ.get("SAMSUNG_GITHUB_TOKEN", ""))
        # Bound both read size and socket timeout. Never print HTTP errors or the URL.
        with urllib.request.build_opener(redirects).open(request, timeout=30) as response:
            if response.status != 200:
                raise ValueError("HTTP status")
            data = response.read(SIZE + 1)
        validate_aar(data)
        # A fresh private file; never follow an existing symlink or replace a file.
        fd = os.open(destination, os.O_CREAT | os.O_EXCL | os.O_WRONLY, 0o600)
        with os.fdopen(fd, "wb") as handle:
            handle.write(data)
        with open(os.environ["GITHUB_ENV"], "a", encoding="utf-8") as handle:
            handle.write(f"SAMSUNG_SDK_AAR={destination}\n")
    except Exception as error:
        # The runner is ephemeral and its dedicated path is cleaned by the workflow.
        status = f" (HTTP {error.code})" if isinstance(error, urllib.error.HTTPError) else ""
        print("SDK Samsung indisponible" + status + " : vérifier le secret SAMSUNG_HEALTH_SDK_AAR_URL "
              "ou le SHA d’objet privé explicitement fourni (transport API GitHub), sa validité et "
              "l'empreinte officielle. Aucun build sans SDK ne sera livré.", file=sys.stderr)
        return 1
    print(f"SDK Samsung 1.1.0 vérifié : {SIZE} octets ; SHA-256 {SHA256}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
