# Release steps (phone)

How a phone build is produced, checked and published. Building does not publish: every step here
only produces an APK artifact, and publishing is a separate decision by the owner.

## Branches

- `main` holds the code of the last published release.
- `release/<version>` is where a new version is prepared (now `release/3.8`, `versionName "3.8"`,
  `versionCode 90`). Fixes and the CI scripts for that version land here first.
- `hotfix/<version>` is cut from `main` to fix a released version.

## Adhan recordings are not in git

The 12 approved adhan files are deliberately kept out of this public repository. They sit on a
draft release tagged `adhan-assets-3.7`, asset `adhan-3.7-approved.zip`, as `adhan_<name>.mkv`.
Both phone workflows download that asset and unpack it into `app/src/main/res/raw` before building.
If the asset is missing the build fails on purpose, so a release can never ship without the
recordings. To restore it, re-extract the 12 files from the published 3.7 APK and upload them as
the same asset on a draft release with that tag.

## Check before building

Actions -> **Manual feature verification** (`feature-verify.yml`) -> Run workflow, input `script` =
a script name under `tools/parity` without `.py` (for example `phone_features_370`). It runs the
phone unit tests, builds the debug APK and the hierarchy-dump host, drives the app on an emulator
and keeps the screenshots as evidence. Read `checks.json` in the artifact: a green run can still
contain failed checks.

## Build the signed APK

1. Push the version branch.
2. Actions -> **Build signed phone release** (`release-phone.yml`) -> Run workflow, ref the version
   branch.
3. The job runs the unit tests, builds the release APK and signs it with the release keystore from
   repository secrets: `WATHKKIR_KEYSTORE_BASE64`, `WATHKKIR_STORE_PASSWORD`,
   `WATHKKIR_KEY_PASSWORD`, with the legacy `MORPHE_*` secrets as fallback. It is the same
   certificate 3.7 was signed with (CN=Morphe), so the APK installs over it.
4. Download the `signed-phone-release` artifact: `Wathkkir-phone-<version>.apk`. The workflow does
   not create a GitHub release.

## Publishing

Publishing means a GitHub release under the `release-<date>` tag (see the release scheme) plus
merging the version branch into `main`. Both need the owner's go-ahead.
