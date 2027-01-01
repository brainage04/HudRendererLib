#!/usr/bin/env bash
set -euo pipefail

script=$(realpath "$(dirname "$0")/gallery.sh")
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
cd "$work"

expect_rejection() {
    if bash "$script" check >result 2>&1; then
        echo "Unexpected approval: $1" >&2
        exit 1
    fi
    grep -F -- "$1" result
}

mkdir gallery
printf original >'gallery/HUD editor.png'
expect_rejection gallery.sha256
bash "$script" approve
bash "$script" check
printf changed >'gallery/HUD editor.png'
expect_rejection 'gallery/HUD editor.png'
bash "$script" approve
bash "$script" check
mkdir gallery/detail
cp 'gallery/HUD editor.png' gallery/detail/new.png
expect_rejection gallery/detail/new.png
rm -r gallery/detail 'gallery/HUD editor.png'
expect_rejection 'gallery/HUD editor.png'
