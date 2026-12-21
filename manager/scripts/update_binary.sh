#!/bin/sh

TMPDIR=/dev/tmp
rm -rf $TMPDIR
mkdir -p $TMPDIR 2>/dev/null

ARCH="$(getprop ro.product.cpu.abi)"
OUTFD=/proc/self/fd/$2

ui_print() {
  echo -e "ui_print $1\nui_print" >> $OUTFD
}

if [ ! "$ARCH" = "arm64-v8a" ]; then
    ui_print "- Unsupported architecture: $ARCH"
    exit 1
fi

# Extract fujisud
unzip -o "$3" "lib/$ARCH/libfujisud.so" -d $TMPDIR >&2

FUJISUD="$TMPDIR/lib/$ARCH/libfujisud.so"

chmod 755 "$FUJISUD"

# use fujisud to install or uninstall
case "$3" in
  *uninstall*|*Uninstall*)
    ui_print "- Uninstalling FujiSU..."
    $FUJISUD" uninstall 2>&1 | while read -r line; do
      ui_print "$line"
    done
    ;;
  *)
    ui_print "- Installing FujiSU..."
    "$FUJISUD" boot-patch --flash 2>&1 | while read -r line; do
      ui_print "$line"
    done
    ;;
esac

true
