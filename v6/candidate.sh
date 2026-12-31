#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
source ./env.sh
for path in "$A" "$G" "$F"; do
 test ! -e "build/candidate/${path##*/}" || { echo "Existing candidate: ${path##*/}" >&2; exit 1; }
done
bash build.sh ae "build/candidate/${A##*/}"
bash build.sh gt "build/candidate/${G##*/}"
bash build.sh fc "build/candidate/${F##*/}"
bash verify.sh
