#!/usr/bin/env python3
"""Copy a published release's installers to Cloudflare R2 without rebuilding them."""

from __future__ import annotations

import argparse
import hashlib
import json
import os
import re
import sys
import tempfile
import urllib.request
from pathlib import Path
from urllib.parse import quote

import boto3
from botocore.config import Config
from botocore.exceptions import ClientError


SEGMENT = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._-]{0,127}$")
CONTENT_TYPES = {
    ".apk": "application/vnd.android.package-archive",
    ".ipa": "application/octet-stream",
}


def required(name: str) -> str:
    value = os.environ.get(name, "").strip()
    if not value:
        raise ValueError(f"Missing required environment variable: {name}")
    return value


def github_headers(token: str) -> dict[str, str]:
    headers = {
        "Accept": "application/vnd.github+json",
        "User-Agent": "CaiXiaoTong-Downloads-Sync",
        "X-GitHub-Api-Version": "2022-11-28",
    }
    if token:
        headers["Authorization"] = f"Bearer {token}"
    return headers


def github_json(url: str, token: str) -> dict:
    request = urllib.request.Request(url, headers=github_headers(token))
    with urllib.request.urlopen(request, timeout=30) as response:
        if response.length is not None and response.length > 2 * 1024 * 1024:
            raise ValueError("GitHub API response is unexpectedly large")
        return json.load(response)


def download_asset(url: str, expected_size: int, target: Path) -> str:
    request = urllib.request.Request(
        url,
        headers={"User-Agent": "CaiXiaoTong-Downloads-Sync", "Accept": "application/octet-stream"},
    )
    digest = hashlib.sha256()
    total = 0
    with urllib.request.urlopen(request, timeout=120) as response, target.open("wb") as output:
        declared = response.headers.get("Content-Length")
        if declared is not None and int(declared) != expected_size:
            raise ValueError("GitHub asset size header does not match its release metadata")
        while chunk := response.read(1024 * 1024):
            total += len(chunk)
            if total > expected_size:
                raise ValueError("GitHub asset is larger than its release metadata")
            digest.update(chunk)
            output.write(chunk)
    if total != expected_size:
        raise ValueError("GitHub asset size does not match its release metadata")
    return digest.hexdigest()


def expected_digest(asset: dict, actual: str) -> str:
    declared = asset.get("digest")
    if declared:
        algorithm, separator, value = str(declared).partition(":")
        if separator and algorithm.lower() == "sha256":
            if value.lower() != actual:
                raise ValueError(f"GitHub asset digest mismatch: {asset['name']}")
        else:
            print(f"warning: ignoring unsupported GitHub digest for {asset['name']}", file=sys.stderr)
    return actual


def release_asset(asset: dict, channel: str, tag: str) -> tuple[str, str] | None:
    name = str(asset.get("name", ""))
    lowered = name.lower()
    if lowered.endswith(".apk"):
        content_type = CONTENT_TYPES[".apk"]
    elif lowered.endswith(".ipa"):
        content_type = CONTENT_TYPES[".ipa"]
    else:
        return None
    if not name.startswith("CaiXiaoTong-"):
        raise ValueError(f"Unexpected installer asset name: {name}")
    for value, label in ((channel, "channel"), (tag, "tag"), (name, "asset")):
        if not SEGMENT.fullmatch(value):
            raise ValueError(f"Invalid R2 {label} path segment: {value}")
    return f"{channel}/{tag}/{name}", content_type


def existing_object(client, bucket: str, key: str):
    try:
        return client.head_object(Bucket=bucket, Key=key)
    except ClientError as error:
        if error.response.get("Error", {}).get("Code") in {"404", "NoSuchKey", "NotFound"}:
            return None
        raise


def upload(client, bucket: str, key: str, path: Path, size: int, sha256: str, content_type: str) -> None:
    with path.open("rb") as body:
        client.put_object(
            Bucket=bucket,
            Key=key,
            Body=body,
            ContentLength=size,
            ContentType=content_type,
            ContentDisposition=f'attachment; filename="{key.rsplit("/", 1)[-1]}"',
            CacheControl="public, max-age=31536000, immutable",
            Metadata={"sha256": sha256},
        )


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--tag", required=True)
    args = parser.parse_args()
    tag = args.tag.strip()
    if not SEGMENT.fullmatch(tag):
        raise ValueError(f"Invalid release tag: {tag}")

    repository = required("GITHUB_REPOSITORY")
    token = os.environ.get("GITHUB_TOKEN", "").strip()
    account = required("R2_ACCOUNT_ID")
    access_key = required("R2_ACCESS_KEY_ID")
    secret_key = required("R2_SECRET_ACCESS_KEY")
    bucket = os.environ.get("R2_BUCKET", "caixiaotong-downloads").strip() or "caixiaotong-downloads"

    release = github_json(
        f"https://api.github.com/repos/{repository}/releases/tags/{quote(tag, safe='')}",
        token,
    )
    if release.get("draft"):
        raise ValueError("Draft releases cannot be synchronized")
    channel = "beta" if release.get("prerelease") else "stable"

    client = boto3.client(
        "s3",
        endpoint_url=f"https://{account}.r2.cloudflarestorage.com",
        aws_access_key_id=access_key,
        aws_secret_access_key=secret_key,
        region_name="auto",
        config=Config(
            signature_version="s3v4",
            retries={"max_attempts": 3, "mode": "standard"},
            request_checksum_calculation="when_required",
            response_checksum_validation="when_required",
        ),
    )

    uploaded = 0
    skipped = 0
    for asset in release.get("assets", []):
        mapped = release_asset(asset, channel, tag)
        if mapped is None:
            continue
        key, content_type = mapped
        size = int(asset["size"])
        declaration = str(asset.get("digest") or "")
        declared_sha = declaration[7:].lower() if declaration.startswith("sha256:") else ""
        current = existing_object(client, bucket, key)
        if current is not None:
            metadata_sha = str(current.get("Metadata", {}).get("sha256", "")).lower()
            if current.get("ContentLength") != size or not metadata_sha:
                raise ValueError(f"Existing R2 object does not match immutable metadata: {key}")
            if declared_sha and metadata_sha != declared_sha:
                raise ValueError(f"Existing R2 object digest differs from GitHub: {key}")
            print(f"skip existing {key}")
            skipped += 1
            continue

        with tempfile.TemporaryDirectory(prefix="caixiaotong-r2-") as directory:
            target = Path(directory) / str(asset["name"])
            sha256 = expected_digest(asset, download_asset(asset["browser_download_url"], size, target))
            if declared_sha and sha256 != declared_sha:
                raise ValueError(f"GitHub asset digest mismatch: {asset['name']}")
            upload(client, bucket, key, target, size, sha256, content_type)
        print(f"uploaded {key} sha256={sha256}")
        uploaded += 1

    if uploaded + skipped == 0:
        raise ValueError(f"Release {tag} contains no APK or IPA assets")
    print(f"R2 sync complete: uploaded={uploaded} skipped={skipped}")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())

