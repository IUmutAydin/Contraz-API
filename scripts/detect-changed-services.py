import json
import subprocess
import sys


SERVICES = (
    "config-server",
    "eureka-server",
    "api-gateway",
    "user-service",
    "debate-service",
    "file-service",
    "notification-service",
)

INFRA_PATHS = (
    "docker-compose.infra.yaml",
    "docker/init-scripts/",
)

ALLOY_PATHS = (
    "docker-compose.alloy.yaml",
    "monitoring/alloy/",
)

DATABASE_INFRA_PATHS = (
    "docker-compose.infra.yaml",
    "docker/init-scripts/",
)

CDC_PRODUCER_SERVICES = (
    "user-service",
    "debate-service",
    "file-service",
    "notification-service",
)

CDC_PATHS = (
    "docker-compose.cdc-bootstrap.yaml",
    "debezium/",
    "docker/Dockerfile.cdc-bootstrap",
    "scripts/prepare-outbox-publications.sh",
    "scripts/deploy-connectors.sh",
    "scripts/check-connectors-health.sh",
    "scripts/run-cdc-bootstrap.sh",
)

ALL_SERVICES_PATHS = (
    "scripts/dev.sh",
    "docker/Dockerfile.runtime",
)


def changed_paths(base, head):
    if not base or base == "0" * 40:
        return None
    result = subprocess.run(
        ["git", "diff", "--name-only", base, head],
        check=True,
        capture_output=True,
        text=True,
    )
    return [path.replace("\\", "/") for path in result.stdout.splitlines()]


def detect(paths):
    if paths is None:
        return list(SERVICES), True, True, True, True

    selected = set()
    deploy = False
    infra = False
    cdc_bootstrap = False
    alloy = False
    database_infra_changed = False
    config_prefix = "config-server/src/main/resources/configs/"

    for path in paths:
        if any(path == prefix.rstrip("/") or path.startswith(prefix) for prefix in INFRA_PATHS):
            infra = True
            deploy = True
            cdc_bootstrap = True
            if any(path == prefix.rstrip("/") or path.startswith(prefix) for prefix in DATABASE_INFRA_PATHS):
                database_infra_changed = True

        if any(path == prefix.rstrip("/") or path.startswith(prefix) for prefix in ALLOY_PATHS):
            alloy = True
            deploy = True

        if any(path == prefix.rstrip("/") or path.startswith(prefix) for prefix in CDC_PATHS):
            cdc_bootstrap = True
            deploy = True

        if any(path == prefix.rstrip("/") or path.startswith(prefix) for prefix in ALL_SERVICES_PATHS):
            selected.update(SERVICES)
            deploy = True
            continue

        if path.startswith(config_prefix):
            selected.update(SERVICES)
            deploy = True
            continue

        for service in SERVICES:
            if path == service or path.startswith(f"{service}/"):
                selected.add(service)

        if path.startswith("config-server/"):
            selected.add("config-server")

    if database_infra_changed:
        selected.update(CDC_PRODUCER_SERVICES)

    if selected:
        deploy = True

    ordered_services = [service for service in SERVICES if service in selected]

    return ordered_services, deploy, infra, cdc_bootstrap, alloy


if len(sys.argv) != 3:
    raise SystemExit("usage: detect-changed-services.py <base-sha> <head-sha>")

paths = changed_paths(sys.argv[1], sys.argv[2])
services, deploy_required, infra_changed, cdc_bootstrap_required, alloy_changed = detect(paths)
print(json.dumps(services))
print("true" if deploy_required else "false")
print("true" if infra_changed else "false")
print("true" if cdc_bootstrap_required else "false")
print("true" if alloy_changed else "false")
