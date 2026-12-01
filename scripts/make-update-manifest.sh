#!/usr/bin/env bash
set -euo pipefail

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
release_folder="${1:-.}"
signing_key="$HOME/keystores/Emberr/emberr-update-signing.pem"
public_key_file="$repo_root/shared/src/desktopMain/kotlin/com/emberr/domain/update/UpdateManifestSignature.kt"
release_files=(Emberr-x86_64.AppImage emberr-x86_64.tar.gz Emberr-Setup-x86_64.exe Emberr-android.apk)

fail() {
  echo "Error: $1" >&2
  exit 1
}

for tool in jq openssl sha256sum; do
  command -v "$tool" > /dev/null || fail "$tool is not installed"
done

version=$(sed -n 's/^appVersion = "\(.*\)"$/\1/p' "$repo_root/gradle/libs.versions.toml")
[[ -n "$version" ]] || fail "could not read appVersion from gradle/libs.versions.toml"

[[ -d "$release_folder" ]] || fail "folder $release_folder does not exist"
cd "$release_folder"

for file in "${release_files[@]}"; do
  [[ -f "$file" ]] || fail "$file is missing in $(pwd)"
done

[[ -f "$signing_key" ]] || fail "signing key not found at $signing_key"
public_key=$(openssl pkey -in "$signing_key" -pubout -outform DER | base64 -w0)
grep -qF "\"$public_key\"" "$public_key_file" || fail "the signing key does not match UPDATE_SIGNING_PUBLIC_KEY_BASE64 in UpdateManifestSignature.kt"

download_base="https://downloads.emberr.app/v$version"

jq -n \
  --arg version "$version" \
  --arg appImageUrl "$download_base/Emberr-x86_64.AppImage" \
  --arg appImageSha256 "$(sha256sum Emberr-x86_64.AppImage | cut -d' ' -f1)" \
  --argjson appImageSizeBytes "$(stat -c %s Emberr-x86_64.AppImage)" \
  --arg tarballUrl "$download_base/emberr-x86_64.tar.gz" \
  --arg tarballSha256 "$(sha256sum emberr-x86_64.tar.gz | cut -d' ' -f1)" \
  --argjson tarballSizeBytes "$(stat -c %s emberr-x86_64.tar.gz)" \
  --arg windowsInstallerUrl "$download_base/Emberr-Setup-x86_64.exe" \
  --arg windowsInstallerSha256 "$(sha256sum Emberr-Setup-x86_64.exe | cut -d' ' -f1)" \
  --argjson windowsInstallerSizeBytes "$(stat -c %s Emberr-Setup-x86_64.exe)" \
  --arg androidApkUrl "$download_base/Emberr-android.apk" \
  --arg androidApkSha256 "$(sha256sum Emberr-android.apk | cut -d' ' -f1)" \
  --argjson androidApkSizeBytes "$(stat -c %s Emberr-android.apk)" \
  '{
    version: $version,
    appImage: {url: $appImageUrl, sha256: $appImageSha256, sizeBytes: $appImageSizeBytes},
    tarball: {url: $tarballUrl, sha256: $tarballSha256, sizeBytes: $tarballSizeBytes},
    windowsInstaller: {url: $windowsInstallerUrl, sha256: $windowsInstallerSha256, sizeBytes: $windowsInstallerSizeBytes},
    androidApk: {url: $androidApkUrl, sha256: $androidApkSha256, sizeBytes: $androidApkSizeBytes}
  }' > latest.json

openssl pkeyutl -sign -rawin -inkey "$signing_key" -in latest.json -out latest.json.sig
openssl pkeyutl -verify -rawin -inkey "$signing_key" -in latest.json -sigfile latest.json.sig > /dev/null \
  || fail "the new signature did not verify"

cat latest.json
echo
echo "Made latest.json and latest.json.sig for version $version in $(pwd)"
echo "Upload these 6 files to both v$version/ and latest/ on R2, then purge the cache for latest/*:"
printf '  %s\n' "${release_files[@]}" latest.json latest.json.sig
