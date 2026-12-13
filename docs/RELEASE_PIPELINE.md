# Release pipeline

Releases are driven by conventional commits through `.github/workflows/release.yml`:

1. Every push to `main` lets [release-please](https://github.com/googleapis/release-please) update a standing "Release PR". It reads the commit messages since the last release and works out the next version (`feat:` is a minor bump, `fix:` a patch, a `BREAKING CHANGE:` footer a major) plus the `CHANGELOG.md` entry.
2. Merging that PR creates a GitHub Release and a `vX.Y.Z` tag in this repo.
3. The `build-apk` job checks out the tag, builds `assembleRelease` and attaches `openlingo-<version>.apk` to the release.

The repo is public, so the release assets are served from here. There is no mirror repo.

## Repo setting

release-please opens its PR with the workflow token. Turn on **Settings > Actions > General > Allow GitHub Actions to create and approve pull requests**, or the `release-please` job fails.

## Versions

release-please only manages the tag and the changelog. The job passes `-PversionName=<tag without v>` and `-PversionCode=<run number>` to Gradle (see `androidApp/build.gradle.kts`). Local builds get `0.0.0-dev` and version code `1`.

## Signing

Release builds read `key.properties` in the repo root (git-ignored). CI writes it from these secrets:

- `ANDROID_KEYSTORE_BASE64`: the keystore file, base64-encoded
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

Without them the APK is signed with the debug key and the job prints a warning. **The keystore is permanent**: a device can only update an app signed with the same key. Keep a backup outside the repo and **never commit it**.

Create a keystore and set the secrets:

```shell
keytool -genkeypair -v -keystore release.keystore.jks -alias openlingo \
  -keyalg RSA -keysize 2048 -validity 10000
base64 -i release.keystore.jks | gh secret set ANDROID_KEYSTORE_BASE64 --repo iamrz1/openlingo
gh secret set ANDROID_KEYSTORE_PASSWORD --repo iamrz1/openlingo
gh secret set ANDROID_KEY_ALIAS --repo iamrz1/openlingo
gh secret set ANDROID_KEY_PASSWORD --repo iamrz1/openlingo
```

## Retry a failed build

If `build-apk` fails after the tag exists, run the workflow from the Actions tab with `tag_name` set to the tag (e.g. `v0.1.0`). It rebuilds the APK and replaces the asset.
