#!/bin/bash
# One-time setup, run as root on the server: lets GitHub deploy releases, and nothing else.
#
# Usage: setup-server.sh "<public key>"     with the entire deploy folder available
set -euo pipefail

public_key=${1:?Usage: setup-server.sh \"<public key>\"}
user=mecha-deploy
script=/usr/local/sbin/deploy-mecha-mises

python3 -c 'import sqlite3'
install --mode=755 --owner=root --group=root "$(dirname "$0")/backup/mecha-backup" /usr/local/sbin/mecha-backup
install --mode=755 --owner=root --group=root "$(dirname "$0")/deploy-mecha-mises" "$script"

# A login without a password. It owns nothing, and the key below can only start the deploy script.
id "$user" > /dev/null 2>&1 || useradd --system --create-home --shell /bin/sh "$user"
install --directory --mode=755 --owner=root --group=root "/home/$user/.ssh"
echo "restrict,command=\"sudo $script \\\"\$SSH_ORIGINAL_COMMAND\\\"\" $public_key" > "/home/$user/.ssh/authorized_keys"
chmod 644 "/home/$user/.ssh/authorized_keys"

# Docker needs root. This permits exactly one command, which accepts only a version number.
echo "$user ALL=(root) NOPASSWD: $script" > /etc/sudoers.d/mecha-deploy.new
chmod 440 /etc/sudoers.d/mecha-deploy.new
visudo --check --quiet --file=/etc/sudoers.d/mecha-deploy.new
mv /etc/sudoers.d/mecha-deploy.new /etc/sudoers.d/mecha-deploy
echo "Ready"
