# Boot logo: POWERED BY nextman

Before Android's boot animation the ZX507 shows the bootloader's pictures: SONY, the
unlocked-bootloader warning (only on an unlocked unit), then the W. WALKMAN logo with POWERED BY
android at the bottom. The kernel keeps that last one on screen until the boot animation starts,
about 25 s into a boot. `scripts/boot-logo.sh` changes it to POWERED BY nextman, with Kevin
Chang's nextman wordmark (used with his permission, not under the GPL). Nothing else changes.
Tried on one unit, 2026-12-07.

## Where the pictures are

The `boot_logo` partition (8 MiB, one copy, not A/B) is an ext4 filesystem with five gzipped
720x1280 24-bit BMPs: `icx_uboot` (SONY), `boot_orange` (the warning), `icx_kernel_logo`,
`icx_low_battery` and `icx_pre_charge`. The bootloader reads them by name
(`kernel_logo=icx_kernel_logo.bmp.gz`, `splashpos=m,m`) and passes the picture to the kernel
(`dmesg`: `[kernel logo] Loaded fb from boot loader.`). Flashing the kit's images does not touch
the partition, and neither does a `-KeepData` or a full install.

`scripts/boot-logo.py` changes only the pixels of the bottom block of `icx_kernel_logo`: "android"
goes, the wordmark goes where it was (centred, on its baseline), and POWERED BY moves 9 pixels
left to line up with it. It accepts only the picture of firmware 4.06.00 (sha256 in the
script) and refuses anything else. `scripts/boot-logo.sh` puts the new file into a copy of the
partition with the old file's mode, owner, flags and times, reads it back, and checks that the
other four pictures are unchanged and that e2fsck finds nothing the original did not have.

## Steps

You need root on the unit (a build with `KEEP_SU=1`), and on the build host e2fsprogs, gzip and
Python 3. The partition holds Sony's pictures: keep both images to yourself.

1. Copy the partition off the unit. Keep this file: it is the way back.

   ```
   adb shell su -c "'dd if=/dev/block/by-name/boot_logo of=/data/local/tmp/boot_logo-stock.img; chmod 644 /data/local/tmp/boot_logo-stock.img'"
   adb pull /data/local/tmp/boot_logo-stock.img
   adb shell rm /data/local/tmp/boot_logo-stock.img
   ```

   It is 8,388,608 bytes.

2. Make the new one:

   ```
   scripts/boot-logo.sh boot_logo-stock.img boot_logo-nextman.img
   ```

3. Write it and read it back. The two hashes must be equal before you reboot.

   ```
   adb push boot_logo-nextman.img /data/local/tmp/
   adb shell su -c "'dd if=/data/local/tmp/boot_logo-nextman.img of=/dev/block/by-name/boot_logo bs=1048576 conv=fsync'"
   adb shell su -c "'sha256sum /dev/block/by-name/boot_logo'"
   sha256sum boot_logo-nextman.img
   adb shell rm /data/local/tmp/boot_logo-nextman.img
   ```

4. Reboot. The logo after the warning reads POWERED BY nextman.

To go back, write `boot_logo-stock.img` the same way. If the hashes in step 3 differ, write the
file again, or write the stock copy, before rebooting. Going by its messages, a bootloader
that cannot read the picture reports it ("[boot logo] ext4fs_read failed", "GUNZIP ERROR - image
not loaded") and shows none. That case was not tried.
