#!/usr/bin/env bash
set -euo pipefail
name=${KIBORD_RELEASE_TAG#v}
props=server/build/resources/main/kibord-release.properties
grep -Fx "name=$name" "$props"
code=$(sed -n 's/^code=//p' "$props")
[[ "$code" =~ ^[0-9]+$ ]]
grep -Fq "const webRelease='$name', androidCode='$code'," server/build/resources/main/web/app.js
badging=$("$1" dump badging "$2")
package=${badging%%$'\n'*}
[[ "$package" == *"versionCode='$code'"* && "$package" == *"versionName='$name'"* ]] || {
  echo "::error::APK differs from web release $name ($code)"
  exit 1
}
echo "Verified Android and web $name ($code)"
