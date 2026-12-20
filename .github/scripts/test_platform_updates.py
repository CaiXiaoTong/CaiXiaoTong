import base64
from contextlib import chdir
import hashlib
import io
import json
import os
from pathlib import Path
import plistlib
import shutil
import subprocess
import sys
import tempfile
import unittest
from unittest.mock import patch
from zipfile import ZipFile

from cryptography.hazmat.primitives import serialization
from cryptography.hazmat.primitives.asymmetric.ed25519 import Ed25519PrivateKey

import publish_app_update as publisher
from release_notes import changelog, prepare, publish as publish_release, release_notes, release_platforms, release_target

ROOT = Path(__file__).resolve().parents[2]
sys.path.insert(0, str(ROOT / "website/tools"))
import build_pages


def record(version, *platforms, target=None):
    root = "https://github.com/owner/repo/releases"
    tag = f"v{version}"
    planned = target or ("all" if len(platforms) == 2 else platforms[0])
    title, body = release_notes(tag, f"## {version}\n\n- 更新\n", set(platforms), target=planned)
    assets = []
    for platform in platforms:
        suffix = "release.apk" if platform == "android" else "ios-arm64-unsigned.ipa"
        name = f"CaiXiaoTong-{version}-{suffix}"
        assets.append(dict(id=name, name=name, size=100, digest="sha256:" + "a" * 64,
                           browser_download_url=f"{root}/download/{tag}/{name}"))
    return dict(id=tag, tag_name=tag, name=title, body=body, assets=assets, html_url=f"{root}/tag/{tag}",
                draft=False, prerelease="-beta" in version, published_at="2026-10-01T00:00:00Z")


def ipa(**changes):
    info = dict(CFBundleIdentifier="io.github.caixiaotong", CFBundleShortVersionString="1.6.0", CFBundleVersion="100010",
                CaiXiaoTongVersionName="1.6.0", CaiXiaoTongUpdateChannel="stable", MinimumOSVersion="16.10")
    info.update(changes)
    data = io.BytesIO()
    with ZipFile(data, "w") as archive:
        archive.writestr("Payload/CaiXiaoTong.app/Info.plist", plistlib.dumps(info, fmt=plistlib.FMT_BINARY))
    return data.getvalue()


class PlatformUpdates(unittest.TestCase):
    @patch.dict(os.environ, GITHUB_REPOSITORY="owner/repo", GITHUB_REF_NAME="beta")
    def test_prepare_selects_exact_merged_pr_and_skips_existing_packages(self):
        tag = "v1.6.0-beta"
        commit = "a" * 40
        pull = dict(merged_at="2026-10-01", merge_commit_sha=commit, base=dict(ref="beta"), labels=[])
        assets = record("1.6.0-beta", "ios")["assets"]
        for labels, existing, android, ios in [([], [], "true", "true"), (["Release:iOS"], [], "false", "true"),
                                                ([], assets, "true", "false"), (["release:ios"], assets, "false", "false")]:
            pull["labels"] = [dict(name=label) for label in labels]
            responses = [commit, json.dumps([[pull, dict(pull, base=dict(ref="main"))]]), json.dumps(dict(assets=existing))]
            with tempfile.TemporaryDirectory() as temporary, \
                    patch("release_notes.subprocess.check_output", side_effect=responses) as check_output:
                output = Path(temporary) / "output"
                with patch.dict(os.environ, GITHUB_OUTPUT=str(output)):
                    prepare(tag)
                values = dict(line.split("=") for line in output.read_text().splitlines())
                self.assertEqual(values, dict(target="ios" if labels else "all", android=android, ios=ios))
                query_cmd = check_output.call_args_list[1].args[0]
                self.assertIn("base=beta", query_cmd[-1])
                self.assertIn("release-please--branches--beta", query_cmd[-1])
        pull["labels"] = [dict(name="release:android")]
        with patch("release_notes.subprocess.check_output",
                   side_effect=[commit, json.dumps([[pull]]), json.dumps(dict(assets=assets))]):
            with self.assertRaises(ValueError):
                prepare(tag)
        with patch("release_notes.subprocess.check_output", side_effect=[commit, json.dumps([[]])]):
            with self.assertRaises(ValueError):
                prepare(tag)

    @patch.dict(os.environ, GITHUB_REPOSITORY="owner/repo")
    def test_android_failure_does_not_block_ios_publication(self):
        release = record("1.6.0", "android", "ios")
        with patch.object(publisher, "signing_key"), patch.object(publisher, "run", return_value=json.dumps(release)), \
                patch.object(publisher, "advance_latest") as latest, patch.object(publisher, "publish_with_retry",
                side_effect=[ValueError("invalid APK"), True]) as publish:
            with self.assertRaisesRegex(RuntimeError, "android v1.6.0: invalid APK"):
                publisher.process("v1.6.0", "all", True)
            self.assertEqual([call.args[1] for call in publish.call_args_list], ["android", "ios"])
            latest.assert_called_once_with("owner/repo", "v1.6.0")

    def test_labels_and_release_only_notice(self):
        self.assertEqual(release_target(["autorelease: pending"]), "all")
        with self.assertRaises(ValueError):
            release_target(["release:android", "release:ios"])
        for platform in ("android", "ios"):
            self.assertEqual(release_target([f"release:{platform}"]), platform)
            release = record("1.6.0", platform)
            platforms = release_platforms(release["assets"], "v1.6.0")
            self.assertEqual(platforms, {platform})
            title, body = release_notes("v1.6.0", release["body"], platforms, target=platform)
            self.assertIn("仅", title)
            self.assertEqual(body, release["body"])
            raw = "## 1.6.0\n\n- 更新\n"
            self.assertEqual(changelog(body), raw)
            self.assertEqual(release_notes("v1.6.0", body, {"android", "ios"}), ("v1.6.0", raw))
            partial_title, partial_body = release_notes("v1.6.0", raw, platforms, target="all")
            self.assertIn("已发布", partial_title)
            self.assertIn("暂未发布", partial_title)
            self.assertEqual(changelog(partial_body), raw)
            self.assertEqual(release_notes("v1.6.0", partial_body, {"android", "ios"}, target="all"), ("v1.6.0", raw))
            other = "ios" if platform == "android" else "android"
            with self.assertRaises(ValueError):
                release_notes("v1.6.0", raw, platforms, target=other)

    def test_publish_outputs_platform_and_rejects_mismatched_assets(self):
        ios_release = dict(assets=record("1.6.0", "ios")["assets"], body="## 1.6.0\n\n- 更新\n", isDraft=True)
        with tempfile.TemporaryDirectory() as temporary, \
                patch("release_notes.subprocess.check_output", return_value=json.dumps(ios_release)), \
                patch("release_notes.subprocess.run") as edit:
            output = Path(temporary) / "output"
            with patch.dict(os.environ, GITHUB_OUTPUT=str(output), RELEASE_TARGET="all"):
                publish_release("v1.6.0")
            self.assertEqual(output.read_text().strip(), "published_platform=ios")
            self.assertIn("v1.6.0（iOS 已发布，Android 暂未发布）", edit.call_args.args[0])
            self.assertIn("--draft=false", edit.call_args.args[0])
        with patch("release_notes.subprocess.check_output", return_value=json.dumps(ios_release)), \
                patch.dict(os.environ, RELEASE_TARGET="android"):
            with self.assertRaises(ValueError):
                publish_release("v1.6.0")

    def test_commit_and_push_rolls_back_on_conflict(self):
        with tempfile.TemporaryDirectory() as temporary:
            remote = Path(temporary) / "remote.git"
            work_a = Path(temporary) / "work_a"
            work_b = Path(temporary) / "work_b"
            subprocess.run(["git", "init", "--bare", "-b", "main", str(remote)], check=True, capture_output=True)
            subprocess.run(["git", "clone", str(remote), str(work_a)], check=True, capture_output=True)
            for repo_dir in (work_a,):
                subprocess.run(["git", "-C", str(repo_dir), "config", "user.name", "Test"], check=True)
                subprocess.run(["git", "-C", str(repo_dir), "config", "user.email", "test@example.com"], check=True)
            (work_a / "updates").mkdir()
            policy = work_a / "updates/policy.json"
            policy.write_text('{"v":1}\n', encoding="utf-8")
            subprocess.run(["git", "-C", str(work_a), "add", "."], check=True)
            subprocess.run(["git", "-C", str(work_a), "commit", "-m", "init"], check=True, capture_output=True)
            subprocess.run(["git", "-C", str(work_a), "push", "-u", "origin", "main"], check=True, capture_output=True)
            subprocess.run(["git", "clone", str(remote), str(work_b)], check=True, capture_output=True)
            subprocess.run(["git", "-C", str(work_b), "config", "user.name", "Test"], check=True)
            subprocess.run(["git", "-C", str(work_b), "config", "user.email", "test@example.com"], check=True)
            (work_b / "updates/policy.json").write_text('{"v":2}\n', encoding="utf-8")
            subprocess.run(["git", "-C", str(work_b), "add", "."], check=True)
            subprocess.run(["git", "-C", str(work_b), "commit", "-m", "policy update"], check=True, capture_output=True)
            subprocess.run(["git", "-C", str(work_b), "push", "origin", "main"], check=True, capture_output=True)
            with chdir(work_a):
                head_before = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
                target = Path("updates/android.json")
                target.write_text("{}", encoding="utf-8")
                with self.assertRaisesRegex(ValueError, "policy/latest changed"):
                    publisher.commit_and_push(target, "test commit", b'{"v":1}\n', Path("updates/latest.json"), None)
                head_after = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
                self.assertEqual(head_after, head_before)
                self.assertFalse(target.exists())

    def test_maintenance_tracks_each_platform_and_channel(self):
        releases = [record("1.5.9", "android", "ios"), record("1.5.10", "android"), record("1.6.0", "ios"),
                    record("1.6.1-beta.1", "android"), record("1.6.1-beta.2", "ios")]
        for platform, channel, version in [("android", "stable", "1.5.10"), ("ios", "stable", "1.6.0"),
                                           ("android", "beta", "1.6.1-beta.1"), ("ios", "beta", "1.6.1-beta.2")]:
            self.assertEqual(publisher.newest(releases, platform, channel)["tag_name"], f"v{version}")
        with patch.object(publisher.subprocess, "run", return_value=publisher.subprocess.CompletedProcess(
                [], 0, json.dumps({"tag_name": "v1.6.0"}))), patch.object(publisher, "run") as edit:
            publisher.advance_latest("owner/repo", "v1.5.10")
            publisher.advance_latest("owner/repo", "v1.6.1-beta.1")
            edit.assert_not_called()
            publisher.advance_latest("owner/repo", "v1.6.1")
            edit.assert_called_once()

    def test_ipa_channel_and_identity(self):
        for changes in [dict(CFBundleVersion="0"), dict(CFBundleIdentifier="other"), dict(MinimumOSVersion="16.x"),
                        dict(CaiXiaoTongUpdateChannel="beta"), dict(CFBundleShortVersionString="1.6.1")]:
            with self.assertRaises(ValueError):
                publisher.ipa_identity(io.BytesIO(ipa(**changes)), "v1.6.0", "stable")
        beta = ipa(CaiXiaoTongVersionName="1.6.0-beta.1", CaiXiaoTongUpdateChannel="beta")
        info = publisher.ipa_identity(io.BytesIO(beta), "v1.6.0-beta.1", "beta")
        self.assertEqual(info["versionName"], "1.6.0-beta.1")

    @patch.dict(os.environ, GITHUB_REPOSITORY="owner/repo")
    def test_signed_platforms_website_and_renewal(self):
        key = Ed25519PrivateKey.generate()
        public = key.public_key().public_bytes(serialization.Encoding.DER, serialization.PublicFormat.SubjectPublicKeyInfo)
        config = dict(appRepository="owner/repo", updatePublicKey=base64.b64encode(public).decode(), downloadSources=[])
        android = record("1.5.9", "android")
        ios = record("1.6.0", "ios")
        releases = [android, ios, record("1.6.1", "android"), record("1.6.2-beta", "ios")]
        package = ipa()
        digest = hashlib.sha256(package).hexdigest()
        ios["assets"][0].update(size=len(package), digest=f"sha256:{digest}")

        def fetch(url, file):
            if url.endswith(".ipa"):
                file.write(package)
                return digest, len(package), None, url
            return "a" * 64, 100, None, url

        def requirements(tag, platform):
            return dict(packageName="io.github.caixiaotong", **({"minimumOs": "16.10"} if platform == "ios" else {"minSdk": 34}))

        def remote(url):
            return json.dumps(ios if url.endswith("/latest") else releases)

        identity = dict(packageName="io.github.caixiaotong", versionCode=100009, versionName="1.5.9", minSdk=34, signerSha256="f" * 64)
        urls = [f"https://cdn{index}.example.org/app.apk" for index in range(5)] + [android["assets"][0]["browser_download_url"]]
        with tempfile.TemporaryDirectory() as temporary, chdir(temporary), patch.object(build_pages, "PROJECT", Path(temporary)), \
                patch.object(publisher, "fetch", fetch), patch.object(build_pages, "read_remote", remote), \
                patch.object(build_pages, "release_requirements", requirements):
            Path("updates").mkdir()
            shutil.copy(ROOT / "updates/policy.json", "updates")
            publisher.publish(ios, "ios", key, False, False)
            self.assertFalse(Path("updates/stable").exists())
            signed = publisher.current_manifest("stable", key.public_key(), "ios")
            self.assertEqual(signed["changelog"], "## 1.6.0\n\n- 更新\n")
            self.assertNotIn("urls", signed)
            ios["body"] = signed["changelog"]
            publisher.publish(ios, "ios", key, False, True)
            self.assertEqual(publisher.current_manifest("stable", key.public_key(), "ios"), signed)
            shutil.copy(ROOT / "updates/sources.json", "updates")
            with patch.object(publisher, "android_identity", return_value=identity), patch.object(publisher, "apk_urls", return_value=urls):
                publisher.publish(android, "android", key, False, False)
            data = build_pages.release_data(config)
            self.assertEqual(data["latestByPlatform"]["android"]["versionName"], "1.5.9")
            self.assertEqual(data["latestByPlatform"]["ios"]["versionName"], "1.6.0")
            self.assertEqual(len(data["releases"]), 3)
            self.assertNotIn("release-platform-note", json.dumps(data))
            ios["assets"][0]["size"] += 1
            with self.assertRaises(ValueError):
                build_pages.release_data(config)


if __name__ == "__main__":
    unittest.main()
