#!/usr/bin/env bash
# Runs the shared test suite against one or all images, the same way CI does.
#
#   tests/run.sh nodejs                  build images/nodejs and run every rule
#   tests/run.sh nodejs customHosts      only run one rule
#   tests/run.sh all                     every image, every rule
#   IMAGE_REF=repo/name:tag tests/run.sh nodejs       test an image that is already built
#
# Needs docker, curl and nc. k6 itself runs in a container.
set -uo pipefail

cd "$(dirname "$0")/.."

K6_IMAGE="${K6_IMAGE:-grafana/k6:latest}"
UNIT_USERS="${UNIT_USERS:-20}"
UNIT_DURATION="${UNIT_DURATION:-5s}"
START_TIMEOUT="${START_TIMEOUT:-60}"
PLATFORM="${PLATFORM:-}"

container=""
failures=0
log="$(mktemp)"

cleanup() {
    [ -n "$container" ] && docker rm -f "$container" >/dev/null 2>&1
    rm -f "$log"
}
trap cleanup EXIT

pass() { echo "  ok    $1"; }
fail() { echo "  FAIL  $1"; failures=$((failures + 1)); }

# Sends $1 as a printf format: write \r\n for CRLF and %% for a single %.
# Prints "<status> <location>", and nothing at all when the connection is dropped.
raw_request() {
    printf "$1" | timeout 5 nc "$ip" 7132 | tr -d '\r' \
        | awk 'NR==1 {s=$2} tolower($1)=="location:" {l=$2} END {if (s) print s, l}'
}

start() {
    local image_ref="$1" rule="$2" deadline
    container="$(docker run -d ${PLATFORM:+--platform="$PLATFORM"} -v "$PWD/tests/rules/$rule/config.yaml:/etc/redirect/config.yaml:ro" "$image_ref")" || return 1
    ip="$(docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' "$container")"
    deadline=$((SECONDS + START_TIMEOUT))
    until curl -s -o /dev/null --max-time 2 "http://$ip:7132/" && curl -s -o /dev/null --max-time 2 "http://$ip:7133/"; do
        if [ "$SECONDS" -ge "$deadline" ] || [ "$(docker inspect -f '{{.State.Running}}' "$container")" != "true" ]; then
            docker logs "$container" 2>&1 | tail -n 20
            return 1
        fi
        sleep 0.25
    done
}

k6() {
    local script="$1" users="$2" duration="$3"
    docker run --rm -i "$K6_IMAGE" run --quiet -u "$users" -d "$duration" -e IMAGE_IP="$ip" - < "$script" > "$log" 2>&1
}

# A broken request from a client must never take the server down.
robustness() {
    local answer fallback long_query
    # Every rule ends up with this one once enforceHttps has been applied
    fallback="301 https://blog.wyrihaximus.net/"
    answer="$(raw_request 'GET /x HTTP/1.0\r\n\r\n')"
    case "$answer" in "$fallback"|400*) pass "request without Host: $answer" ;; *) fail "request without Host got '${answer:-no answer}'" ;; esac
    answer="$(raw_request 'GET /x HTTP/1.1\r\nHost: a b\r\nConnection: close\r\n\r\n')"
    case "$answer" in "$fallback"|400*) pass "request with a broken Host: $answer" ;; *) fail "request with a broken Host got '${answer:-no answer}'" ;; esac
    # Browsers send | { } and a lone % in a query as they are, and those requests still have to be redirected
    answer="$(raw_request 'GET /x?q=a|b&p=50%%&f={x} HTTP/1.1\r\nHost: example.com\r\nConnection: close\r\n\r\n')"
    case "$answer" in 301*) pass "request with | { } and a lone %: ${answer%% *}" ;; *) fail "request with | { } and a lone % got '${answer:-no answer}'" ;; esac
    long_query="$(printf '%6000s' '' | tr ' ' a)"  # 6000 times the letter a
    answer="$(raw_request "GET /x?q=$long_query HTTP/1.1\r\nHost: example.com\r\nConnection: close\r\n\r\n")"
    case "$answer" in 301*) pass "request with a 6000 character URL: ${answer%% *}" ;; *) fail "request with a 6000 character URL got '${answer:0:40}'" ;; esac
    if curl -s -o /dev/null --max-time 5 "http://$ip:7132/"; then pass "still answers afterwards"; else fail "server is gone after a broken request"; fi
}

stops_on_sigterm() {
    local begin=$SECONDS
    docker stop -t 10 "$container" >/dev/null
    if [ $((SECONDS - begin)) -lt 9 ]; then pass "stops on SIGTERM"; else fail "ignored SIGTERM and had to be killed"; fi
}

test_image() {
    local image="$1" only="${2:-}" ref rule path
    ref="${IMAGE_REF:-redirect-test:$image}"
    if [ -z "${IMAGE_REF:-}" ]; then
        docker build -q ${PLATFORM:+--platform="$PLATFORM"} -t "$ref" "images/$image" >/dev/null || { fail "$image does not build"; return; }
    fi
    for path in tests/rules/*/; do
        rule="$(basename "$path")"
        [ -n "$only" ] && [ "$only" != "$rule" ] && continue
        echo "$image / $rule"
        if ! start "$ref" "$rule"; then
            fail "did not start"
        else
            for name in unit metrics; do
                if [ "$name" = unit ]; then k6 "$path$name.js" "$UNIT_USERS" "$UNIT_DURATION"; else k6 "$path$name.js" 1 2s; fi \
                    && pass "$name" || { fail "$name"; grep -E '✗|level=error' "$log" | sort -u | head -n 10; }
            done
            robustness
            stops_on_sigterm
        fi
        docker rm -f "$container" >/dev/null 2>&1; container=""
    done
}

[ $# -ge 1 ] || { sed -n '2,9p' "$0" | sed 's/^# \{0,1\}//'; exit 2; }

if [ "$1" = all ]; then
    for dir in images/*/; do test_image "$(basename "$dir")" "${2:-}"; done
else
    [ -n "${IMAGE_REF:-}" ] || [ -d "images/$1" ] || { echo "No such image: images/$1"; exit 2; }
    test_image "$1" "${2:-}"
fi

echo
if [ "$failures" -gt 0 ]; then echo "$failures check(s) failed"; exit 1; fi
echo "All checks passed"
