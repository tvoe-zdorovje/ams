#!/usr/bin/env bash
# Installs the [services] namespace: business services (+ their DBs and liquibase) and the gateway.
set -euo pipefail

source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../lib/common.sh"

NAMESPACE="services"
SERVICES_DIR="$K8S_DIR/services"

# name:servicePort:dbPort (dbPort 0000 = service without DB)
SERVICES=(
  "auth:8180:0000"
  "administration:8181:5441"
  "appointment:8182:5442"
  "brand:8183:5443"
  "studio:8184:5444"
  "user:8185:5445"
)

echo ""
echo "=== 📥 Creating [$NAMESPACE] namespace ==="
ensure_namespace "$NAMESPACE"
apply_secrets "$NAMESPACE" "$GITHUB_SECRET"

section "Install Services Charts"

for entry in "${SERVICES[@]}"; do
  IFS=':' read -r service servicePort dbPort <<< "$entry"
  CHART="$SERVICES_DIR/$service"

  WITH_DB=true
  if [ "$dbPort" = "0000" ]; then
    WITH_DB=false
  fi

  load_image "ghcr.io/tvoe-zdorovje/ams/$service-service:$(chart_app_version "$CHART/charts/service/Chart.yaml")"

  if [ "$WITH_DB" = true ]; then
    load_image "ghcr.io/tvoe-zdorovje/ams/$service-service-liquibase:$(chart_app_version "$CHART/charts/liquibase/Chart.yaml")"
    generate_init_scripts_secret "$service-postgres-init-scripts" \
      "$PROJECT_DIR/$service-service/database/init_db.sql" \
      "$CHART/templates/init-scripts_secret.yaml"
  fi

  section "📥 Install [ $service ] Service"

  helm dependency update "$CHART/charts/service"
  if [ "$WITH_DB" = true ]; then
    helm dependency update "$CHART/charts/liquibase"
  fi
  helm dependency update "$CHART"

  helm_install "$service-service" "$NAMESPACE" "$CHART" --timeout 30m

  echo ":: Port forward for $service: $servicePort -> 8080"
  kubectl port-forward -n "$NAMESPACE" "service/$service-service" "$servicePort:8080" &
  if [ "$WITH_DB" = true ]; then
    echo ":: Port forward for $service: $dbPort -> 5432"
    kubectl port-forward -n "$NAMESPACE" "service/$service-service-postgresql" "$dbPort:5432" &
  fi
done

# --- Gateway ---
SERVICE="gateway"
CHART="$SERVICES_DIR/$SERVICE"
section "📥 Install [ Gateway ] Service"

load_image "ghcr.io/tvoe-zdorovje/ams/$SERVICE-service:$(chart_app_version "$CHART/Chart.yaml")"
load_image "ghcr.io/apollographql/router:v2.2.0"

echo ""
echo " 📥 Mount graphql directory"
MOUNT_LOG="${TMPDIR:-/tmp}/ams-minikube-mount.log"
echo "minikube mount log: $MOUNT_LOG"
nohup minikube mount "$PROJECT_DIR/$SERVICE/apollo/router/build/":"/gateway/router/build/" > "$MOUNT_LOG" 2>&1 &

helm dependency update "$CHART"
helm_install "$SERVICE" "$NAMESPACE" "$CHART" --timeout 30m
