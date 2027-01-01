#!/usr/bin/env bash
set -euo pipefail
export LC_ALL=C

current=$(mktemp ./gallery.sha256.XXXXXX)
trap 'rm -f "$current"' EXIT
find gallery ! -type d -print0 | sort -z | xargs -0 -r sha256sum >"$current"

case "$*" in
    check)
        if [[ ! -f gallery.sha256 ]]; then
            echo 'Missing gallery.sha256 for:' >&2
            cat "$current" >&2
            exit 1
        fi
        diff -u gallery.sha256 "$current"
        if [[ ! -s $current ]]; then
            echo 'Empty gallery/' >&2
            exit 1
        fi
        ;;
    approve)
        if [[ ! -s $current ]]; then
            echo 'Cannot approve an empty gallery/' >&2
            exit 1
        fi
        mv -T "$current" gallery.sha256
        ;;
    *)
        echo 'Usage: gallery.sh check|approve' >&2
        exit 2
        ;;
esac
