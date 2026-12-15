#!/usr/bin/env bash
# Shared helpers for the cluster bootstrap scripts.
# This file is meant to be sourced, not executed.

# Layout: <project>/infrastructure/k8s/scripts/lib/common.sh
SCRIPTS_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)" # infrastructure/k8s/scripts
K8S_DIR="$(cd "$SCRIPTS_DIR/.." && pwd)"                         # infrastructure/k8s (charts, secrets)
PROJECT_DIR="$(cd "$K8S_DIR/../.." && pwd)"                      # project root
SECRETS_DIR="$K8S_DIR/secrets"
GITHUB_SECRET="$SECRETS_DIR/github-secret.yaml"

# Print a section header: section "Install Kafka"
section() {
  echo ""
  echo "== $* =="
}

# Load a local image into minikube in order to speed up pod startup.
load_image() {
  local image="$1"
  echo ""
  echo "📥 load $image to the minikube"
  minikube image load "$image"
}

# Create the namespace if it does not exist yet.
ensure_namespace() {
  local namespace="$1"
  if ! kubectl get namespace "$namespace" >/dev/null 2>&1; then
    echo "Creating namespace: $namespace"
    kubectl create namespace "$namespace"
  else
    echo "Namespace already exists: $namespace"
  fi
}

# Apply secret manifests to the namespace: apply_secrets <namespace> <file>...
apply_secrets() {
  local namespace="$1"
  shift
  section "🛡️ Applying secrets to [$namespace]"
  local path
  for path in "$@"; do
    kubectl apply -f "$path" -n "$namespace"
  done
}

# Print appVersion from a Chart.yaml: chart_app_version <path/to/Chart.yaml>
chart_app_version() {
  grep '^appVersion:' "$1" | sed -E 's/^appVersion:[[:space:]]*//; s/^"//; s/"$//'
}

# Render a secret with DB init scripts into a chart's templates directory:
# generate_init_scripts_secret <secret-name> <path/to/init_db.sql> <output-file>
generate_init_scripts_secret() {
  local name="$1" sql_file="$2" output="$3"
  section "🧩 Generate [$name] secret"
  kubectl create secret generic "$name" \
    --from-file=01-init.sql="$sql_file" \
    --dry-run=client -o yaml > "$output"
}

# Install a Helm release, skipping it if it is already installed:
# helm_install <release> <namespace> <chart> [extra helm args...]
helm_install() {
  local release="$1" namespace="$2" chart="$3"
  shift 3
  if helm status "$release" -n "$namespace" >/dev/null 2>&1; then
    echo "Release [$release] already installed in namespace [$namespace], skipping"
    return 0
  fi
  helm install "$release" "$chart" -n "$namespace" "$@"
}
