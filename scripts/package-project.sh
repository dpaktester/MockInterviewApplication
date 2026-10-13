#!/usr/bin/env bash
#
# Creates the next-round-prep.zip distribution archive.
#
# Packages the complete source project -- source, configuration, migrations,
# seed data, scripts and documentation -- while excluding dependencies, build
# output, coverage reports and local secrets.
#
# Usage:
#   ./scripts/package-project.sh [output-path]

set -Eeuo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd "${script_dir}/.." && pwd)"
output_path="${1:-${repo_root}/next-round-prep.zip}"

if ! command -v zip >/dev/null 2>&1; then
  echo "error: 'zip' is required but not installed." >&2
  echo "  Debian/Ubuntu: sudo apt-get install zip" >&2
  echo "  macOS:         zip ships with the base system" >&2
  exit 1
fi

echo "Packaging Next Round Prep"
echo "  source : ${repo_root}"
echo "  archive: ${output_path}"

staging="$(mktemp -d)"
staging_root="${staging}/next-round-prep"
cleanup() { rm -rf "${staging}"; }
trap cleanup EXIT

mkdir -p "${staging_root}"

# Copy the tree, excluding dependencies, build output and local secrets.
# *.env.example is kept deliberately: it is the configuration contract.
rsync_available=0
if command -v rsync >/dev/null 2>&1; then rsync_available=1; fi

if [[ "${rsync_available}" -eq 1 ]]; then
  rsync -a \
    --exclude='.git/' \
    --exclude='node_modules/' \
    --exclude='target/' \
    --exclude='dist/' \
    --exclude='build/' \
    --exclude='coverage/' \
    --exclude='.gradle/' \
    --exclude='.idea/' \
    --exclude='.vscode/' \
    --exclude='.vite/' \
    --exclude='.turbo/' \
    --exclude='test-results/' \
    --exclude='playwright-report/' \
    --exclude='blob-report/' \
    --exclude='__pycache__/' \
    --exclude='*.class' \
    --exclude='*.jar' \
    --exclude='*.war' \
    --exclude='*.log' \
    --exclude='*.tsbuildinfo' \
    --exclude='.DS_Store' \
    --exclude='Thumbs.db' \
    --exclude='next-round-prep.zip' \
    --include='*.env.example' \
    --include='.env.example' \
    --exclude='.env' \
    --exclude='.env.*' \
    "${repo_root}/" "${staging_root}/"
else
  # Fallback: git-tracked files only. Requires a clean, committed tree.
  echo "  rsync not found; falling back to 'git ls-files'"
  (cd "${repo_root}" && git ls-files -z) \
    | tar --null -T - -cf - -C "${repo_root}" \
    | tar -xf - -C "${staging_root}"
fi

file_count="$(find "${staging_root}" -type f | wc -l | tr -d ' ')"
echo "  staged ${file_count} file(s)"

rm -f "${output_path}"
(cd "${staging}" && zip -q -r -9 "${output_path}" "next-round-prep")

if [[ ! -f "${output_path}" ]]; then
  echo "error: archive was not created at ${output_path}" >&2
  exit 1
fi

size="$(du -h "${output_path}" | cut -f1)"
echo "  created ${output_path} (${size})"

echo "Verifying archive contents"
entries="$(unzip -Z1 "${output_path}")"

required=(
  "next-round-prep/README.md"
  "next-round-prep/LICENSE"
  "next-round-prep/.env.example"
  "next-round-prep/docker-compose.yml"
  "next-round-prep/backend/pom.xml"
  "next-round-prep/backend/Dockerfile"
  "next-round-prep/frontend/package.json"
  "next-round-prep/frontend/Dockerfile"
  "next-round-prep/backend/src/main/resources/db/migration/V1__extensions_and_identity.sql"
  "next-round-prep/scripts/package-project.sh"
)

missing=0
for entry in "${required[@]}"; do
  if ! grep -Fxq "${entry}" <<<"${entries}"; then
    echo "  missing required entry: ${entry}" >&2
    missing=1
  fi
done
[[ "${missing}" -eq 0 ]] || { echo "error: archive is incomplete." >&2; exit 1; }

if grep -Eq '(^|/)(node_modules|target|dist|\.git)/' <<<"${entries}"; then
  echo "error: archive contains excluded directories." >&2
  grep -E '(^|/)(node_modules|target|dist|\.git)/' <<<"${entries}" | head -10 >&2
  exit 1
fi

if grep -Eq '/\.env$' <<<"${entries}"; then
  echo "error: archive contains a local .env file." >&2
  exit 1
fi

echo "  $(wc -l <<<"${entries}" | tr -d ' ') entries, all required files present, no excluded paths"
echo "Done."
