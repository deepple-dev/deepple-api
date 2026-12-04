#!/bin/sh
. /scripts/redis/lib.sh

for grade in DIAMOND GOLD SILVER; do
  for gender in MALE FEMALE; do
    echo "feed:home:v3:{${grade}:${gender}}"
  done
done | delete_keys
