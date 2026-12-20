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

## 2. Manager signing certificate (already embedded)

The FujiSU release certificate is **already the kernel default** — `kernel/Kbuild` carries
`FUJISU_MANAGER_SIZE` / `FUJISU_MANAGER_HASH` for the official `fujisu-release.jks`
(alias `fujisu`, 4096-bit RSA, valid 30 years from 2026-12-21):

```
FUJISU_MANAGER_SIZE := 0x58c          # 1420-byte DER certificate
FUJISU_MANAGER_HASH := 77d146872bf145a61e3fb9bffd4ed7f37cfa0adf2f50d4ed7af6e9a68dc7fffa
```

Kernels built from this tree therefore **only trust the official FujiSU-signed manager**
(`com.fujisu.manager` by default, overridable with `KSU_MANAGER_PACKAGE=`).

Rolling your own certificate (e.g. for a private fork):

1. Create a keystore:
   ```bash
   keytool -genkey -v -keystore my-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias mykey
   ```
2. Export the certificate and compute its values:
   ```bash
   keytool -exportcert -keystore my-release.jks -alias mykey -file my-cert.der
   stat -c %s my-cert.der            # -> FUJISU_MANAGER_SIZE (pass as hex 0x…)
   sha256sum my-cert.der             # -> FUJISU_MANAGER_HASH
   ```
3. Rebuild the kernel/LKM passing `FUJISU_MANAGER_SIZE=… FUJISU_MANAGER_HASH=…`.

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
