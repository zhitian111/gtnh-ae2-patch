#!/bin/bash
set -euo pipefail
cd "$(dirname "$0")"
source ./env.sh
bash test-focus.sh "$A" false
bash test-focus.sh "build/candidate/${A##*/}" true
bash test-gt.sh
bash test-fc.sh
