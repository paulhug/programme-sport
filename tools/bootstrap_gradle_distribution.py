#!/usr/bin/env python3
"""Populate only the wrapper ZIP cache from bounded, checksum-verified public downloads."""
import argparse
import hashlib
import os
from pathlib import Path
import tempfile
import time
import urllib.error
import urllib.parse
import urllib.request

VERSION = '9.6.0'
NAME = f'gradle-{VERSION}-bin.zip'
SHA256 = 'bbaeb2fef8710818cf0e261201dab964c572f92b942812df0c3620d62a529a01'
SOURCES = (f'https://downloads.gradle.org/distributions/{NAME}',
           f'https://services.gradle.org/distributions/{NAME}',
           f'https://github.com/gradle/gradle-distributions/releases/download/v{VERSION}/{NAME}')
HOSTS = {'downloads.gradle.org', 'services.gradle.org', 'github.com', 'release-assets.githubusercontent.com'}
MAX_BYTES = 256 * 1024 * 1024
MAX_SECONDS = 180


def checked_url(url):
    parsed = urllib.parse.urlsplit(url)
    if parsed.scheme != 'https' or parsed.hostname not in HOSTS or parsed.username or parsed.password or parsed.port not in (None, 443):
        raise ValueError('Non-public or unapproved Gradle distribution URL')
    return url


class PublicRedirects(urllib.request.HTTPRedirectHandler):
    def redirect_request(self, request, fp, code, msg, headers, newurl):
        checked_url(newurl)
        return super().redirect_request(request, fp, code, msg, headers, newurl)


def wrapper_pin(path):
    values = dict(line.split('=', 1) for line in path.read_text().splitlines()
                  if line and not line.startswith('#') and '=' in line)
    url = values.get('distributionUrl', '').replace('\\:', ':')
    if url != SOURCES[0] or values.get('distributionSha256Sum') != SHA256:
        raise ValueError('Gradle wrapper version, URL or checksum differs from the reviewed pin')
    if any(values.get(key) != expected for key, expected in (
        ('distributionBase', 'GRADLE_USER_HOME'), ('distributionPath', 'wrapper/dists'),
        ('zipStoreBase', 'GRADLE_USER_HOME'), ('zipStorePath', 'wrapper/dists'))):
        raise ValueError('Unsupported wrapper cache layout')
    return url, SHA256


def cache_path(home, url):
    # Gradle PathAssembler uses unsigned MD5/base36 solely as the URL cache key.
    number = int.from_bytes(hashlib.md5(url.encode(), usedforsecurity=False).digest(), 'big')
    digits = ''
    while number:
        number, remainder = divmod(number, 36)
        digits = '0123456789abcdefghijklmnopqrstuvwxyz'[remainder] + digits
    return home / 'wrapper' / 'dists' / NAME.removesuffix('.zip') / (digits or '0') / NAME


def verify(path, expected):
    if path.is_symlink() or not path.is_file() or not 0 < path.stat().st_size <= MAX_BYTES:
        raise ValueError('Invalid Gradle distribution cache file')
    with path.open('rb') as stream:
        actual = hashlib.file_digest(stream, 'sha256').hexdigest()
    if actual != expected:
        raise ValueError('Gradle distribution SHA-256 mismatch; refusing to use it')


def download(url, target):
    checked_url(url)
    opener = urllib.request.build_opener(PublicRedirects())
    started = time.monotonic()
    # No token, Authorization header, cookies or credential-bearing URL.
    with opener.open(urllib.request.Request(url), timeout=30) as response, target.open('wb') as out:
        checked_url(response.geturl())
        length = response.headers.get('Content-Length')
        if length is not None and (not length.isdigit() or not 0 < int(length) <= MAX_BYTES):
            raise ValueError('Gradle distribution exceeds the download size bound')
        size = 0
        while chunk := response.read1(1024 * 1024):
            size += len(chunk)
            if size > MAX_BYTES or time.monotonic() - started > MAX_SECONDS:
                raise ValueError('Gradle distribution exceeds the download bound')
            out.write(chunk)


def bootstrap(properties, home, *, fetch=download, pause=time.sleep):
    url, expected = wrapper_pin(properties)
    target = cache_path(home, url)
    if target.exists() or target.is_symlink():
        verify(target, expected)
        print('Gradle wrapper ZIP cache verified')
        return target
    target.parent.mkdir(parents=True, exist_ok=True)
    for index, source in enumerate(SOURCES):
        try:
            with tempfile.TemporaryDirectory(prefix='.gradle-bootstrap-', dir=target.parent) as staging:
                partial = Path(staging) / NAME
                fetch(source, partial)
                verify(partial, expected)  # A checksum/size failure is terminal, never a mirror fallback.
                os.replace(partial, target)
            print('Gradle wrapper ZIP downloaded and SHA-256 verified')
            return target
        except (urllib.error.URLError, OSError) as error:
            if index == len(SOURCES) - 1:
                raise RuntimeError('All official Gradle distribution sources failed') from error
            print(f'Gradle distribution transport failed ({type(error).__name__}); next official source in 15 s', flush=True)
            pause(15)
    raise RuntimeError('No official Gradle distribution source')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--properties', type=Path, default=Path('gradle/wrapper/gradle-wrapper.properties'))
    args = parser.parse_args()
    bootstrap(args.properties, Path(os.environ.get('GRADLE_USER_HOME', str(Path.home() / '.gradle'))))


if __name__ == '__main__':
    main()
