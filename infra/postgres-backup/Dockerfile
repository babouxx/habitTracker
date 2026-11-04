FROM alpine:3.22
RUN apk add --no-cache postgresql17-client restic tzdata
COPY backup.sh entrypoint.sh /usr/local/bin/
COPY crontab /etc/crontabs/root
RUN chmod +x /usr/local/bin/backup.sh /usr/local/bin/entrypoint.sh
ENTRYPOINT ["entrypoint.sh"]
