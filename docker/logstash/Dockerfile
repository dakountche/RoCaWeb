# Logstash 7.10.2-oss: the last Apache-2.0 licensed Logstash (7.11+ is
# SSPL/Elastic License, incompatible in spirit with RoCaWeb's GPLv3).
# Outputs to OpenSearch via the Apache-2.0 logstash-output-opensearch plugin.
FROM docker.elastic.co/logstash/logstash-oss:7.10.2

LABEL maintainer="Djibrilla AMADOU KOUNTCHE <djibrilla.amadoukountche@gmail.com>"

# translate/multiline/urldecode filters are bundled since 7.x; only the
# OpenSearch output plugin must be installed.
RUN /usr/share/logstash/bin/logstash-plugin install logstash-output-opensearch
