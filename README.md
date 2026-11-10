# ams - WIP

Run the project by Docker Compose
- `docker compose up`

Stop all containers and remove all images and volumes
- `.reset_docker.sh`

Run the project by k8s (see [infrastructure/k8s/scripts/README.md](infrastructure/k8s/scripts/README.md))
- `./infrastructure/k8s/scripts/start-cluster.sh` - starts minikube and installs all namespaces
- `./infrastructure/k8s/scripts/start-cluster.sh kafka infrastructure` - installs only the given namespaces

Stop k8s cluster removing all namespaces
- `./infrastructure/k8s/scripts/stop-cluster.sh`

Use `--delete` flag to delete the cluster
- `./infrastructure/k8s/scripts/stop-cluster.sh --delete`


Build docker images
- `./build-docker-images.sh --liquibase --latest --push`
- `--liquibase` flag includes liquibase images
- `--latest` flag tags images as latest
- `--push` pushes images to the remote repository