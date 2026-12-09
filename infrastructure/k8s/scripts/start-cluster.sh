#!/usr/bin/env bash
# Entry point: starts and configures minikube, then installs the requested namespaces.
#
# Usage: ./start-cluster.sh [namespace...]
#   ./start-cluster.sh                       # install all namespaces
#   ./start-cluster.sh kafka infrastructure  # install only kafka and infrastructure
#
# Namespaces are always installed in dependency order (see ALL_NAMESPACES),
# regardless of the order of the arguments.
set -euo pipefail

source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/lib/common.sh"
NAMESPACES_DIR="$SCRIPTS_DIR/namespaces"

ALL_NAMESPACES=(kafka infrastructure services telemetry)

usage() {
  echo "Usage: $(basename "$0") [namespace...]"
  echo ""
  echo "Starts minikube and installs the given namespaces (all if none given)."
  echo "Available namespaces: ${ALL_NAMESPACES[*]}"
}

contains() {
  local needle="$1" item
  shift
  for item in "$@"; do
    [ "$item" = "$needle" ] && return 0
  done
  return 1
}

# --- Parse arguments ---
REQUESTED=()
for arg in "$@"; do
  case "$arg" in
    -h|--help)
      usage
      exit 0
      ;;
    all)
      REQUESTED+=("${ALL_NAMESPACES[@]}")
      ;;
    *)
      if ! contains "$arg" "${ALL_NAMESPACES[@]}"; then
        echo "❌ Unknown namespace: $arg" >&2
        usage >&2
        exit 1
      fi
      REQUESTED+=("$arg")
      ;;
  esac
done

if [ ${#REQUESTED[@]} -eq 0 ]; then
  REQUESTED=("${ALL_NAMESPACES[@]}")
fi

# Keep dependency order and drop duplicates
SELECTED=()
for ns in "${ALL_NAMESPACES[@]}"; do
  if contains "$ns" "${REQUESTED[@]}"; then
    SELECTED+=("$ns")
  fi
done

echo "project root directory = $PROJECT_DIR"
echo "namespaces to install = ${SELECTED[*]}"

# --- Minikube ---
echo ""
echo "=== 👨🏻‍🔧 Starting Kubernetes cluster 🆕 ==="

if ! minikube status >/dev/null 2>&1; then
  minikube start --cpus=4 --memory=12g
  minikube ssh 'echo "fs.inotify.max_user_instances = 8192" | sudo tee /etc/sysctl.d/99-inotify.conf && sudo sysctl -p /etc/sysctl.d/99-inotify.conf'
else
  echo "Minikube already running"
fi

section "Enable the ingress addon"
minikube addons enable ingress

# Postgres images are shared by infrastructure (keycloak) and services
if contains infrastructure "${SELECTED[@]}" || contains services "${SELECTED[@]}"; then
  load_image "docker.io/bitnamilegacy/postgresql:15.4.0-debian-11-r45" # speeds up postgres startup
  load_image "postgres:17"                                              # speeds up liquibase initContainer startup
fi

# --- Namespaces ---
for ns in "${SELECTED[@]}"; do
  bash "$NAMESPACES_DIR/$ns.sh"
done

echo ""
echo "=== 🧑🏻‍🔧💬 Cluster bootstrap finished ==="

kubectl get pods -A
