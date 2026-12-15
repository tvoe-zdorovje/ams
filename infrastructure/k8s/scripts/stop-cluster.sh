#!/usr/bin/env bash
set -euo pipefail

DELETE_MODE=false

for arg in "$@"; do
    if [ "$arg" = "--delete" ]; then
        DELETE_MODE=true
        break
    fi
done

echo ""
echo "=== Stopping minikube ==="

minikube stop

if [ "$DELETE_MODE" = true ]; then
    minikube delete --purge
fi

echo "Cluster removed"