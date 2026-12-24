#!/bin/sh
# Starts a new version of the app, checks that it answers, and puts the previous version back when it
# doesn't. Jenkins runs it; it only needs Docker, so it can be tried on any computer.
#
# The previous container is stopped and kept as "<name>-previous" until the new one has answered.
# Flyway changes the database when the new version starts, and going back does NOT undo that: a
# migration has to be one that the version before it can live with.
set -eu

: "${CONTAINER_NAME:?}" "${IMAGE:?}" "${DOCKER_NETWORK:?}" "${EXPOSED_PORT:?}" "${UPLOADS_DIR:?}" "${ENV_FILE:?}"

PREVIOUS="${CONTAINER_NAME}-previous"
# Reads from the database, so it only answers when the app and its database both work
CHECK_URL="http://127.0.0.1:8080/api/v1/tags"
CHECK_SECONDS="${CHECK_SECONDS:-150}"

exists() {
    docker container inspect "$1" >/dev/null 2>&1
}

# Waits until the app in the container answers with a JSON list
answers() {
    deadline=$(($(date +%s) + CHECK_SECONDS))
    while [ "$(date +%s)" -lt "$deadline" ]; do
        case "$(docker exec "$CONTAINER_NAME" curl -fsS -m 5 "$CHECK_URL" 2>/dev/null)" in
            "["*) return 0 ;;
        esac
        # Docker starts a crashed app again and again: no need to wait for the full time then
        if [ "$(docker inspect -f '{{.RestartCount}}' "$CONTAINER_NAME")" -ge 3 ]; then
            echo "The app keeps crashing"
            return 1
        fi
        sleep 2
    done
    echo "No answer after ${CHECK_SECONDS} seconds"
    return 1
}

roll_back() {
    status=$?
    trap - EXIT
    trap '' INT TERM HUP
    set +e

    echo "✗ ${IMAGE} does not work"
    # An app that keeps crashing repeats itself: the first errors usually tell why
    echo "--- Its first errors:"
    docker logs "$CONTAINER_NAME" 2>&1 | grep -E 'Exception|ERROR|Caused by|^Message' | head -n 10
    echo "--- Its last lines:"
    docker logs --tail 50 "$CONTAINER_NAME" 2>&1

    if exists "$PREVIOUS"; then
        docker rm -f "$CONTAINER_NAME" >/dev/null 2>&1
        docker rename "$PREVIOUS" "$CONTAINER_NAME"
        docker start "$CONTAINER_NAME" >/dev/null
        # "latest" must not keep pointing at the broken version
        docker tag "$(docker inspect -f '{{.Image}}' "$CONTAINER_NAME")" "${IMAGE%:*}:latest"
        if answers; then
            echo "↩ The previous version is back and answers"
        else
            echo "‼ The previous version is back but does NOT answer: look at it now"
        fi
    elif [ "$replacing" = yes ]; then
        # Stopped, but not renamed yet
        docker start "$CONTAINER_NAME" >/dev/null
        echo "↩ The previous version was started again"
    else
        docker rm -f "$CONTAINER_NAME" >/dev/null 2>&1
        echo "There was no previous version to put back"
    fi

    [ "$status" -ne 0 ] || status=1
    exit "$status"
}

# Left behind when a deploy was cut off halfway, for example by a restart of the server. It is the last
# version that is known to work, so that is the one to go back to.
if exists "$PREVIOUS"; then
    echo "The last deploy was cut off: going back to the version before it first"
    docker rm -f "$CONTAINER_NAME" >/dev/null 2>&1 || true
    docker rename "$PREVIOUS" "$CONTAINER_NAME"
fi

replacing=no
trap roll_back EXIT
trap 'exit 130' INT
trap 'exit 143' TERM HUP

if exists "$CONTAINER_NAME"; then
    replacing=yes
    docker stop "$CONTAINER_NAME" >/dev/null
    docker rename "$CONTAINER_NAME" "$PREVIOUS"
fi

docker run -d \
    --env-file "$ENV_FILE" \
    --name "$CONTAINER_NAME" \
    --network "$DOCKER_NETWORK" \
    -p "127.0.0.1:${EXPOSED_PORT}:8080" \
    -v "${UPLOADS_DIR}:/uploads" \
    --restart unless-stopped \
    --memory="768m" \
    --memory-reservation="384m" \
    --cpus="0.5" \
    "$IMAGE"

answers

trap - EXIT INT TERM HUP
echo "✓ ${IMAGE} answers"
if exists "$PREVIOUS"; then
    docker rm "$PREVIOUS" >/dev/null
fi
