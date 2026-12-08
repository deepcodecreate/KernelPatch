#!/usr/bin/env bash
set -euo pipefail

{
  echo "version=${BASE_VERSION}"
  echo "displayVersion=${DISPLAY_VERSION}"
  echo "abiList=${ABIS}"
} > config.prop

if [[ "${VARIANT}" != "release" ]]; then
  exit 0
fi

if [[ -z "${KEYSTORE_BASE64:-}" ]]; then
  if [[ "${PUBLISH:-false}" == "true" ]]; then
    echo "::error::Signing secrets are missing: KEYSTORE_BASE64, KEYSTORE_PASSWORD, KEY_ALIAS, KEY_PASSWORD"
    exit 1
  fi
  echo "::warning::Signing secrets are not available, the release build will use the debug key"
  exit 0
fi

for name in KEYSTORE_PASSWORD KEY_ALIAS KEY_PASSWORD; do
  if [[ -z "${!name:-}" ]]; then
    echo "::error::Secret ${name} is empty"
    exit 1
  fi
done

printf '%s' "${KEYSTORE_BASE64}" | base64 -d > release.jks

{
  echo "keyStore=release.jks"
  echo "keyStorePass=${KEYSTORE_PASSWORD}"
  echo "keyAlias=${KEY_ALIAS}"
  echo "keyPass=${KEY_PASSWORD}"
} >> config.prop
