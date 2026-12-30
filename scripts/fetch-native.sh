#!/usr/bin/env bash
# Puts Termux's arm64 proot and its libraries into jniLibs.
set -euo pipefail
repo=https://packages.termux.dev/apt/termux-main
out=$PWD/app/src/main/jniLibs/arm64-v8a
tmp=$(mktemp -d)
mkdir -p "$out"
curl -fsSL "$repo/dists/stable/main/binary-aarch64/Packages" -o "$tmp/Packages"
for pkg in proot libtalloc libandroid-shmem; do
  entry=$(awk -v p="$pkg" 'BEGIN{RS="";FS="\n"} $1=="Package: "p' "$tmp/Packages")
  file=$(echo "$entry" | sed -n 's/^Filename: //p')
  sum=$(echo "$entry" | sed -n 's/^SHA256: //p')
  curl -fsSL "$repo/$file" -o "$tmp/$pkg.deb"
  echo "$sum  $tmp/$pkg.deb" | sha256sum -c -
  dpkg-deb -x "$tmp/$pkg.deb" "$tmp/root"
done
u=$tmp/root/data/data/com.termux/files/usr
cp "$u/bin/proot" "$out/libproot.so"
cp "$u/libexec/proot/loader" "$out/libproot-loader.so"
cp -L "$u/lib/libtalloc.so.2" "$out/libtalloc.so"
cp "$u/lib/libandroid-shmem.so" "$out/"
patchelf --set-soname libtalloc.so "$out/libtalloc.so"
patchelf --replace-needed libtalloc.so.2 libtalloc.so "$out/libproot.so"
