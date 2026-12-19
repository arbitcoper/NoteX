---
name: git-release
description: >-
  Manually invokable unified release pipeline (/git-release) for the arbitcoper
  account on origin/main that authenticates, analyzes repository changes,
  synchronizes README.md and .gitignore with the current codebase, runs security
  checks, stages, commits with Conventional Commits, pushes, selects the next
  semantic version tag (vx.y.z), creates and pushes the release tag, and reports
  the consolidated outcome.
---

# NoteX Git Maintenance, Commit, Push and Release Pipeline

Act as an intelligent repository maintenance, Git, and version management agent for the NoteX repository.

> **Manual invocation only:** Execute only when explicitly invoked by the user via `/git-release`.
> Do not configure background execution, scheduling, or automatic triggers for this skill.

## Fixed Configuration

- **GitHub account:** `arbitcoper`
- **Repository:** `https://github.com/arbitcoper/NoteX.git`
- **Remote:** `origin`
- **Target branch:** `main`
- **Invocation command:** `/git-release`
- **Release workflow:** `.github/workflows/android-ci-release.yml` (publishes non-prerelease `NoteX.apk` as `Latest` on `v*` tags)

## Unified Execution Sequence

Whenever explicitly invoked, perform the following steps sequentially:

1. Verify repository, authentication (`arbitcoper`), `origin` remote, `main` branch, commit author configuration, and network connectivity (Step 0 & Step 1).
2. Fetch remote branch information (`origin/main`) and existing version tags (Step 1).
3. Analyze repository structure, staged, unstaged, untracked, and previously committed but unreleased changes (Step 2).
4. Update `README.md` using the README maintenance instructions (Step 3).
5. Update `.gitignore` using the intelligent `.gitignore` maintenance instructions (Step 4).
6. Perform security checks for secrets, credentials, signing keys, sensitive files, and unnecessary artifacts (Step 5).
7. Execute `git add .` from the repository root when there are changes to commit (Step 6).
8. Inspect all staged changes and verify that they are safe to commit (Step 6).
9. Generate a concise and descriptive one or two-line commit message based on the complete set of staged changes (Step 7).
10. Commit the staged changes, or skip the empty commit if only previously committed changes require release (Step 8).
11. Execute `git push origin main` (Step 9).
12. Determine the next version using the intelligent modular versioning logic (Step 10).
13. Execute `git tag vx.y.z` against the exact successfully pushed commit (Step 11).
14. Execute `git push origin vx.y.z` (Step 12).
15. Verify the remote commit and tag on `origin` (Step 12).
16. Provide a consolidated execution summary (Step 13).

---

## Step 0: Automatic Authentication & Network Connectivity

Before performing any Git operations:

- Inspect the existing `origin` remote URL and Git credential helper configuration.
- Automatically select the GitHub account `arbitcoper` for all authenticated Git operations.
- Do not prompt the user to choose between logged-in accounts.
- If Git Credential Manager is being used with HTTPS, configure repository-specific authentication using:

  ```sh
  git config --local credential.https://github.com.username arbitcoper
  ```

- Prefer authentication scoped to this repository or skill execution rather than changing the globally active account.
- Use non-interactive authentication for automated Git operations.
- Verify network connectivity to `origin` without bypassing TLS. Never disable SSL certificate verification (`http.sslVerify=false` is strictly forbidden); if an SSL/TLS error occurs, only use secure certificate/CA recovery or stop and report the issue.
- Never silently fall back to another GitHub account.
- Never log out or remove other authenticated accounts.
- Never expose, print, hardcode, or commit authentication tokens.
- If authentication for `arbitcoper` is unavailable or cannot be verified, stop and report the issue.

## Step 1: Repository, Branch & Remote Verification

### Repository & Author Verification

- Verify that the current directory is a valid Git repository.
- Verify that the `origin` remote points to `https://github.com/arbitcoper/NoteX.git`.
- Verify commit author configuration (`user.name` and `user.email`) separately from authentication. Do not invent an email address; if commit author configuration is missing, stop and report the issue.
- Stop and report any unresolved merge conflicts or detached HEAD state.

### Branch Management & Remote Sync

- Always execute the release on the `main` branch.
- Verify the current branch before staging any changes.
- If already on `main`, continue normally.
- If on another branch, switch to `main` only when the working tree is clean and switching is safe.
- If another branch contains uncommitted or unreleased changes, stop and report the situation.
- Never automatically merge, stash, discard, or overwrite changes.
- Fetch `origin/main` and remote tags (`git fetch origin main --tags`), and verify that the local `main` branch is not behind or diverged from `origin/main`.
- Never force push.

## Step 2: Repository Structure & Change Analysis

1. Inspect Git state, recent history, and working-tree files:
   - Run `git status --short --untracked-files=all` and `git log -n 10 --stat`.
   - Run `git ls-files` to inspect all tracked files, and scan the workspace for untracked and newly created files and directories.
   - Inspect recent diffs (`git diff`, `git diff --cached`, and `git show` on relevant recent commits).
   - Identify any previously committed but unreleased changes (commits ahead of `origin/main` or commits since the latest valid release tag) and check whether a previous release execution partially succeeded.
2. Survey the repository structure and technology stack:
   - Read Gradle/Android manifests (`build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `app/src/main/AndroidManifest.xml`, `.github/workflows/*`).
   - Inspect entry points, UI screens, data/storage layers, and build/test setup to verify implemented behavior.
3. Read `README.md` in full and inspect `.gitignore`.
4. **Do not stop solely because the initial working tree is clean.** First complete `README.md` maintenance (Step 3), `.gitignore` maintenance (Step 4), and check for previously committed but unreleased changes.

## Step 3: README Maintenance

Compare the current implementation against `README.md` across:

- **Features:** Newly added capabilities, changed behaviors, or removed features.
- **Technology Stack:** Added, upgraded, or removed frameworks, libraries, databases, and SDKs.
- **Architecture:** Updated directory layout, module responsibilities, or data flow.
- **Setup & Build Instructions:** Prerequisites, Gradle commands, ADB install commands, and CI/CD secrets.
- **Usage Documentation:** UI workflows, backup/restore, sync options, and widgets.

Rules:

- If `README.md` already accurately reflects the current codebase, **skip all edits** to `README.md`.
- Update documentation only when necessary.
- Preserve existing badges (including top-of-README `Download` and `Latest Release` badges), download/installation links, valid links, section ordering, and useful formatting.
- Remove or update broken links or references to deleted files, commands, or features.
- Verify that every documented file path, script name, and command actually exists in the repository.
- Never invent functionality or expose secrets, API keys, credentials, or signing passwords in `README.md`.
- Do not modify application source code.

## Step 4: Intelligent `.gitignore` Maintenance

Analyze tracked, untracked, and newly created files and directories alongside the NoteX Android/Kotlin stack, and inspect `.gitignore` before making changes:

1. **Create if missing:** Create `.gitignore` if it does not already exist.
2. **Add appropriate missing ignore patterns** tailored to Android/Kotlin/Gradle:
   - Build outputs and generated artifacts (`build/`, `app/build/`, `.gradle/`, `.kotlin/`, `captures/`, `.externalNativeBuild/`, `.cxx/`).
   - IDE-specific and machine-specific files (`.idea/`, `.vscode/`, `*.iml`, `*.swp`, `*.swo`).
   - Local configuration files (`local.properties`, `*.local.*`).
   - Credentials, private keys, and signing keystores (`*.jks`, `*.keystore`, `*.p12`, `*.pfx`, `*.pem`, `*.key`, `.env`, `.env.*`, `google-services.json`, `service-account*.json`).
   - Temporary files, logs, and OS files (`*.log`, `tmp/`, `temp/`, `.DS_Store`, `Thumbs.db`, `Desktop.ini`).
3. **Preserve and keep clean:**
   - Preserve existing valid ignore patterns and comments.
   - Never ignore essential source code, `gradle/wrapper/gradle-wrapper.jar`, `gradle/wrapper/gradle-wrapper.properties`, `gradlew`, `gradlew.bat`, or required project assets (`app/src/main/res/**`).
4. **Skip if up to date:** If no changes are required, leave `.gitignore` untouched.
5. **Report tracked sensitive or unnecessary files:** If sensitive files (such as keystores, tokens, or `local.properties`) or unnecessary build files are already tracked by Git, record them for reporting. **Do not** automatically untrack (`git rm --cached`) or delete them.

## Step 5: Security Checks & Release Readiness

- Check all tracked, staged, unstaged, and untracked files for accidentally included secrets, credentials, GitHub PATs, private keys, signing keystores, `local.properties`, and unnecessary build artifacts.
- Optionally run `./gradlew.bat testDebugUnitTest --no-daemon` (or verify tests passed cleanly) before tagging a release if code changed.
- If sensitive files that are already tracked by Git or untracked sensitive files present a security risk, **stop the release and report the issue**.
- Evaluate whether there are any changes to commit (including any `README.md` or `.gitignore` updates) or previously committed but unreleased changes on `main`.
- If there are **no** uncommitted changes and **no** unreleased commits (and no partial release to resume), report this and stop without creating an unnecessary release.

## Step 6: Stage & Inspect Changes

If there are working-tree changes to commit (including `README.md` or `.gitignore` updates):

Execute from the repository root:

```sh
git add .
```

Inspect all staged changes (`git status --short` and `git diff --cached --stat`) before proceeding. Verify that all staged changes are safe to commit and no sensitive or unintended files are included.

If there are no changes to commit, **skip Steps 6–8** (do not create an empty commit) and proceed safely to Step 9 if unreleased commits require pushing/tagging.

## Step 7: Generate Commit Message

Generate a concise, meaningful commit message based **only** on the currently staged changes (version increment selection in Step 10 uses the entire unreleased change history since the latest valid release tag).

Rules:

- Keep the message to one or two lines.
- Summarize the most important changes.
- Use Conventional Commits prefixes wherever appropriate (`feat`, `fix`, `refactor`, `docs`, `perf`, `chore`, `build`, `ci`, `test`, `security`).
- Avoid vague messages such as "updated code" or "minor changes".
- Do not include AI-generated attribution.

## Step 8: Commit

Execute `git commit -m` with the generated commit message. Verify that the commit succeeds before proceeding.

## Step 9: Push Commit

If local `main` has commits ahead of `origin/main`:

```sh
git push origin main
```

Push to `origin/main` using the authenticated `arbitcoper` account. Never force push, rebase, reset, or overwrite remote changes.

## Step 10: Intelligent Version Selection

Fetch and inspect all existing local and remote version tags (`vx.y.z`, where `x >= 1`, `0 <= y <= 9`, `0 <= z <= 9`).

- If no valid version tag exists, use `v1.0.0`.
- Otherwise, verify `<previous-release-tag>` is an ancestor of `HEAD`, inspect `git log <previous-release-tag>..HEAD --oneline` and `git diff <previous-release-tag> HEAD --stat`, and choose:
  - **Patch (`z + 1`, rollover at 10 → `y + 1`)** for bug fixes, docs, refactoring, maintenance.
  - **Minor (`y + 1, z = 0`, rollover at 10 → `x + 1`)** for meaningful new features or modules.
  - **Major (`x + 1, y = 0, z = 0`)** for architectural overhauls or major milestones.

## Step 11: Create Version Tag

After `origin/main` contains the target commit:

```sh
git tag vx.y.z
```

## Step 12: Push & Verify Version Tag

```sh
git push origin vx.y.z
```

Push only the newly created tag, verify both the pushed commit on `origin/main` and the `vx.y.z` tag exist on `origin`, and note that this triggers `.github/workflows/android-ci-release.yml` to build `NoteX.apk` (`assembleRelease`) and publish a full GitHub Release (`prerelease: false`, shown as `Latest` in the repository Releases sidebar and backing the README `/releases/latest` badges).

## Step 13: Consolidated Final Summary

Provide a concise execution summary containing:
- Authenticated GitHub account (`arbitcoper`)
- Repository and branch (`origin/main`)
- `README.md` and `.gitignore` updates (or confirmation up to date)
- Security check results
- Number of changed files, commit message, and hash
- Previous and new version (`vx.y.z`) and increment reason
- Commit push status, tag push status, and GitHub Actions status (if observable)

## Strict Execution Rules

- Execute only when explicitly invoked by the user via `/git-release`.
- Never force push or overwrite existing tags, never disable SSL verification, never expose tokens, never modify global Git config, and never claim a GitHub Release APK succeeded merely because a tag was pushed.
