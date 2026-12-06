#!/bin/bash
# RoCaWeb agent entrypoint (roadmap Phase 4a).
# - applies SEC_RULE_ENGINE (DetectionOnly for demos, On for production)
# - prepares runtime directories and drops privileges to www-data
set -euo pipefail

: "${SEC_RULE_ENGINE:=DetectionOnly}"
case "${SEC_RULE_ENGINE}" in
  On|Off|DetectionOnly) ;;
  *) echo "ERROR: SEC_RULE_ENGINE must be On, Off or DetectionOnly" >&2; exit 1 ;;
esac

sed -i "s/^SecRuleEngine .*/SecRuleEngine ${SEC_RULE_ENGINE}/" /etc/modsecurity/modsecurity.conf
echo "RoCaWeb agent: SecRuleEngine=${SEC_RULE_ENGINE}"

mkdir -p /var/run/apache2 /var/lock/apache2 /var/log/apache2
chown -R www-data:www-data /var/run/apache2 /var/lock/apache2 /var/log/apache2

# Run the Apache master (and therefore all workers) as www-data.
exec setpriv --reuid=www-data --regid=www-data --init-groups apache2ctl -DFOREGROUND
