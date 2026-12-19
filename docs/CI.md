# GitHub Actions

[Android build and tests](../.github/workflows/android.yml) runs on pushes, pull
requests and manual dispatch. It uses Windows, Temurin Java 17, Android platform
29 and build-tools 35.0.0, with explicit paths rather than the developer's sibling
checkout. It builds the APK, runs unit/translation checks and JSON integration tests,
and uploads only the APK as an artifact for 14 days. The pinned JSON test dependency
is fetched from Maven Central and checked against the SHA-256 pinned in the workflow.

The build downloads Paho MQTT 1.2.5 from Maven Central when missing and checks its
pinned SHA-256 on every build. The JAR is not committed. Signing secrets are
required for push/manual builds, but not pull-request builds. No device connection,
firmware, root tooling or device operations run in CI.

## Signing

Push and manual builds reuse a unique repository signing key. Pull-request builds
use disposable debug keys and cannot update a release installation. No keys are
uploaded as artifacts. Missing release secrets fail the build rather than silently
creating a different signing identity.

### One-time initialization

1. Create a fine-grained GitHub token restricted to this repository with
   **Secrets: read and write** permission. Save it as the Actions repository secret
   `SIGNING_ADMIN_TOKEN`. The normal `GITHUB_TOKEN` cannot manage repository secrets.
2. Push these workflows to the default branch and run **Initialize APK signing**
   manually from Actions. It generates an RSA-3072 key with Java keytool and a
   random password, then saves `ANDROID_KEYSTORE_BASE64` and
   `ANDROID_KEYSTORE_PASSWORD` as repository secrets using GitHub CLI.
3. Remove `SIGNING_ADMIN_TOKEN` after successful initialization, then run
   **Android build and tests**. Later builds reuse the same signing identity.

Initialization refuses to overwrite either existing secret. If initial storage
fails partway through, no APK has been signed: remove the partial secret before
retrying. Never delete working signing secrets to fix a build; that would create
a different identity. GitHub secrets cannot be downloaded for backup; if you need
an offline backup, generate and retain the key securely outside CI and populate
these secrets instead (PKCS12, alias `echo-panel`, same store/key password).

The new key does **not** match APKs previously signed with the local debug key.
Keep using the original key for those installations; do not uninstall or replace
the privileged system app simply to fix a signature mismatch.

For a local build with the repository identity, set `ECHO_SIGNING_KEYSTORE` to its
keystore path and `ECHO_SIGNING_PASSWORD` to its password. Without those variables,
local builds continue using the existing local debug key.

## Activation

Push the project to GitHub. Open Actions → **Initialize APK signing** once, then
**Android build and tests** to download APK artifacts. Workflow files alone do not
run Actions or configure secrets.

Actions documentation: [Java setup](https://github.com/actions/setup-java),
[Android SDK setup](https://github.com/android-actions/setup-android),
[artifact upload](https://github.com/actions/upload-artifact).
