#!/usr/bin/env bash
# Installs the [infrastructure] namespace: Redis, Config Server, Keycloak.
set -euo pipefail

source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../lib/common.sh"

NAMESPACE="infrastructure"
CHARTS_DIR="$K8S_DIR/infrastructure"

echo ""
echo "=== 📥 Creating [$NAMESPACE] namespace ==="
ensure_namespace "$NAMESPACE"
apply_secrets "$NAMESPACE" "$GITHUB_SECRET"

# --- Redis ---
SERVICE="redis"
section "📥 Install [$SERVICE]"
helm_install "$SERVICE" "$NAMESPACE" oci://registry-1.docker.io/bitnamicharts/redis \
  -f "$CHARTS_DIR/$SERVICE/values.yaml"

# --- Config Server ---
SERVICE="config-server"
CHART="$CHARTS_DIR/$SERVICE"
section "📥 Install [$SERVICE]"
load_image "springcloud/spring-cloud-kubernetes-configserver:$(chart_app_version "$CHART/Chart.yaml")"
helm_install "$SERVICE" "$NAMESPACE" "$CHART" --timeout 5m

# --- Keycloak ---
SERVICE="keycloak"
CHART="$CHARTS_DIR/$SERVICE"
section "📥 Install [$SERVICE]"
load_image "ghcr.io/tvoe-zdorovje/ams/keycloak:$(chart_app_version "$CHART/Chart.yaml")"
generate_init_scripts_secret "$SERVICE-postgres-init-scripts" \
  "$PROJECT_DIR/infrastructure/$SERVICE/database/init_db.sql" \
  "$CHART/templates/init-scripts_secret.yaml"
helm dependency update "$CHART"
helm_install "$SERVICE" "$NAMESPACE" "$CHART" --timeout 5m
