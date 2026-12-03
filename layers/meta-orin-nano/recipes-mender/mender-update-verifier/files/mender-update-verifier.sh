#!/bin/sh
# Preserve Mender's pending-commit marker until Mender commits or rolls back.
# The stock Tegra verifier clears this marker whenever either EFI slot is
# unbootable, causing the rootfs-image module to reject a valid commit.
exit 0
