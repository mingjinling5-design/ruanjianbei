#!/bin/sh
set -eu

for attempt in 1 2 3 4 5; do
  if mysqladmin ping -hmysql -uroot -p"${MYSQL_ROOT_PASSWORD}" --silent; then
    break
  fi
  if [ "$attempt" = "5" ]; then
    echo "mysql is not ready" >&2
    exit 1
  fi
  sleep 2
done

mysql -hmysql -uroot -p"${MYSQL_ROOT_PASSWORD}" <<SQL
CREATE DATABASE IF NOT EXISTS \`${MYSQL_DATABASE}\`
  DEFAULT CHARACTER SET utf8mb4
  DEFAULT COLLATE utf8mb4_0900_ai_ci;
CREATE USER IF NOT EXISTS '${MYSQL_USER}'@'%' IDENTIFIED WITH caching_sha2_password BY '${MYSQL_PASSWORD}';
ALTER USER '${MYSQL_USER}'@'%' IDENTIFIED WITH caching_sha2_password BY '${MYSQL_PASSWORD}';
GRANT ALL PRIVILEGES ON \`${MYSQL_DATABASE}\`.* TO '${MYSQL_USER}'@'%';
FLUSH PRIVILEGES;
SQL
