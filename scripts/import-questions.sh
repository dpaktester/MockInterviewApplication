#!/usr/bin/env bash
#
# Bulk-imports questions into Next Round Prep from a CSV or JSON file.
#
# Authenticates against the API, uploads the file to the bulk import endpoint
# and prints the per-row result, including duplicate detection and validation
# failures. The server validates every row; this script is a thin client.
#
# Only administrators may import directly into the approved state.
# Candidate-authored imports enter the review workflow. The recruiter role
# cannot author or import questions.
#
# Usage:
#   ./scripts/import-questions.sh --file <path> --email <email> [options]
#
# Options:
#   --file <path>       CSV or JSON file to import (required)
#   --email <email>     Account email used to authenticate (required)
#   --password <pw>     Password. Prompted when omitted.
#   --base-url <url>    API base URL (default: http://localhost:8080)
#   --dry-run           Validate only; persist nothing
#   -h, --help          Show this help

set -Eeuo pipefail

file=""
email=""
password=""
base_url="http://localhost:8080"
dry_run=0

while [[ $# -gt 0 ]]; do
  case "$1" in
    --file)     file="$2"; shift 2 ;;
    --email)    email="$2"; shift 2 ;;
    --password) password="$2"; shift 2 ;;
    --base-url) base_url="$2"; shift 2 ;;
    --dry-run)  dry_run=1; shift ;;
    -h | --help)
      sed -n '2,27p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *) echo "error: unknown argument '$1'" >&2; exit 1 ;;
  esac
done

for tool in curl jq; do
  command -v "${tool}" >/dev/null 2>&1 || {
    echo "error: '${tool}' is required but not installed." >&2
    exit 1
  }
done

[[ -n "${file}" ]]  || { echo "error: --file is required" >&2; exit 1; }
[[ -n "${email}" ]] || { echo "error: --email is required" >&2; exit 1; }
[[ -f "${file}" ]]  || { echo "error: import file not found: ${file}" >&2; exit 1; }

case "${file,,}" in
  *.csv | *.json) ;;
  *) echo "error: unsupported file type. Use .csv or .json." >&2; exit 1 ;;
esac

if [[ -z "${password}" ]]; then
  read -r -s -p "Password for ${email}: " password
  echo
fi

base_url="${base_url%/}"

echo "Authenticating as ${email}"
login_payload="$(jq -n --arg e "${email}" --arg p "${password}" \
  '{email: $e, password: $p}')"
unset password

login_response="$(curl -fsS -X POST "${base_url}/api/v1/auth/login" \
  -H 'Content-Type: application/json' \
  -d "${login_payload}")" || {
  echo "error: authentication failed." >&2
  exit 1
}

token="$(jq -r '.accessToken // empty' <<<"${login_response}")"
[[ -n "${token}" ]] || { echo "error: no access token returned." >&2; exit 1; }

endpoint="${base_url}/api/v1/questions/import"
[[ "${dry_run}" -eq 0 ]] || endpoint="${endpoint}?dryRun=true"

echo "Uploading $(basename "${file}")"
[[ "${dry_run}" -eq 0 ]] || echo "  dry run - nothing will be persisted"

response="$(curl -sS -X POST "${endpoint}" \
  -H "Authorization: Bearer ${token}" \
  -F "file=@${file}")"

if ! jq -e '.batchId' >/dev/null 2>&1 <<<"${response}"; then
  echo "error: import request failed." >&2
  echo "${response}" >&2
  exit 1
fi

echo
echo "Import batch $(jq -r '.batchId' <<<"${response}")"
echo "  total rows : $(jq -r '.totalRows' <<<"${response}")"
echo "  imported   : $(jq -r '.importedCount' <<<"${response}")"
echo "  duplicates : $(jq -r '.duplicateCount' <<<"${response}")"
echo "  failed     : $(jq -r '.failedCount' <<<"${response}")"
echo "  status     : $(jq -r '.status' <<<"${response}")"

error_count="$(jq -r '(.errors // []) | length' <<<"${response}")"
if [[ "${error_count}" -gt 0 ]]; then
  echo
  echo "Row errors:"
  jq -r '(.errors // [])[:50][] | "  row \(.rowNumber): [\(.errorCode)] \(.message)"' \
    <<<"${response}"
  if [[ "${error_count}" -gt 50 ]]; then
    batch_id="$(jq -r '.batchId' <<<"${response}")"
    echo "  ... and $((error_count - 50)) more. Fetch the full report at:"
    echo "  GET ${base_url}/api/v1/questions/import/${batch_id}/errors"
  fi
fi

[[ "$(jq -r '.failedCount' <<<"${response}")" -eq 0 ]] || exit 1
