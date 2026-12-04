#!/bin/sh
. /scripts/redis/lib.sh

FEED_FROM="${FEED_FROM:-95000}"
FEED_TO="${FEED_TO:-110000}"

seq "$FEED_FROM" "$FEED_TO" | sed 's/^/feed:content:v1:/' | delete_keys
seq 1 50001 | sed 's/^/feed:author:v1:/' | delete_keys
