# FujiSU — Upstream Notice

FujiSU is an independent fork. It stands on the work of the upstream
projects credited below, and their copyright and license terms continue to
apply to the derived portions of this code (see `LICENSE`, `kernel/LICENSE`).

This file is the single place where upstream project names appear, so the
rest of the repository can carry a clean, self-contained FujiSU identity.

## Lineage

- **KernelSU** — https://github.com/tiann/KernelSU — by tiann.
  The original kernel-based root solution for Android; the foundation of
  the driver, userspace daemon and manager architecture.
- **KernelSU-Next** — https://github.com/KernelSU-Next/KernelSU-Next — by rifsxd.
  The direct parent fork of FujiSU. FujiSU's manager, kernel driver layout
  and CI infrastructure descend from it.
- **Susfs4ksu** — https://gitlab.com/simonpunk/susfs4ksu — kernel-level
  root-hiding extension (SUSFS).
- **Susfs4ksu-lkm** — https://github.com/inforcqb/susfs4ksu-lkm — SUSFS ported
  as a loadable kernel module; the basis of the FujiSU guard LKM builds.

## License obligations

Kernel driver and userspace: GPL-3.0-or-later (inheriting the upstream
KernelSU lineage). Manager app: follows the upstream app license. See
`LICENSE` and `kernel/LICENSE`. Corresponding source for this fork is
available in this repository.
