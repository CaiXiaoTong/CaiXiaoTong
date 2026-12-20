import json
import os
import re
import subprocess
from urllib.parse import urlencode


PLATFORMS = {"android": ("Android", ".apk"), "ios": ("iOS", ".ipa")}
START = "<!-- release-platform-note:start -->"
END = "<!-- release-platform-note:end -->"


def changelog(body):
    return re.sub(rf"\A{START}.*?{END}(?:\r?\n){{0,2}}", "", body or "", count=1, flags=re.S)


def release_notes(tag, body, platforms, target="all"):
    notes = changelog(body)
    planned = set(PLATFORMS) if target == "all" else {target}
    if not platforms:
        raise ValueError("Cannot publish a Release without an installation package")
    if not set(platforms).issubset(planned):
        raise ValueError(f"Release assets {sorted(platforms)} do not match planned target {target}")
    if len(platforms) == 2:
        return tag, notes
    platform, = platforms
    current = PLATFORMS[platform][0]
    other = PLATFORMS["ios" if platform == "android" else "android"][0]
    if target == "all":
        notice = f"> 本次计划发布双端，目前仅 **{current}** 版已发布，{other} 版暂未发布，请继续使用此前的 {other} 版本。"
        return f"{tag}（{current} 已发布，{other} 暂未发布）", f"{START}\n{notice}\n{END}\n\n{notes}"
    notice = f"> 本次仅发布 **{current}** 版。{other} 用户请继续使用此前的 {other} 版本。"
    return f"{tag}（仅 {current}）", f"{START}\n{notice}\n{END}\n\n{notes}"


def release_target(labels):
    normalized = {label.lower() for label in labels}
    selected = [platform for platform in PLATFORMS if f"release:{platform}" in normalized]
    if len(selected) > 1:
        raise ValueError("Use only one release platform label, or neither to publish both")
    return selected[0] if selected else "all"


def release_platforms(assets, tag):
    version = tag.removeprefix("v")
    expected = {"android": f"CaiXiaoTong-{version}-release.apk",
                "ios": f"CaiXiaoTong-{version}-ios-arm64-unsigned.ipa"}
    platforms = set()
    for platform, (_, suffix) in PLATFORMS.items():
        names = [asset["name"] for asset in assets if asset["name"].lower().endswith(suffix)]
        if names:
            if names != [expected[platform]]:
                raise ValueError(f"Unexpected {platform} assets: {names}")
            platforms.add(platform)
    return platforms


def prepare(tag):
    commit = subprocess.check_output(["git", "rev-parse", "HEAD"], text=True).strip()
    repo = os.environ["GITHUB_REPOSITORY"]
    owner = repo.split("/", 1)[0]
    branch = os.environ["GITHUB_REF_NAME"]
    query = urlencode(dict(state="closed", base=branch, head=f"{owner}:release-please--branches--{branch}", per_page=100))
    pages = json.loads(subprocess.check_output([
        "gh", "api", "--paginate", "--slurp", f"repos/{repo}/pulls?{query}"]))
    pulls = [pull for page in pages for pull in page]
    merged = [pull for pull in pulls if pull["merged_at"] and pull["merge_commit_sha"] == commit
              and pull["base"]["ref"] == branch]
    if len(merged) != 1:
        raise ValueError(f"Expected one merged release PR for {commit}, found {len(merged)}")
    pull = merged[0]
    target = release_target({label["name"] for label in pull["labels"]})
    assets = json.loads(subprocess.check_output(["gh", "release", "view", tag, "--json", "assets"]))["assets"]
    existing = release_platforms(assets, tag)
    planned = set(PLATFORMS) if target == "all" else {target}
    if not existing.issubset(planned):
        raise ValueError(f"Existing assets {sorted(existing)} conflict with target {target}")
    with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
        print(f"target={target}", file=output)
        for platform in PLATFORMS:
            build = target in ("all", platform) and platform not in existing
            print(f"{platform}={str(build).lower()}", file=output)


def publish(tag):
    target = os.environ.get("RELEASE_TARGET", "all") or "all"
    release = json.loads(subprocess.check_output([
        "gh", "release", "view", tag, "--json", "assets,body,isDraft"]))
    platforms = release_platforms(release["assets"], tag)
    title, notes = release_notes(tag, release["body"], platforms, target=target)
    command = ["gh", "release", "edit", tag, "--title", title, "--notes-file", "-"]
    if release["isDraft"]:
        command += ["--draft=false", f"--prerelease={str('-beta' in tag).lower()}", "--latest=false"]
    subprocess.run(command, input=notes.encode(), check=True)
    published = "all" if len(platforms) == 2 else next(iter(platforms))
    if os.environ.get("GITHUB_OUTPUT"):
        with open(os.environ["GITHUB_OUTPUT"], "a", encoding="utf-8") as output:
            print(f"published_platform={published}", file=output)


if __name__ == "__main__":
    import sys
    {"prepare": prepare, "publish": publish}[sys.argv[1]](os.environ["RELEASE_TAG"])
