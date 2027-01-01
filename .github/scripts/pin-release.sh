#!/usr/bin/env bash
set -euo pipefail
name=${KIBORD_RELEASE_TAG#v}
git fetch --no-tags origin refs/heads/main
tip=$(git rev-parse FETCH_HEAD)
if [[ "$tip" != "$(git rev-parse HEAD)" ]]; then
  # Only an exact replay of the release commit plus its version pin is safe.
  if [[ "$(git show "$tip:gradle/release.txt")" == "$name" ]] &&
     git diff --quiet "$tip" HEAD -- . ':(exclude)gradle/release.txt'; then
    git switch --detach "$tip"
    exit 0
  fi
  echo '::error::main differs from the tested tag. Refusing to relabel an unrelated web build.'
  exit 1
fi
printf '%s\n' "$name" > gradle/release.txt
if ! git diff --quiet -- gradle/release.txt; then
  git -c user.name='github-actions[bot]' -c user.email='41898282+github-actions[bot]@users.noreply.github.com' \
    commit -m "ci: pin shared release $name for source builds" -- gradle/release.txt
  git push origin HEAD:refs/heads/main
fi
