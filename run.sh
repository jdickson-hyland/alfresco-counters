#!/bin/sh

export COMPOSE_FILE_PATH="${PWD}/target/classes/docker/docker-compose.yml"

# Build via dmvn by default so the local Maven repo lives in a Docker volume,
# never on the host filesystem. Set DOCKER_MVN=false to use a host mvn instead.
if [ "${DOCKER_MVN}" = "false" ]; then
  if [ -z "${M2_HOME}" ]; then
    export MVN_EXEC="mvn"
  else
    export MVN_EXEC="${M2_HOME}/bin/mvn"
  fi
else
  # Prefer a global `dmvn` on PATH; fall back to one in the project root.
  export MVN_EXEC="$(command -v dmvn || echo "${PWD}/dmvn")"
fi

start() {
    docker volume create counters-service-acs-volume
    docker volume create counters-service-db-volume
    docker volume create counters-service-ass-volume
    docker compose -f "$COMPOSE_FILE_PATH" up --build -d
}

start_share() {
    docker compose -f "$COMPOSE_FILE_PATH" up --build -d counters-service-share
}

start_acs() {
    docker compose -f "$COMPOSE_FILE_PATH" up --build -d counters-service-acs
}

down() {
    if [ -f "$COMPOSE_FILE_PATH" ]; then
        docker compose -f "$COMPOSE_FILE_PATH" down
    fi
}

purge() {
    docker volume rm -f counters-service-acs-volume
    docker volume rm -f counters-service-db-volume
    docker volume rm -f counters-service-ass-volume
}

build() {
    $MVN_EXEC clean package
}

build_share() {
    docker compose -f "$COMPOSE_FILE_PATH" kill counters-service-share
    yes | docker compose -f "$COMPOSE_FILE_PATH" rm -f counters-service-share
    $MVN_EXEC clean package -pl counters-service-share,counters-service-share-docker
}

build_acs() {
    docker compose -f "$COMPOSE_FILE_PATH" kill counters-service-acs
    yes | docker compose -f "$COMPOSE_FILE_PATH" rm -f counters-service-acs
    $MVN_EXEC clean package -pl counters-service-integration-tests,counters-service-platform,counters-service-platform-docker
}

tail() {
    docker compose -f "$COMPOSE_FILE_PATH" logs -f
}

tail_all() {
    docker compose -f "$COMPOSE_FILE_PATH" logs --tail="all"
}

prepare_test() {
    $MVN_EXEC verify -DskipTests=true -pl counters-service-platform,counters-service-integration-tests,counters-service-platform-docker
}

test() {
    $MVN_EXEC verify -pl counters-service-platform,counters-service-integration-tests
}

case "$1" in
  build_start)
    down
    build
    start
    tail
    ;;
  build_start_it_supported)
    down
    build
    prepare_test
    start
    tail
    ;;
  start)
    start
    tail
    ;;
  stop)
    down
    ;;
  purge)
    down
    purge
    ;;
  tail)
    tail
    ;;
  reload_share)
    build_share
    start_share
    tail
    ;;
  reload_acs)
    build_acs
    start_acs
    tail
    ;;
  build_test)
    down
    build
    prepare_test
    start
    test
    tail_all
    down
    ;;
  test)
    test
    ;;
  *)
    echo "Usage: $0 {build_start|build_start_it_supported|start|stop|purge|tail|reload_share|reload_acs|build_test|test}"
esac