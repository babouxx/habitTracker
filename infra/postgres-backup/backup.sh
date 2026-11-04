#!/bin/sh
set -eu
set -o pipefail

if [ -f /etc/backup.env ]; then
    . /etc/backup.env
fi

restic cat config > /dev/null 2>&1 || restic init

pg_dump -Fc | restic backup --stdin --stdin-filename habittracker.dump --tag nightly
restic forget --tag nightly --keep-daily 7 --keep-weekly 4 --keep-monthly 6 --prune
