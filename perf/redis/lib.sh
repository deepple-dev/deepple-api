#!/bin/sh
set -eu

redis() {
  valkey-cli -c --tls --cacert /scripts/ca.crt -h "$REDIS_HOST" -p 6379 "$@"
}

delete_keys() {
  redis PING > /dev/null
  echo "$(date -u +%H:%M:%S) start"
  sed 's/^/DEL /' | redis | awk '
    $1 == "0" || $1 == "1" { deleted += $1; next }
    { errors++; if (errors <= 5) print "error: " $0 }
    END { print "deleted " deleted + 0 " keys, errors " errors + 0; exit (errors > 0) }'
  echo "$(date -u +%H:%M:%S) end"
}
