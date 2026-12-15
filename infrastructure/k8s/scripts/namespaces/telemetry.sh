#!/usr/bin/env bash
# Installs the [telemetry] namespace: Grafana LGTM stack.
set -euo pipefail

source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../lib/common.sh"

NAMESPACE="telemetry"
CHART="$K8S_DIR/telemetry/grafana-lgtm"

echo ""
echo "=== 📥 Creating [$NAMESPACE] namespace ==="
ensure_namespace "$NAMESPACE"

section "📥 Install [ Grafana LGTM ] Service"
helm dependency update "$CHART"
helm_install lgtm "$NAMESPACE" "$CHART"
