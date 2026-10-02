#!/usr/bin/env python3
"""Fetch the owner's private AAR URL without logging it; fail closed before signing.

The URL is an Actions secret, not a workflow input. GitHub attachment URLs use
only the ephemeral repository token, never forwarded to object storage.
No public mirror, ZIP extraction, SDK cache or SDK artifact is used.
"""
import hashlib
import os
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


class GitHubAttachmentRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, req, fp, code, msg, headers, newurl):
        validate_url(newurl)
        host = urllib.parse.urlsplit(newurl).netloc
        if not (host.endswith(".githubusercontent.com")
                or host == "github-production-repository-file-5c1aeb.s3.amazonaws.com"):
            raise ValueError("Non-GitHub storage redirect refused")
        # Fresh request: never forward Authorization, cookies or other source headers.
        return urllib.request.Request(newurl)


def download_request(url, token):
    parsed = urllib.parse.urlsplit(url)
    if (parsed.netloc == "github.com" and parsed.path.startswith("/user-attachments/files/")
            and not parsed.query):
        if not token:
            raise ValueError("Ephemeral repository token required")
        return (urllib.request.Request(url, headers={"Authorization": "Bearer " + token}),
                GitHubAttachmentRedirect())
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


def main():
    destination = Path(os.environ["RUNNER_TEMP"]) / FILENAME
    try:
        url = validate_url(os.environ.get("SAMSUNG_HEALTH_SDK_AAR_URL", ""))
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
              "(lien HTTPS privé direct ou pièce jointe privée GitHub), sa validité et "
              "l'empreinte officielle. Aucun build sans SDK ne sera livré.", file=sys.stderr)
        return 1
    print(f"SDK Samsung 1.1.0 vérifié : {SIZE} octets ; SHA-256 {SHA256}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
