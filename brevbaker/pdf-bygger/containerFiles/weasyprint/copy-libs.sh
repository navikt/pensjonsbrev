#!/bin/sh
# Used by the weasyprint stage in pdf-bygger's Dockerfile.
#
# WeasyPrint loads Pango, HarfBuzz, fontconfig and GObject at runtime (via cffi). They are installed
# with apk in the Wolfi build stage, but the final JRE image has no package manager and no such libraries.
# This script copies the libraries WeasyPrint needs, plus everything they depend on, into
# /opt/weasyprint/lib. That whole directory is copied into the final image, and weasyprint-pdfaua
# sets LD_LIBRARY_PATH to it before starting.
#
# Usage (from the Dockerfile): copy-libs.sh /opt/weasyprint/lib libpango-1.0.so.0 libharfbuzz.so.0 ...
set -eu

# The build stage's dynamic linker. Run with --list it prints every library a file depends on (like ldd).
find_dynamic_linker() {
    ls /lib/ld-linux-x86-64.so.2 /usr/lib/ld-linux-x86-64.so.2 /lib64/ld-linux-x86-64.so.2 2>/dev/null | head -n 1
}

# Resolves where apk installed a library, or exits if it is missing (e.g. a package was not installed).
find_library() {
    name="$1"
    path=$(ls "/usr/lib/$name" "/lib/$name" 2>/dev/null | head -n 1)
    if [ -z "$path" ]; then
        echo "Library not found: $name" >&2
        exit 1
    fi
    echo "$path"
}

# Prints "<soname> <path>" for the library itself and every library it depends on.
# The linker prints lines like "libfoo.so.1 => /usr/lib/libfoo.so.1 (0x...)"; only lines with an absolute path are kept.
list_with_dependencies() {
    name="$1"
    path=$(find_library "$name")
    {
        echo "$name => $path"
        "$dynamic_linker" --list "$path"
    } | awk '$2 == "=>" && $3 ~ /^\// { print $1, $3 }'
}

# glibc libraries are skipped: the final JRE image already has them, and they must match its own linker.
is_system_library() {
    case "$1" in
        ld-linux*|libc.so*|libm.so*|libpthread.so*|libdl.so*|librt.so*|libutil.so*|libresolv.so*) return 0 ;;
        *) return 1 ;;
    esac
}

target="$1"
shift
mkdir -p "$target"
dynamic_linker=$(find_dynamic_linker)

# Checked up front so a missing library fails the Docker build. A failure inside the pipeline below would not.
for name in "$@"; do
    find_library "$name" > /dev/null
done

for name in "$@"; do
    list_with_dependencies "$name"
done | sort -u | while read -r soname path; do
    # -L follows apk's symlinks, so the real file is stored under the soname WeasyPrint asks the linker for.
    is_system_library "$soname" || cp -L "$path" "$target/$soname"
done
