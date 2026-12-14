# k8s cluster scripts

Scripts for bootstrapping the local minikube cluster. They can be run from any directory.

```
scripts/
├── start-cluster.sh        # entry point: minikube + addons + selected namespaces
├── stop-cluster.sh         # removes namespaces and stops minikube
├── lib/common.sh           # shared helpers and paths (sourced, not executed)
└── namespaces/             # one script per namespace
    ├── kafka.sh            # Strimzi operator, Kafka, Schema Registry, Kafka Connect
    ├── infrastructure.sh   # Redis, Config Server, Keycloak
    ├── services.sh         # business services (+ DB, liquibase, port-forwards), gateway
    └── telemetry.sh        # Grafana LGTM
```

Charts and secrets live one level up, in `infrastructure/k8s/` (`kafka-infra/`, `infrastructure/`,
`services/`, `telemetry/`, `secrets/`).

## Start

```bash
./infrastructure/k8s/scripts/start-cluster.sh                       # all namespaces
./infrastructure/k8s/scripts/start-cluster.sh kafka infrastructure  # only the given namespaces
./infrastructure/k8s/scripts/start-cluster.sh --help
```

Available namespaces: `kafka`, `infrastructure`, `services`, `telemetry`.
They are always installed in this order (dependency order), regardless of the argument order.

Already installed Helm releases are skipped, so the script can be re-run to add namespaces.

## Telemetry secrets

The Grafana LGTM chart generates random S3 and Grafana admin credentials on first install and
preserves the Kubernetes Secrets when the release is uninstalled. Reinstall with the same release
name and namespace to reuse the credentials and persistent data. Do not delete the retained
Secrets or PVCs if you intend to reuse them.

A single namespace can also be installed into an already running minikube directly:

```bash
./infrastructure/k8s/scripts/namespaces/services.sh
```

The `services` namespace starts `kubectl port-forward` for every service (and its DB) and
`minikube mount` for the gateway (log: `${TMPDIR:-/tmp}/ams-minikube-mount.log`) in the background.

## Stop

```bash
./infrastructure/k8s/scripts/stop-cluster.sh           # delete namespaces, stop minikube
./infrastructure/k8s/scripts/stop-cluster.sh --delete  # also delete the minikube cluster
```
