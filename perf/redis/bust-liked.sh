#!/bin/sh
. /scripts/redis/lib.sh

seq 1 10 | sed 's/^/feed:liked:v1:/' | delete_keys
