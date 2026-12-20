# FujiSU on the OnePlus 13R — Build & Release Guide

Device codename: **aston** · SoC: Snapdragon 8 Gen 3 (SM8650) · Kernel: **GKI 6.1** · RAMdisk: `init_boot` (Android 15 launch device)

---

## 1. Kernel driver: two ways to run FujiSU

### A. LKM mode (recommended to start)

The FujiSU driver ships as a loadable kernel module (`.ko`) — no full kernel rebuild needed for first bring-up:

1. Build `ksud` + the LKM from the FujiSU tree (CI does this via `build.sh`; locally see `.github/workflows/`).
2. In the FujiSU manager: **Settings → Install → LKM mode**, patch the stock `boot.img` (or use the flash screen with a FujiSU LKM image).
3. Flash in fastboot:

```bash
fastboot flash boot fujisu-lkm-patched-boot.img
fastboot reboot
```

LKM mode also enables **late-load**: load FujiSU at runtime instead of flashing, handy for testing across ROMs.

### B. Built-in mode (`CONFIG_KSU=y`)

For production FujiSU kernels, build the driver into the kernel:

```bash
# OnePlus 13R kernel source (OnePlus OSS release for aston/SM8650)
git clone --depth 1 <oneplus-13r-kernel-source> kernel-aston
cd kernel-aston

# Integrate FujiSU driver
curl -LSs "https://raw.githubusercontent.com/FujiSU/FujiSU/main/kernel/setup.sh" | bash -

# Enable
#   CONFIG_KSU=y
# build kernel (OnePlus GKI build scripts / build.sh arm64 ...)
```

Then package with the stock `init_boot.img` ramdisk into a flashable `boot.img`, or ship as AnyKernel3 zip.

## 2. Embed your manager signing certificate

FujiSU kernels **only trust a manager signed by an embedded certificate hash**. Before any public release:

1. Create a release keystore:
   ```bash
   keytool -genkey -v -keystore fujisu-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias fujisu
   ```
2. Build a signed release APK (the `apksign` gradle plugin reads `KEYSTORE_FILE/KEYSTORE_PASSWORD/KEY_ALIAS/KEY_PASSWORD`).
3. Compute the APK signing certificate SHA-256 and add it to `kernel/manager/apk_sign.c` (follow the existing entries in that file — upstream docs call this "embed your own manager").
4. Rebuild the kernel/LKM with the updated hash.

Debug builds signed by the default debug keystore are fine for personal use — embed the debug cert hash during development.

## 3. Manager app

```bash
cd manager
./gradlew :app:assembleDebug        # debug APK
./gradlew :app:assembleRelease      # signed release (keystore props set)
```

### Windows build notes (learned the hard way)

- **JDK**: use Android Studio's JBR or a JDK the project's Gradle supports. On JDK 24+ the Prefab CLI prints a JNI warning to stderr which AGP 8.x treats as a fatal prefab error. Fix by exporting `JAVA_TOOL_OPTIONS=--enable-native-access=ALL-UNNAMED` before building (AGP explicitly whitelists the resulting `Picked up JAVA_TOOL_OPTIONS` line).
- **`uapi` symlink**: `manager/app/src/main/cpp/uapi` is a git symlink to the repo-root `uapi/` headers. Windows checkouts create it as a plain text file and the native build fails with `'uapi/ksu.h' file not found`. Either enable `git config core.symlinks true` (requires Developer Mode) and re-clone, or replace it with a directory junction:
  ```cmd
  cd manager\app\src\main\cpp
  del uapi
  mklink /J uapi <repo-root>\uapi
  ```

Version code/name derive from git (`git describe --tags`), so tag releases (`v1.0.0`) before building release APKs.

## 4. Release checklist

- [ ] `kernel/manager/apk_sign.c` contains your **release** cert hash
- [ ] Version tag pushed (`v1.0.0`)
- [ ] Manager release APK + LKM image / boot images attached to GitHub release (repo `FujiSU/FujiSU` — the in-app updater reads `https://api.github.com/repos/FujiSU/FujiSU/releases/latest`)
- [ ] Test on OxygenOS/ColorOS base **and** one custom ROM (aston ROMs ship different 6.1 builds; verify `uname -r` vs GKI requirements)

## 5. OnePlus 13R-specific notes

- **avb/dm-verity**: boot loader is already unlocked (you're rooted), but keep `vbmeta` flags (`--disable-verity --disable-verification`) when flashing patched images.
- **init_boot vs boot**: aston keeps the ramdisk in `init_boot`; FujiSU's patched images target the `boot` partition (kernel). Don't flash a GKI boot image onto `init_boot`.
- **Slot A/B**: always flash to the *current* slot; `fastboot --set-active=` if you need to recover the other slot.
- **Kernel version drift**: custom ROMs for aston may ship newer 6.1 sublevels — LKM mode requires the LKM built for that exact sublevel, prefer built-in mode for ROM-specific kernels.
- **SafetyNet/Play Integrity**: SUSFS integration is present in the tree; enable `CONFIG_KSU_SUSFS` for hiding FujiSU mounts from attestations.
