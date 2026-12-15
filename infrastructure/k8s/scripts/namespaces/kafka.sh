#!/usr/bin/env bash
# Installs the [kafka] namespace: Strimzi operator, Kafka, Schema Registry, Kafka Connect.
set -euo pipefail

source "$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)/../lib/common.sh"

NAMESPACE="kafka"
CHARTS_DIR="$K8S_DIR/kafka-infra"
STRIMZI_RELEASE="strimzi-rlz"

echo ""
echo "=== 📥 Creating [$NAMESPACE] namespace ==="
ensure_namespace "$NAMESPACE"

section "⚙️ Installing Strimzi operator"

if kubectl get deployment strimzi-cluster-operator -n "$NAMESPACE" &>/dev/null; then
  echo "Strimzi operator already exists in namespace '$NAMESPACE'"
else
  helm repo add strimzi https://strimzi.io/charts/ >/dev/null 2>&1 || true
  helm repo update

  helm upgrade --install "$STRIMZI_RELEASE" strimzi/strimzi-kafka-operator \
    --namespace "$NAMESPACE"

  section "Waiting for Strimzi operator"
  kubectl wait deployment/strimzi-cluster-operator \
    -n "$NAMESPACE" \
    --for=condition=Available \
    --timeout=300s
fi

apply_secrets "$NAMESPACE" "$GITHUB_SECRET"

section "📤 Install Kafka"
load_image "quay.io/strimzi/kafka:1.0.1-kafka-4.2.0"
helm_install kafka "$NAMESPACE" "$CHARTS_DIR/kafka"

section "📤 Install Schema Registry"
load_image "confluentinc/cp-schema-registry:8.0.3"
helm_install schema-registry "$NAMESPACE" "$CHARTS_DIR/schema-registry"

section "📤 Install Kafka-Connect"
# FIXME smth wrong happens
#load_image "ghcr.io/tvoe-zdorovje/ams/kafka-connect:strimzi-4.2.0"
load_image "quay.io/strimzi/buildah:1.0.1" # Kafka Connect Build
helm_install kafka-connect "$NAMESPACE" "$CHARTS_DIR/kafka-connect"
