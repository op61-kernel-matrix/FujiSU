# FujiSU — Universal Build & Release Guide

FujiSU is **device-independent**: the same driver, manager and fujisud work on any GKI 2.0
device — Android 12–17, kernel branches 5.10 / 5.15 / 6.1 / 6.6 / 6.12 / 6.18, arm64 /
x86_64 / riscv64. Nothing in this guide assumes a specific device; §6 uses the OnePlus 13R
as a fully worked example.

---

## 1. Kernel driver: two ways to run FujiSU

### A. LKM mode (recommended to start)

The FujiSU driver ships as a loadable kernel module (`.ko`) — no full kernel rebuild needed for first bring-up:

1. Build `fujisud` + the LKM from the FujiSU tree (CI does this via `build.sh`; locally see `.github/workflows/`).
2. In the FujiSU manager: **Settings → Install → LKM mode**, patch the stock `boot.img` / `init_boot.img` for your device (the manager auto-detects the KMI — no manual selection).
3. Flash in fastboot (target partition depends on the device — the manager reports which image it produced):

```bash
fastboot flash boot fujisu_patched_<timestamp>.img
fastboot reboot
```

LKM mode also enables **late-load**: load FujiSU at runtime instead of flashing, handy for testing across ROMs.

### B. Built-in mode (`CONFIG_KSU=y`)

For production FujiSU kernels, build the driver into the kernel:

```bash
# Any GKI kernel source for your device
git clone --depth 1 <your-device-kernel-source> kernel-device
cd kernel-device

# Integrate FujiSU driver
curl -LSs "https://raw.githubusercontent.com/nostasukisumanager/FujiSU/main/kernel/setup.sh" | bash -

# Enable CONFIG_KSU=y (plus CONFIG_KSU_SUSFS if your kernel carries SUSFS)
# Build with your device's normal kernel build command
```

Then package the resulting kernel with your device's stock ramdisk image into a flashable image, or ship as an AnyKernel3 zip.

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

- [ ] `kernel/Kbuild` carries the correct `FUJISU_MANAGER_SIZE` / `FUJISU_MANAGER_HASH` for the signing keystore used by CI
- [ ] Version tag pushed (`v1.0.0`)
- [ ] Manager release APK + LKM images for every supported KMI branch attached to the GitHub release (repo `nostasukisumanager/FujiSU` — the in-app updater reads its `releases/latest`)
- [ ] Tested on stock firmware **and** at least one custom ROM for each target device (ROM kernels drift in sublevel — verify `uname -r` against the LKM's KMI, prefer built-in mode for ROM-specific kernels)

## 5. Universal notes (all devices)

- **avb/dm-verity**: keep `vbmeta` flags (`--disable-verity --disable-verification`) when flashing patched images on devices with verified boot.
- **boot vs init_boot**: Android 13+ launch devices keep the ramdisk in `init_boot`; older devices use `boot`. Flash the FujiSU-patched image to the partition the manager indicates — never cross-flash a kernel image onto a ramdisk partition.
- **Slot A/B**: always flash to the *current* slot; `fastboot --set-active=` recovers the other slot.
- **Kernel version drift**: LKM mode requires an LKM built for the exact running kernel; built-in mode is immune to sublevel drift.
- **SafetyNet/Play Integrity**: enable `CONFIG_KSU_SUSFS` (with the SUSFS patch series) for hiding FujiSU mounts from attestations.

## 6. Worked example: OnePlus 13R (aston)

Device codename: **aston** · SoC: Snapdragon 8 Gen 3 (SM8650) · Kernel: **GKI 6.1** · RAMdisk: `init_boot` (Android 15 launch device).

- Kernel source: OnePlus OSS release for aston/SM8650; integrate with `setup.sh` as in §1.B.
- aston keeps the ramdisk in `init_boot` — FujiSU patched **kernel** images target `boot`; LKM `init_boot` patching targets `init_boot`. The manager reports which image it wrote.
- Custom ROMs for aston ship different 6.1 sublevels (e.g. 6.1.75 → 6.1.157): match the LKM KMI or build FujiSU in.
