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
    "debezium/",
    "monitoring/alloy/",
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
        return list(SERVICES), True, True

    selected = set()
    deploy = False
    infra = False
    config_prefix = "config-server/src/main/resources/configs/"

    for path in paths:
        if any(path == prefix.rstrip("/") or path.startswith(prefix) for prefix in INFRA_PATHS):
            infra = True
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

    if selected:
        deploy = True

    return [service for service in SERVICES if service in selected], deploy, infra


if len(sys.argv) != 3:
    raise SystemExit("usage: detect-changed-services.py <base-sha> <head-sha>")

paths = changed_paths(sys.argv[1], sys.argv[2])
services, deploy_required, infra_changed = detect(paths)
print(json.dumps(services))
print("true" if deploy_required else "false")
print("true" if infra_changed else "false")
