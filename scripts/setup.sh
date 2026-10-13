#!/usr/bin/env bash
#
# Prepares a local development environment for Next Round Prep.
#
# Verifies required tooling, creates .env from .env.example with a generated
# JWT secret, installs frontend dependencies and resolves backend
# dependencies. Does not start any service.
#
# Usage:
#   ./scripts/setup.sh [--skip-install]

set -Eeuo pipefail

script_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
repo_root="$(cd "${script_dir}/.." && pwd)"
skip_install=0
issues=()

for arg in "$@"; do
  case "${arg}" in
    --skip-install) skip_install=1 ;;
    -h | --help)
      sed -n '2,12p' "${BASH_SOURCE[0]}" | sed 's/^# \{0,1\}//'
      exit 0
      ;;
    *)
      echo "error: unknown argument '${arg}'" >&2
      exit 1
      ;;
  esac
done

check_tool() {
  local name="$1" command="$2" hint="$3"
  if command -v "${command}" >/dev/null 2>&1; then
    echo "  [ok]   ${name}"
    return 0
  fi
  echo "  [miss] ${name} - ${hint}"
  issues+=("${name} is not available: ${hint}")
  return 1
}

echo "Checking prerequisites"
has_java=0;  check_tool "Java 21"     java   "install JDK 21 and put it on PATH" && has_java=1
has_maven=0; check_tool "Maven 3.9+"  mvn    "install Apache Maven 3.9 or newer" && has_maven=1
has_node=0;  check_tool "Node 20.19+" node   "install Node.js 20.19 or newer" && has_node=1
check_tool "Docker" docker "optional, required only for the Compose stack" || true

if [[ "${has_java}" -eq 1 ]]; then
  java_version="$(java -version 2>&1 | head -n1)"
  echo "         ${java_version}"
  if ! grep -Eq '"(2[1-9]|[3-9][0-9])' <<<"${java_version}"; then
    issues+=("Java 21 or newer is required. Found: ${java_version}")
  fi
fi

if [[ "${has_node}" -eq 1 ]]; then
  node_version="$(node -v | tr -d 'v')"
  echo "         node ${node_version}"
  if [[ "${node_version%%.*}" -lt 20 ]]; then
    issues+=("Node 20.19 or newer is required. Found ${node_version}.")
  fi
fi

# --- .env -------------------------------------------------------------------
env_path="${repo_root}/.env"
env_example_path="${repo_root}/.env.example"

if [[ -f "${env_path}" ]]; then
  echo "Existing .env left untouched"
else
  echo "Creating .env from .env.example"
  if command -v openssl >/dev/null 2>&1; then
    secret="$(openssl rand -base64 48 | tr -d '\n')"
  else
    secret="$(head -c 48 /dev/urandom | base64 | tr -d '\n')"
  fi
  # Escape characters that would be interpreted in the sed replacement.
  escaped_secret="$(printf '%s' "${secret}" | sed -e 's/[\/&|]/\\&/g')"
  sed "s|^NRP_JWT_SECRET=.*$|NRP_JWT_SECRET=${escaped_secret}|" \
    "${env_example_path}" >"${env_path}"
  chmod 600 "${env_path}"
  echo "  wrote .env with a freshly generated NRP_JWT_SECRET"
  echo "  .env is git-ignored. Never commit it."
fi

# --- dependencies -----------------------------------------------------------
if [[ "${skip_install}" -eq 0 ]]; then
  if [[ "${has_node}" -eq 1 ]]; then
    echo "Installing frontend dependencies"
    (cd "${repo_root}/frontend" && npm install --no-fund --no-audit)
  fi
  if [[ "${has_maven}" -eq 1 ]]; then
    echo "Resolving backend dependencies"
    (cd "${repo_root}/backend" && mvn -B -ntp dependency:go-offline)
  fi
fi

# --- summary ----------------------------------------------------------------
echo
if [[ "${#issues[@]}" -gt 0 ]]; then
  echo "Setup finished with issues:"
  for issue in "${issues[@]}"; do echo "  - ${issue}"; done
else
  echo "Setup complete."
fi

echo
echo "Next steps:"
echo "  docker compose -f docker-compose.yml -f docker-compose.dev.yml up -d --build"
echo "  or run the backend and frontend separately - see README.md"
