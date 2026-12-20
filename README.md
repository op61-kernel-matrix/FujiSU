<div align="center">

# FujiSU

**A kernel-based root solution for Android — manager, kernel driver and userspace tooling.**

Born from KernelSU-Next, reborn as FujiSU: the complete root manager for the OnePlus 13R and beyond.

</div>

---

## What is FujiSU?

FujiSU is a complete root management stack for Android:

| Component | Path | Description |
|---|---|---|
| **Kernel driver** | `kernel/` | Linux kernel module granting root via supercalls, syscall hooking and su-profile enforcement |
| **Userspace daemon** | `userspace/` | `ksud` — module system, boot scripts, profile database, LKM image handling |
| **Manager app** | `manager/` | Jetpack Compose Android app: superuser, profiles, modules, flashing, KPM manager |
| **UAPI headers** | `uapi/` | Stable kernel<->userspace interface (supercalls, app profiles, sulog) |

FujiSU keeps full compatibility with the KernelSU ecosystem: `/data/adb/modules`, standard module installers, and KernelSU-style app profiles all work unchanged.

## Features (v1)

- ✅ Kernel-based superuser with per-app profiles (UID, groups, capabilities, SELinux context, umount rules)
- ✅ Full module system (install / enable / disable / remove / backup / restore)
- ✅ Direct boot image patching & flashing from the manager
- ✅ LKM (loadable kernel module) mode and late-load support
- ✅ SUSFS integration hooks
- ✅ App allowlist backup/restore, su logs
- 🚧 **KPM (Kernel Patch Module) manager UI** — shipped in the manager; the FujiSU KPM kernel core lands in the first kernel release

## Device support

FujiSU targets **GKI 2.0 kernels (5.10+)** and supports both built-in (`CONFIG_KSU=y`) and LKM modes.

First-class device: **OnePlus 13R (aston, Snapdragon 8 Gen 3, GKI 6.1)**.

## Build the manager

```bash
cd manager
./gradlew :app:assembleDebug
```

Release builds are signed via the `apksign` plugin — provide:

```properties
KEYSTORE_FILE=...
KEYSTORE_PASSWORD=...
KEY_ALIAS=...
KEY_PASSWORD=...
```

## Integrate the kernel driver

From your kernel tree (GKI):

```bash
curl -LSs "https://raw.githubusercontent.com/FujiSU/FujiSU/main/kernel/setup.sh" | bash -
```

Or manually symlink `FujiSU/kernel` into your kernel's `drivers/` tree and enable `CONFIG_KSU`.

### Manager signature enforcement

FujiSU kernels only accept a manager signed with an embedded certificate hash. Before release, embed **your** release signing certificate SHA-256 into `kernel/manager/apk_sign.c` (see `manager/apk_sign` tooling), otherwise the app will be rejected by the driver.

## License

Kernel driver and userspace are licensed under **GPL-3.0-or-later** (inheriting KernelSU-Next). The manager app follows the upstream KernelSU-Next app license. See `LICENSE` and `kernel/LICENSE`.

Upstream credit: [KernelSU](https://github.com/tiann/KernelSU) by tiann, and [KernelSU-Next](https://github.com/KernelSU-Next/KernelSU-Next) by rifsxd. FujiSU is a fork and stands on their work.
