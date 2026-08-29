#!/usr/bin/env bash
#
# dev.sh — one-command local run for the job-search platform.
#
#   ./scripts/dev.sh up        bring up infra + all 8 services (+ web), wait until ready
#   ./scripts/dev.sh down      stop services + web + infra we started
#   ./scripts/dev.sh status    show what's up (ports, infra, ollama, model)
#   ./scripts/dev.sh logs      tail a service log, e.g. `logs analysis-agent` or `logs web`
#   ./scripts/dev.sh restart   down then up
#
# Tunables (env vars, all optional):
#   LLM_MODE=ollama|fake|anthropic|openai   default ollama  — which LLM adapter the agents use
#   OLLAMA_MODEL=llama3.1:8b                 the model to pull/use in ollama mode
#   DEMO=1                                   default 1 — point discovery at a tiny board + 1-min poll
#   DEMO_COMPANIES=warp                      Greenhouse slug(s) for demo mode (comma-separated)
#   START_WEB=1                              default 1 — also run the Vite dev server
#   SKIP_BUILD=0                             default 0 — set 1 to skip `mvn install`
#
# State (pids, logs, truststore) lives in .run/ (gitignored). Stopping is by-port so the
# forked Spring Boot JVMs are reliably killed even though Maven spawns them.

set -euo pipefail

# --- locate repo root (this script lives in scripts/) ---
SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="$(cd "$SCRIPT_DIR/.." && pwd)"
cd "$ROOT"

RUN_DIR="$ROOT/.run"
LOG_DIR="$RUN_DIR/logs"
TRUSTSTORE="$RUN_DIR/truststore.jks"
TRUSTSTORE_PASS="changeit"
mkdir -p "$LOG_DIR"

# --- config ---
LLM_MODE="${LLM_MODE:-ollama}"
OLLAMA_MODEL="${OLLAMA_MODEL:-llama3.1:8b}"
OLLAMA_URL="http://localhost:11434"
DEMO="${DEMO:-1}"
DEMO_COMPANIES="${DEMO_COMPANIES:-warp}"
START_WEB="${START_WEB:-1}"
SKIP_BUILD="${SKIP_BUILD:-0}"

# Infra services we manage via compose. We deliberately DO NOT start compose's `ollama`
# (we use host ollama — the container can't pull models through a corp TLS proxy) or `redis`
# (optional; discovery dedup is in-memory unless the `redis` Spring profile is used, and the
# port is often already taken by another project's redis).
INFRA_SERVICES=(zookeeper kafka kafka-ui postgres prometheus grafana)

# service name -> port
declare -a SERVICES=(
  discovery-agent:8081
  analysis-agent:8082
  resume-agent:8083
  tracker-service:8084
  recruiter-agent:8085
  networking-agent:8086
  market-intel-agent:8087
)
# Services whose LLM adapter is profile-swapped (they call the ChatClient).
LLM_SERVICES=" analysis-agent resume-agent recruiter-agent networking-agent market-intel-agent "

# --- pretty output ---
c_reset=$'\033[0m'; c_blue=$'\033[34m'; c_green=$'\033[32m'; c_yellow=$'\033[33m'; c_red=$'\033[31m'
info()  { printf "%s==>%s %s\n" "$c_blue"  "$c_reset" "$*"; }
ok()    { printf "%s ✓ %s %s\n" "$c_green" "$c_reset" "$*"; }
warn()  { printf "%s ! %s %s\n" "$c_yellow" "$c_reset" "$*"; }
err()   { printf "%s ✗ %s %s\n" "$c_red"   "$c_reset" "$*" >&2; }

port_up()  { lsof -nP -iTCP:"$1" -sTCP:LISTEN >/dev/null 2>&1; }
kill_port() { local pids; pids="$(lsof -ti tcp:"$1" 2>/dev/null || true)"; [ -n "$pids" ] && kill $pids 2>/dev/null || true; }

wait_port() { # port name timeout_s
  local port="$1" name="$2" timeout="${3:-90}" waited=0
  printf "    waiting for %s (:%s) " "$name" "$port"
  while ! port_up "$port"; do
    sleep 2; waited=$((waited+2)); printf "."
    if [ "$waited" -ge "$timeout" ]; then printf " timeout\n"; err "$name did not come up on :$port (see $LOG_DIR/$name.log)"; return 1; fi
  done
  printf " up\n"
}

# ------------------------------------------------------------------ truststore
# Corp networks (e.g. Netskope) MITM outbound TLS with their own root CA. macOS/curl trust it
# via the keychain, but the JVM has its own cacerts and rejects it (PKIX path building failed).
# Build an augmented truststore = JDK defaults + whatever cert chain the job-board host presents.
# Off-corp this just re-imports the real public chain (harmless). Only discovery makes outbound
# HTTPS, but we apply it to every JVM for simplicity.
build_truststore() {
  if [ -f "$TRUSTSTORE" ]; then return 0; fi
  local jh src
  jh="${JAVA_HOME:-$(/usr/libexec/java_home 2>/dev/null || true)}"
  src="$jh/lib/security/cacerts"
  if [ ! -f "$src" ]; then warn "no JDK cacerts found (JAVA_HOME=$jh) — skipping truststore; TLS may fail behind a corp proxy"; return 0; fi
  info "Building JVM truststore (JDK cacerts + job-board cert chain)"
  cp "$src" "$TRUSTSTORE"
  local chain="$RUN_DIR/board-chain.pem"
  if echo | openssl s_client -connect boards-api.greenhouse.io:443 -showcerts 2>/dev/null \
        | awk '/BEGIN CERT/,/END CERT/{print}' > "$chain" && [ -s "$chain" ]; then
    awk 'BEGIN{c=0} /BEGIN CERT/{c++; f="'"$RUN_DIR"'/_c"c".pem"} {print > f}' "$chain"
    local i=1
    for f in "$RUN_DIR"/_c*.pem; do
      keytool -importcert -noprompt -trustcacerts -keystore "$TRUSTSTORE" \
        -storepass "$TRUSTSTORE_PASS" -alias "boardca-$i" -file "$f" >/dev/null 2>&1 || true
      i=$((i+1))
    done
    rm -f "$RUN_DIR"/_c*.pem "$chain"
    ok "Truststore built ($TRUSTSTORE)"
  else
    warn "could not fetch board cert chain; using JDK cacerts as-is"
  fi
}

# ------------------------------------------------------------------ ollama
ensure_ollama() {
  [ "$LLM_MODE" = "ollama" ] || return 0
  command -v ollama >/dev/null 2>&1 || { err "LLM_MODE=ollama but 'ollama' is not installed (brew install ollama)"; exit 1; }
  if ! curl -s -m 3 "$OLLAMA_URL/api/tags" >/dev/null 2>&1; then
    info "Starting host ollama daemon"
    nohup ollama serve > "$LOG_DIR/ollama.log" 2>&1 &
    echo started > "$RUN_DIR/ollama.started"
    local w=0; until curl -s -m 3 "$OLLAMA_URL/api/tags" >/dev/null 2>&1; do sleep 1; w=$((w+1)); [ "$w" -ge 20 ] && { err "ollama did not start (see $LOG_DIR/ollama.log)"; exit 1; }; done
    ok "ollama up on :11434"
  else
    ok "ollama already running on :11434"
  fi
  if ollama list 2>/dev/null | grep -q "$(echo "$OLLAMA_MODEL" | cut -d: -f1)"; then
    ok "model $OLLAMA_MODEL present"
  else
    info "Pulling model $OLLAMA_MODEL (one-time, several GB) — this can take a while…"
    ollama pull "$OLLAMA_MODEL"
    ok "model $OLLAMA_MODEL pulled"
  fi
}

# ------------------------------------------------------------------ spring profile per service
spring_profile_arg() { # service -> jvm profile arg (empty if none)
  local svc="$1"
  case "$LLM_MODE" in
    fake)      echo "" ;;                                   # default profile = fake adapters
    ollama|anthropic|openai)
      if [[ "$LLM_SERVICES" == *" $svc "* ]]; then echo "-Dspring-boot.run.profiles=$LLM_MODE"; else echo ""; fi ;;
    *) err "unknown LLM_MODE=$LLM_MODE"; exit 1 ;;
  esac
}

# ================================================================== commands
cmd_up() {
  info "LLM_MODE=$LLM_MODE  DEMO=$DEMO  START_WEB=$START_WEB"

  # 1) infra
  info "Starting infra: ${INFRA_SERVICES[*]}"
  docker compose up -d "${INFRA_SERVICES[@]}"
  wait_port 5432 postgres 60
  wait_port 9092 kafka 90

  # 2) ollama + model (if applicable)
  ensure_ollama

  # 3) truststore (corp TLS)
  build_truststore
  local jvm_tls=""
  [ -f "$TRUSTSTORE" ] && jvm_tls="-Djavax.net.ssl.trustStore=$TRUSTSTORE -Djavax.net.ssl.trustStorePassword=$TRUSTSTORE_PASS"

  # 4) build
  if [ "$SKIP_BUILD" = "1" ]; then
    warn "SKIP_BUILD=1 — not rebuilding; using existing target/ + ~/.m2"
  else
    info "Building (mvn install -DskipTests)"
    mvn -q install -DskipTests
    ok "build complete"
  fi

  # 5) services
  for entry in "${SERVICES[@]}"; do
    local svc="${entry%%:*}" port="${entry##*:}"
    if port_up "$port"; then warn "$svc already running on :$port — skipping"; continue; fi
    local prof; prof="$(spring_profile_arg "$svc")"
    local jvm_args="$jvm_tls"

    # Demo mode: point discovery at a tiny board and poll every minute so a run happens promptly.
    if [ "$svc" = "discovery-agent" ] && [ "$DEMO" = "1" ]; then
      local companies_json
      companies_json="$(printf '"%s",' ${DEMO_COMPANIES//,/ } | sed 's/,$//')"
      export SPRING_APPLICATION_JSON="{\"discovery\":{\"poll-cron\":\"0 * * * * *\",\"greenhouse\":{\"companies\":[$companies_json]},\"lever\":{\"companies\":[]}}}"
      info "Starting $svc (:$port) [DEMO: companies=$DEMO_COMPANIES, poll=every 1m]"
    else
      unset SPRING_APPLICATION_JSON 2>/dev/null || true
      info "Starting $svc (:$port) ${prof:+[$LLM_MODE]}"
    fi

    nohup mvn -q -pl "$svc" spring-boot:run \
      ${prof} \
      ${jvm_args:+-Dspring-boot.run.jvmArguments="$jvm_args"} \
      > "$LOG_DIR/$svc.log" 2>&1 &
    echo $! > "$RUN_DIR/$svc.pid"
    unset SPRING_APPLICATION_JSON 2>/dev/null || true
  done

  for entry in "${SERVICES[@]}"; do
    wait_port "${entry##*:}" "${entry%%:*}" 120
  done

  # 6) web
  if [ "$START_WEB" = "1" ]; then
    if port_up 5173; then
      warn "web already running on :5173 — skipping"
    else
      info "Starting web (Vite dev server, :5173)"
      ( cd web && nohup npm run dev > "$LOG_DIR/web.log" 2>&1 & echo $! > "$RUN_DIR/web.pid" )
      wait_port 5173 web 60
    fi
  fi

  echo
  ok "Platform up."
  echo "   UI            http://localhost:5173"
  echo "   tracker gql   http://localhost:8084/graphiql"
  echo "   kafka-ui      http://localhost:8080"
  echo "   grafana       http://localhost:3000"
  echo "   prometheus    http://localhost:9090"
  echo "   logs:  ./scripts/dev.sh logs <service>   stop:  ./scripts/dev.sh down"
}

cmd_down() {
  info "Stopping web + services (by port)"
  kill_port 5173
  for entry in "${SERVICES[@]}"; do kill_port "${entry##*:}"; done
  # also kill any stray forked spring-boot JVMs from this repo
  pkill -f "spring-boot:run" 2>/dev/null || true
  rm -f "$RUN_DIR"/*.pid 2>/dev/null || true
  ok "services stopped"

  if [ -f "$RUN_DIR/ollama.started" ]; then
    info "Stopping ollama daemon (we started it)"
    pkill -f "ollama serve" 2>/dev/null || true
    rm -f "$RUN_DIR/ollama.started"
  else
    warn "leaving ollama running (not started by us)"
  fi

  info "Stopping infra containers"
  docker compose stop "${INFRA_SERVICES[@]}" >/dev/null 2>&1 || true
  ok "infra stopped (data volumes preserved; 'docker compose down -v' to wipe)"
}

cmd_status() {
  info "Infra containers"
  docker compose ps --format "   {{.Service}}: {{.Status}}" 2>/dev/null || true
  echo
  info "Services"
  for entry in "${SERVICES[@]}"; do
    local svc="${entry%%:*}" port="${entry##*:}"
    if port_up "$port"; then ok "$svc  :$port"; else warn "$svc  :$port  down"; fi
  done
  if port_up 5173; then ok "web  :5173"; else warn "web  :5173  down"; fi
  echo
  info "Ollama"
  if curl -s -m 3 "$OLLAMA_URL/api/tags" >/dev/null 2>&1; then
    ok "daemon up ($OLLAMA_URL)"
    ollama list 2>/dev/null | sed 's/^/   /'
  else
    warn "daemon not running"
  fi
}

cmd_logs() {
  local name="${1:-}"
  [ -z "$name" ] && { err "usage: dev.sh logs <service|web|ollama>"; exit 1; }
  local f="$LOG_DIR/$name.log"
  [ -f "$f" ] || { err "no log at $f"; exit 1; }
  info "tailing $f (Ctrl-C to stop)"
  tail -f "$f"
}

case "${1:-}" in
  up)      cmd_up ;;
  down)    cmd_down ;;
  restart) cmd_down; echo; cmd_up ;;
  status)  cmd_status ;;
  logs)    shift; cmd_logs "$@" ;;
  *) echo "usage: $0 {up|down|restart|status|logs <name>}"; exit 1 ;;
esac
