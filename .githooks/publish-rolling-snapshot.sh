#!/usr/bin/env bash
# Publishes the Android- and iOS-facing coordinates to build/repository/local as the rolling
# `1.2.0-SNAPSHOT`, overwriting the previous one, so apps on this machine that depend on that
# coordinate build against the latest commit without anyone bumping a version.
#
# The post-commit / post-merge / post-rewrite hooks next to this file call it with --background once
# the hooks path is enabled:
#
#   git config core.hooksPath .githooks
#
# Run it by hand to publish in the foreground; --force republishes even when no library path changed.
# Gradle builds the working tree, so uncommitted edits to library sources are published too. Full
# publishes wipe build/repository/local first, whereas incremental module-only changes refresh
# only the changed modules via `-PquickModules`.
# Log of background runs: build/rolling-snapshot.log.
set -euo pipefail

# A hook runs with GIT_DIR / GIT_INDEX_FILE pointing at whatever git was doing; none of that may leak
# into the Gradle build or the detached child.
unset GIT_DIR GIT_INDEX_FILE GIT_WORK_TREE GIT_PREFIX

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
LOCK="${ROOT}/build/rolling-snapshot.lock"
PENDING="${ROOT}/build/rolling-snapshot.pending"
# Kept outside build/repository/local: every local publish wipes that directory first.
STAMP="${ROOT}/build/rolling-snapshot.commit"

# Same set as publish-local in the consumer apps: the KMP root coordinate plus its Android and iOS variants.
MODULES=(coui-core coui-ui coui-preference coui-icons coui-blur coui-squircle coui-navigation3-ui coui-nav coui-shader)
# Mirrors the path filter of .github/workflows/publish.yml.
LIBRARY_PATHS=("${MODULES[@]}" build-plugins gradle settings.gradle.kts build.gradle.kts gradle.properties)

mkdir -p "${ROOT}/build"

if [[ "${1:-}" == "--background" ]]; then
  # Fully detached: git must not wait on our stdout, and closing the terminal must not kill the build.
  nohup "${BASH_SOURCE[0]}" </dev/null >>"${ROOT}/build/rolling-snapshot.log" 2>&1 &
  exit 0
fi

FORCE=0
[[ "${1:-}" == "--force" ]] && FORCE=1

has_all_local_modules() {
  local repo_group="${ROOT}/build/repository/local/io/github/costben/coui17"
  local module
  for module in "${MODULES[@]}"; do
    [[ -d "${repo_group}/${module}/1.2.0-SNAPSHOT" ]] || return 1
  done
  return 0
}

publish_once() {
  local head last=""
  head="$(git -C "${ROOT}" rev-parse HEAD)"
  if [[ -f "${STAMP}" ]]; then
    local candidate
    candidate="$(cat "${STAMP}")"
    if git -C "${ROOT}" cat-file -e "${candidate}^{commit}" 2>/dev/null; then
      last="${candidate}"
    fi
  fi

  if [[ "${FORCE}" == "0" && -n "${last}" ]] \
    && git -C "${ROOT}" diff --quiet "${last}" "${head}" -- "${LIBRARY_PATHS[@]}"; then
    echo "== $(date '+%F %T') ${head:0:8}: no library change since ${last:0:8}, skipped"
    return
  fi

  local gradle_args=(-ProllingSnapshot --console=plain --quiet)
  if [[ "${FORCE}" == "0" && -n "${last}" ]] && has_all_local_modules; then
    local changed_files full_rebuild=0
    local -a quick_modules=()
    changed_files="$(git -C "${ROOT}" diff --name-only "${last}" "${head}")"
    if [[ -n "${changed_files}" ]]; then
      while IFS= read -r path; do
        [[ -z "${path}" ]] && continue
        case "${path}" in
          coui-core/*|build-plugins/*|gradle/*|settings.gradle.kts|build.gradle.kts|gradle.properties)
            full_rebuild=1
            break
            ;;
          coui-*/*)
            local mod="${path%%/*}"
            local is_published=0 m
            for m in "${MODULES[@]}"; do
              if [[ "${m}" == "${mod}" ]]; then
                is_published=1
                break
              fi
            done
            if [[ "${is_published}" == "1" ]]; then
              local seen=0 q
              for q in "${quick_modules[@]+"${quick_modules[@]}"}"; do
                if [[ "${q}" == "${mod}" ]]; then
                  seen=1
                  break
                fi
              done
              if [[ "${seen}" == "0" ]]; then
                quick_modules+=("${mod}")
              fi
            fi
            ;;
        esac
      done <<< "${changed_files}"
    else
      full_rebuild=1
    fi

    if [[ "${full_rebuild}" == "0" && "${#quick_modules[@]}" -gt 0 && "${#quick_modules[@]}" -lt "${#MODULES[@]}" ]]; then
      local joined
      joined="$(IFS=,; echo "${quick_modules[*]}")"
      gradle_args+=("-PquickModules=${joined}")
    fi
  fi

  local winbuild_bin="${HOME}/.local/bin/winbuild"
  if [[ -n "${WINBUILD_HOST:-}" && -x "${winbuild_bin}" ]] && ssh -o BatchMode=yes -o ConnectTimeout=3 "${WINBUILD_HOST}" true >/dev/null 2>&1; then
    echo "== $(date '+%F %T') ${head:0:8}: publishing 1.2.0-SNAPSHOT via ${WINBUILD_HOST} (publishAndroidLocalQuick ${gradle_args[*]})"
    (cd "${ROOT}" && WINBUILD_HOST="${WINBUILD_HOST}" "${winbuild_bin}" publishAndroidLocalQuick "${gradle_args[@]}")
  else
    echo "== $(date '+%F %T') ${head:0:8}: remote build host unavailable, fallback to local Gradle (publishAndroidLocalQuick ${gradle_args[*]})"
    (cd "${ROOT}" && ./gradlew publishAndroidLocalQuick "${gradle_args[@]}")
  fi
  rm -rf "${HOME}/.gradle/caches/modules-2/files-2.1/io.github.costben.coui17" "${HOME}/.gradle/caches/modules-2/files-2.1/io.github.suqi8.coui.kmp"
  echo "${head}" >"${STAMP}"
  echo "== $(date '+%F %T') ${head:0:8}: published"
}

# Commits landing while a publish runs only leave a marker; the running publish loops until the
# marker stays gone, so the last commit is always the one that ends up published.
touch "${PENDING}"
if ! mkdir "${LOCK}" 2>/dev/null; then
  if [[ -f "${LOCK}/pid" ]] && kill -0 "$(cat "${LOCK}/pid")" 2>/dev/null; then
    echo "== $(date '+%F %T') publish already running (pid $(cat "${LOCK}/pid")), queued"
    exit 0
  fi
  rm -rf "${LOCK}"
  mkdir "${LOCK}"
fi
echo $$ >"${LOCK}/pid"
trap 'rm -rf "${LOCK}"' EXIT

while [[ -f "${PENDING}" ]]; do
  rm -f "${PENDING}"
  publish_once
done

rm -rf "${LOCK}"
trap - EXIT
# Closes the window between the last check above and releasing the lock.
if [[ -f "${PENDING}" ]]; then
  exec "${BASH_SOURCE[0]}"
fi
