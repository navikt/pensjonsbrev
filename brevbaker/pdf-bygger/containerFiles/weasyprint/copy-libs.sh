#!/bin/sh
set -eu
target="$1"
shift
mkdir -p "$target"
ldso=$(ls /lib/ld-linux-x86-64.so.2 /usr/lib/ld-linux-x86-64.so.2 /lib64/ld-linux-x86-64.so.2 2>/dev/null | head -n 1)
for name in "$@"; do
    path=$(ls "/usr/lib/$name" "/lib/$name" 2>/dev/null | head -n 1)
    [ -n "$path" ] || { echo "Fant ikke $name" >&2; exit 1; }
    { echo "$name => $path"; "$ldso" --list "$path"; } | awk '$2 == "=>" && $3 ~ /^\// { print $1, $3 }'
done | sort -u | while read -r soname path; do
    case "$soname" in
        ld-linux*|libc.so*|libm.so*|libpthread.so*|libdl.so*|librt.so*|libutil.so*|libresolv.so*) ;;
        *) cp -L "$path" "$target/$soname" ;;
    esac
done
