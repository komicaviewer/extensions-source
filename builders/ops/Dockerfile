ARG BASE_IMAGE
FROM ${BASE_IMAGE}

ARG BASE_IMAGE
ARG GH_VERSION
ARG GH_SHA256

RUN printf '%s' "${BASE_IMAGE}" | grep -Eq '@sha256:[0-9a-f]{64}$' \
    && printf '%s' "${GH_VERSION}" | grep -Eq '^[0-9]+\.[0-9]+\.[0-9]+$' \
    && printf '%s' "${GH_SHA256}" | grep -Eq '^[0-9a-f]{64}$' \
    && apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl git jq openssl python3 unzip \
    && curl --fail --location --silent --show-error \
      "https://github.com/cli/cli/releases/download/v${GH_VERSION}/gh_${GH_VERSION}_linux_amd64.tar.gz" \
      --output /tmp/gh.tar.gz \
    && echo "${GH_SHA256}  /tmp/gh.tar.gz" | sha256sum -c - \
    && tar -xzf /tmp/gh.tar.gz -C /tmp \
    && install "/tmp/gh_${GH_VERSION}_linux_amd64/bin/gh" /usr/local/bin/gh \
    && python3 -c 'import sys; assert sys.version_info >= (3, 11)' \
    && command -v gcloud \
    && rm -rf /var/lib/apt/lists/* /tmp/gh*
