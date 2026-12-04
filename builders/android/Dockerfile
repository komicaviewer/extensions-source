ARG BASE_IMAGE
FROM ${BASE_IMAGE}

ARG BASE_IMAGE
ARG ANDROID_COMMANDLINE_TOOLS_VERSION
ARG ANDROID_COMMANDLINE_TOOLS_SHA256
ENV ANDROID_HOME=/opt/android-sdk \
    ANDROID_SDK_ROOT=/opt/android-sdk \
    PATH=/opt/android-sdk/cmdline-tools/latest/bin:/opt/android-sdk/platform-tools:${PATH}

RUN printf '%s' "${BASE_IMAGE}" | grep -Eq '@sha256:[0-9a-f]{64}$' \
    && printf '%s' "${ANDROID_COMMANDLINE_TOOLS_VERSION}" | grep -Eq '^[0-9]+$' \
    && printf '%s' "${ANDROID_COMMANDLINE_TOOLS_SHA256}" | grep -Eq '^[0-9a-f]{64}$' \
    && apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl git python3 unzip \
    && mkdir -p /opt/android-sdk/cmdline-tools \
    && curl --fail --location --silent --show-error \
      "https://dl.google.com/android/repository/commandlinetools-linux-${ANDROID_COMMANDLINE_TOOLS_VERSION}_latest.zip" \
      --output /tmp/android-tools.zip \
    && echo "${ANDROID_COMMANDLINE_TOOLS_SHA256}  /tmp/android-tools.zip" | sha256sum -c - \
    && unzip -q /tmp/android-tools.zip -d /tmp/android-tools \
    && mv /tmp/android-tools/cmdline-tools /opt/android-sdk/cmdline-tools/latest \
    && yes | sdkmanager --licenses >/dev/null \
    && sdkmanager "platform-tools" "platforms;android-35" "build-tools;34.0.0" "build-tools;35.0.0" \
    && python3 -c 'import sys; assert sys.version_info >= (3, 10)' \
    && rm -rf /var/lib/apt/lists/* /tmp/android-tools*
