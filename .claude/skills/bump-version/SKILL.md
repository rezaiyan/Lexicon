---
name: bump-version
description: Bump the app version (hotfix/minor/major), commit versioning.properties, and confirm the new version
argument-hint: "hotfix|minor|major"
user-invocable: true
allowed-tools: ["Bash", "Read"]
---

Bump the Lexicon app version using the provided argument (default: hotfix).

Git flow: `main` = live on the stores, `develop` = all merged work (see `/CLAUDE.md` → Branches).

## Start a release

1. On an up-to-date, clean `develop`, run `./scripts/bump-version.sh --$ARGUMENTS` (`--hotfix` if no
   argument given). It bumps, commits, tags `vX.Y.Z` and pushes `develop`, a new `release/X.Y.Z` and
   the tag in one atomic push. CI on `release/X.Y.Z` sees the tag has no
   `ci-deployed/<platform>/vX.Y.Z` marker and ships Google Play (early-access), TestFlight and web.
   It refuses on other branches, a dirty tree, a branch behind origin, or a version already tagged.
2. Read `versioning.properties` to confirm the new version number and build code.
3. Show a summary: "Bumped to vX.Y.Z (build N), CI deploying" with `gh run list --workflow ci.yml -L 1`.

Found a bug in testing? Fix it on `release/X.Y.Z`, run the script there with `--hotfix` (new build,
same branch), then merge the release branch into `develop`.

## When the version is live on the stores

Only after Ali says so or both store pages show it, never at upload or while in review:

```bash
git fetch origin --tags
git push origin 'vX.Y.Z^{commit}:main'     # fast-forward only; never force
```

If the push is refused as non-fast-forward, `main` has a hotfix this version lacks: merge `main` into
the release branch, and ship a new build. Then merge `release/X.Y.Z` into `develop` if it got fixes, and
delete the release branch.

## Hotfix the live version

1. `git switch -c hotfix/<name> origin/main`, commit the fix, run `./scripts/bump-version.sh --hotfix`.
2. Merge the hotfix branch into `develop` (and into an open `release/*`), keeping the higher version number.
3. Once live, move `main` as above.

While `main` is still at `v2.0.0`, it has the old CI file, which never deploys from a hotfix branch: first
`git checkout origin/develop -- .github/workflows scripts` on the hotfix branch and commit that.

## Notes

- `--no-push` commits and tags locally and prints the push command; `--no-commit` only edits the version files.
- Never push the branch and tag separately: if the branch lands first, CI skips every deploy.
- Web only: tag a commit on `develop` or `main` with `web-*`.
