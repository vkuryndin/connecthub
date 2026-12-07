#!/usr/bin/env bash
set -euo pipefail

if ! command -v codeql >/dev/null 2>&1; then
    printf '%s\n' 'Команда codeql не найдена. Установите CodeQL Bundle и добавьте codeql в PATH.' >&2
    exit 1
fi

cd -- "$(dirname -- "${BASH_SOURCE[0]}")/.."
source_root=$(pwd -P)
output_dir="$source_root/.codeql"
mkdir -p -- "$output_dir"
work_dir=$(mktemp -d "$output_dir/run.XXXXXXXX")
trap 'rm -rf -- "$work_dir"' EXIT

codeql database create "$work_dir/database" \
    --language=java-kotlin \
    --source-root="$source_root" \
    --command='bash ./gradlew --offline --no-daemon --no-build-cache clean compileJava compileTestJava'

codeql database analyze "$work_dir/database" \
    'codeql/java-queries:codeql-suites/java-code-scanning.qls' \
    --format=sarifv2.1.0 \
    --output="$work_dir/java.sarif"

mv -f -- "$work_dir/java.sarif" "$output_dir/java.sarif"
printf 'Отчёт CodeQL: %s\n' "$output_dir/java.sarif"
