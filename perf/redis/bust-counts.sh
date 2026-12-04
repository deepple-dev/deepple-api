#!/bin/sh
. /scripts/redis/lib.sh

for feed_id in 1 2 3; do
  echo "feed:like-count:v1:${feed_id}"
  echo "feed:comment-count:v1:${feed_id}"
done | delete_keys
