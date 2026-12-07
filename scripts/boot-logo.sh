#!/usr/bin/env bash
# The boot_logo partition with "POWERED BY nextman" under the W mark (scripts/boot-logo.py,
# devlog 2026-12-07). <in.img> is a copy of the unit's own boot_logo partition, an 8 MiB ext4
# filesystem with the bootloader's pictures (docs/boot-logo.md has the adb commands). Those are
# Sony's: keep <in.img> and <out.img> to yourself. Only icx_kernel_logo.bmp.gz changes, with its
# old mode, owner and times; the rest of the filesystem stays as it was.
#
# Usage: scripts/boot-logo.sh <in.img> <out.img>

set -euo pipefail
IN="$1"
OUT="$2"
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
WORDMARK="$ROOT/apps/modes/res/drawable-nodpi/nextman_wordmark.png"
F=/icx_kernel_logo.bmp.gz
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

[ "$(stat -c %s "$IN")" = 8388608 ] || { echo "$IN: not 8 MiB, not a boot_logo partition" >&2; exit 1; }
[ ! -e "$OUT" ] || { echo "$OUT exists" >&2; exit 1; }
# Sony's filesystem already fails one check ("Padding at end of inode bitmap is not set", as
# make_ext4fs leaves it; debugfs sets the padding when it writes). The result may report no
# problem the original does not.
problems() {
	e2fsck -fn "$1" 2>&1 | grep -vE '^(e2fsck [0-9.]+ \(|Pass [1-5]:|$)|: [0-9]+/[0-9]+ files|WARNING: Filesystem still has errors' || true
}
before=$(problems "$IN")
grep -q 'Pass 5' < <(e2fsck -fn "$IN" 2>&1) || { echo "$IN: not an ext4 filesystem" >&2; exit 1; }

debugfs -R "dump $F $WORK/old.bmp.gz" "$IN" 2>/dev/null
[ -s "$WORK/old.bmp.gz" ] || { echo "$IN: no $F" >&2; exit 1; }
gzip -dc "$WORK/old.bmp.gz" >"$WORK/old.bmp"
env -u PYTHONHOME -u PYTHONPATH /usr/bin/python3 -I "$ROOT/scripts/boot-logo.py" \
	"$WORK/old.bmp" "$WORDMARK" "$WORK/new.bmp"
gzip -9n -c "$WORK/new.bmp" >"$WORK/new.bmp.gz"

stat=$(debugfs -R "stat $F" "$IN" 2>/dev/null)
field() { sed -n "s/.*$1: *\([^ ]*\).*/\1/p" <<<"$stat" | head -1; }
mode=$(field Mode)
uid=$(field User)
gid=$(field Group)
cp "$IN" "$OUT"
{
	echo "rm $F"
	echo "write $WORK/new.bmp.gz $F"
	echo "sif $F mode 0$(printf %o $((8#$mode | 8#100000)))"
	echo "sif $F uid $uid"
	echo "sif $F gid $gid"
	echo "sif $F flags $(field Flags)"
	for t in atime ctime mtime; do
		echo "sif $F $t @$((16#$(field "$t" | sed 's/^0x//; s/:.*//')))"
	done
} >"$WORK/cmds"
debugfs -w -f "$WORK/cmds" "$OUT" >"$WORK/debugfs.log" 2>&1
if grep -vE '^(debugfs [0-9.]+ \(|debugfs: |Allocated inode: [0-9]+$|$)' "$WORK/debugfs.log" | grep -q .; then
	cat "$WORK/debugfs.log" >&2
	rm -f "$OUT"
	exit 1
fi
new=$(comm -13 <(sort <<<"$before") <(problems "$OUT" | sort))
[ -z "$new" ] || { echo "$new" >&2; echo "$OUT: e2fsck finds more than in $IN" >&2; rm -f "$OUT"; exit 1; }

debugfs -R "dump $F $WORK/check.bmp.gz" "$OUT" 2>/dev/null
cmp -s "$WORK/check.bmp.gz" "$WORK/new.bmp.gz" || { echo "$OUT: $F does not read back" >&2; rm -f "$OUT"; exit 1; }
for g in /boot_orange.bmp.gz /icx_low_battery.bmp.gz /icx_pre_charge.bmp.gz /icx_uboot.bmp.gz; do
	debugfs -R "dump $g $WORK/a" "$IN" 2>/dev/null
	debugfs -R "dump $g $WORK/b" "$OUT" 2>/dev/null
	cmp -s "$WORK/a" "$WORK/b" || { echo "$OUT: $g changed" >&2; rm -f "$OUT"; exit 1; }
done
echo "$OUT: $F with POWERED BY nextman ($(stat -c %s "$WORK/new.bmp.gz") bytes), sha256 $(sha256sum "$OUT" | cut -c1-16)"
