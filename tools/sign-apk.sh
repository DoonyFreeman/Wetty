#!/usr/bin/env bash
# Sign exactly one universal Wetty APK into a new directory.
set -euo pipefail
umask 077
: "${ANDROID_HOME:?}" "${WETTY_KEYSTORE_BASE64:?}" "${WETTY_PASSWORD:?}" "${WETTY_CERT_SHA256:?}"
apk=${1:?unsigned APK required}
out=${2:?new output directory required}
tools="$ANDROID_HOME/build-tools/36.0.0"
tmp=$(mktemp -d)
trap 'rm -f "$tmp"/{signing.p12,signed.apk,signed.apk.idsig,cert,manifest}; rmdir "$tmp"' EXIT

printf '%s' "$WETTY_KEYSTORE_BASE64" | openssl base64 -d -A > "$tmp/signing.p12"
unset WETTY_KEYSTORE_BASE64
"$tools/apksigner" sign --ks "$tmp/signing.p12" --ks-key-alias wetty \
    --ks-pass env:WETTY_PASSWORD --key-pass env:WETTY_PASSWORD \
    --out "$tmp/signed.apk" "$apk"
unset WETTY_PASSWORD
rm "$tmp/signing.p12"
"$tools/apksigner" verify --verbose --print-certs "$tmp/signed.apk" > "$tmp/cert"
cert=$(sed -n 's/^Signer #[0-9]* certificate SHA-256 digest: //p' "$tmp/cert")
if [[ ! $cert =~ ^[0-9a-f]{64}$ || $cert != "$WETTY_CERT_SHA256" ]]; then
    echo 'Unexpected signing certificate' >&2
    exit 1
fi
"$tools/zipalign" -c -P 16 4 "$tmp/signed.apk"
"$tools/aapt" dump badging "$tmp/signed.apk" > "$tmp/manifest"
pattern="^package: name='app[.]wetty' versionCode='([1-9][0-9]*)' versionName='([0-9]+[.][0-9]+[.][0-9]+)' "
if [[ ! $(head -1 "$tmp/manifest") =~ $pattern ]] ||
   grep -Eq "^application-debuggable|^package: .* split=" "$tmp/manifest"; then
    echo 'Expected a non-debuggable universal app.wetty APK with version X.Y.Z' >&2
    exit 1
fi
file="Wetty-${BASH_REMATCH[1]}.apk"
echo "v${BASH_REMATCH[2]} $file certificate SHA-256 $cert"
mkdir "$out"
mv "$tmp/signed.apk" "$out/$file"
(cd "$out" && shasum -a 256 "$file" > "$file.sha256")
