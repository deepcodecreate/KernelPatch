<p align="center">
  <img src="docs/images/logo.png" alt="KernelPatch" width="128" height="128">
</p>

<h1 align="center">KernelPatch</h1>

<p align="center">
  A Magisk-based suite for customizing Android, built and released with GitHub Actions.
</p>

<p align="center">
  <a href="https://github.com/deepcodecreate/KernelPatch/actions/workflows/build.yml"><img alt="Build" src="https://github.com/deepcodecreate/KernelPatch/actions/workflows/build.yml/badge.svg"></a>
  <a href="https://github.com/deepcodecreate/KernelPatch/releases"><img alt="Release" src="https://img.shields.io/github/v/release/deepcodecreate/KernelPatch?include_prereleases"></a>
  <a href="LICENSE"><img alt="License: GPL v3" src="https://img.shields.io/badge/license-GPLv3-blue.svg"></a>
</p>

---

## About

KernelPatch is a fork of [Magisk](https://github.com/topjohnwu/Magisk) (base version **30.7**) with its own name, icon and CI/CD pipeline.
It targets devices running Android 7.0 or higher.

Features inherited from Magisk:

- **MagiskSU**: root access for applications
- **Magisk Modules**: modify read-only partitions by installing modules
- **MagiskBoot**: unpack and repack Android boot images
- **MagiskPolicy**: load, patch and compile SELinux policy
- **Zygisk**: run code inside every Android application's process

> [!NOTE]
> KernelPatch is an independent project. It is not affiliated with or endorsed by Magisk or its authors.

## Download

Get the latest APK from the [Releases](https://github.com/deepcodecreate/KernelPatch/releases) page.

| File | Use for |
| --- | --- |
| `*-universal.apk` | Any device (largest file) |
| `*-arm64-v8a.apk` | Most modern phones |
| `*-armeabi-v7a.apk` | Older 32-bit ARM devices |
| `*-x86_64.apk`, `*-x86.apk` | Emulators and x86 devices |

Every release includes `SHA256SUMS.txt` so you can verify your download:

```bash
sha256sum -c SHA256SUMS.txt --ignore-missing
```

## Installation

Rooting a device can brick it and may void your warranty. You do it at your own risk.
The installation process is the same as upstream Magisk, so follow the
[official installation guide](https://topjohnwu.github.io/Magisk/install.html) and use the KernelPatch APK in place of the Magisk app.
More details are in the [`docs`](docs) folder.

## Building

Requirements: Python 3, JDK 17+, Android SDK and the Rust toolchain. The full guide is in [docs/build.md](docs/build.md).

```bash
# Debug build of everything
python3 build.py all

# Release build (needs signing config, see config.prop.sample)
python3 build.py -r all

# Native binaries only
python3 build.py native
```

Copy `config.prop.sample` to `config.prop` to set the version, output folder, ABI list and signing keys.
`config.prop` is ignored by git and must never be committed.

## CI and Releases

Every push and pull request runs `.github/workflows/build.yml`. It compiles the native code for each ABI
(`arm64-v8a`, `armeabi-v7a`, `x86_64`, `x86`) and packs one APK per ABI plus a universal APK, for both debug and release variants.

To publish a release:

```bash
git tag v1.0.1
git push origin v1.0.1
```

Pushing a `v*` tag builds everything, signs the release APKs and uploads them with `SHA256SUMS.txt` to the GitHub release of that tag.
A release can also be started by hand from the **Actions** tab using the `publish` and `tag` inputs.

Release signing uses these repository secrets (Settings, Secrets and variables, Actions):

| Secret | Description |
| --- | --- |
| `KEYSTORE_BASE64` | Base64 of the keystore file (`base64 -w0 release.jks`) |
| `KEYSTORE_PASSWORD` | Keystore password |
| `KEY_ALIAS` | Key alias |
| `KEY_PASSWORD` | Key password |

## Bug Reports

Please open an [issue](https://github.com/deepcodecreate/KernelPatch/issues) and attach logs from a **debug** build.
Reports without logs cannot be investigated.

## License

KernelPatch is free software licensed under the [GNU General Public License v3.0](LICENSE), the same license as Magisk.
Third-party components under `native/src/external` keep their own licenses.

## Credits

- [Magisk](https://github.com/topjohnwu/Magisk) by John Wu and contributors, the project this one is based on
- Every open-source library bundled in this repository, see the license files in each folder
