#!/bin/sh
set -eu

# crond lance ses tâches sans l'environnement du conteneur : on le fige pour backup.sh.
export -p | grep -E ' (PG|RESTIC_|AWS_|TZ)' > /etc/backup.env
chmod 600 /etc/backup.env

exec crond -f -l 8
