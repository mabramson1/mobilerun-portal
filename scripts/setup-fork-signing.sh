#!/usr/bin/env bash
# One-time setup: create this fork's APK signing key on YOUR computer and store
# it as GitHub Actions secrets, so every build is signed with the same key and
# installs over the previous one.
#
# The key and its password never leave your computer except to GitHub, over
# the GitHub CLI. Nothing is printed to the screen.
#
# Needs: keytool (any JDK), openssl, and the GitHub CLI (`gh`) logged in to the
# account that owns the fork (`gh auth login`).
#
# Usage: scripts/setup-fork-signing.sh [owner/repo]
#        (defaults to mabramson1/mobilerun-portal)
#
# KEEP A BACKUP of the folder it creates (for example in your password manager).
# If the key is lost, the next build can't update the installed app: you would
# have to uninstall it (losing its settings) and start with a new key.

set -euo pipefail

REPO="${1:-mabramson1/mobilerun-portal}"
DIR="${HOME}/mobilerun-portal-signing"
KEYSTORE="${DIR}/mobilerun-fork.p12"
ALIAS="mobilerun-fork"

for cmd in keytool openssl gh base64; do
  command -v "$cmd" >/dev/null 2>&1 || { echo "Missing required command: $cmd" >&2; exit 1; }
done
gh auth status >/dev/null 2>&1 || { echo "Run 'gh auth login' first." >&2; exit 1; }

if [[ -e "${KEYSTORE}" ]]; then
  echo "${KEYSTORE} already exists. Re-uploading the existing key."
  [[ -f "${DIR}/password.txt" ]] || { echo "Missing ${DIR}/password.txt" >&2; exit 1; }
  PASSWORD="$(cat "${DIR}/password.txt")"
else
  umask 077
  mkdir -p "${DIR}"
  PASSWORD="$(openssl rand -base64 33 | tr -d '/+=\n' | cut -c1-32)"
  printf '%s' "${PASSWORD}" > "${DIR}/password.txt"
  keytool -genkeypair -noprompt \
    -keystore "${KEYSTORE}" -storetype PKCS12 \
    -storepass "${PASSWORD}" -keypass "${PASSWORD}" \
    -alias "${ALIAS}" -keyalg RSA -keysize 4096 -validity 10000 \
    -dname "CN=Mobilerun Portal fork, O=${REPO%%/*}" >/dev/null
  echo "Created ${KEYSTORE} (password in ${DIR}/password.txt)."
fi

# PKCS12 uses one password for the store and the key.
base64 < "${KEYSTORE}" | tr -d '\n' | gh secret set DROIDRUN_KEYSTORE_BASE64 -R "${REPO}"
printf '%s' "${PASSWORD}" | gh secret set DROIDRUN_KEYSTORE_PASSWORD -R "${REPO}"
printf '%s' "${PASSWORD}" | gh secret set DROIDRUN_KEYSTORE_KEY_PASSWORD -R "${REPO}"
printf '%s' "${ALIAS}"    | gh secret set DROIDRUN_KEYSTORE_KEY_ALIAS -R "${REPO}"

echo "Saved 4 signing secrets to ${REPO}."
echo "Back up ${DIR} somewhere safe, then push to main or a review/** branch to get a signed build."
