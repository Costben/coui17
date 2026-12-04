#!/usr/bin/env bash
# Copyright 2026, compose-coui-ui contributors
# SPDX-License-Identifier: Apache-2.0
#
# Classifies changed files in GitHub Actions CI so unrelated edits do not trigger
# heavy cross-platform builds and duplicate macOS publication jobs.
set -euo pipefail

output_file="${GITHUB_OUTPUT:-/dev/stdout}"

emit() {
  echo "$1=$2" >> "$output_file"
}

emit_all() {
  emit "workflow_lint" "true"
  emit "checks" "true"
  emit "icon_gen" "true"
  emit "desktop_scope" "all"
  emit "android_build" "true"
  emit "native_compile" "true"
  emit "native_icons" "false"
  emit "web_compile" "true"
  emit "publish_smoke" "true"
}

event_name="${EVENT_NAME:-push}"
if [ "$event_name" = "workflow_dispatch" ]; then
  echo "[classify-ci-changes] workflow_dispatch: running full CI matrix"
  emit_all
  exit 0
fi

changed_files=""
if [ "$event_name" = "pull_request" ] && [ -n "${BASE_REF:-}" ]; then
  if git rev-parse --verify "${BASE_REF}^{commit}" >/dev/null 2>&1; then
    changed_files="$(git diff --name-only "$BASE_REF" HEAD)"
  else
    echo "[classify-ci-changes] base ref '$BASE_REF' unavailable; falling back to full CI"
    emit_all
    exit 0
  fi
else
  before="${BEFORE_SHA:-}"
  if [ -z "$before" ] || [ "$before" = "0000000000000000000000000000000000000000" ] || ! git rev-parse --verify "${before}^{commit}" >/dev/null 2>&1; then
    echo "[classify-ci-changes] before sha '$before' unavailable; falling back to full CI"
    emit_all
    exit 0
  fi
  changed_files="$(git diff --name-only "$before" "${GITHUB_SHA:-HEAD}")"
fi

echo "[classify-ci-changes] Changed files:"
printf '%s\n' "$changed_files"

if [ -z "$changed_files" ]; then
  emit "workflow_lint" "false"
  emit "checks" "false"
  emit "icon_gen" "false"
  emit "desktop_scope" "none"
  emit "android_build" "false"
  emit "native_compile" "false"
  emit "native_icons" "false"
  emit "web_compile" "false"
  emit "publish_smoke" "false"
  exit 0
fi

has_match() {
  local pattern="$1"
  printf '%s\n' "$changed_files" | grep -Eq "$pattern"
}

build_infra_re='^(build-plugins/|gradle/|build\.gradle\.kts$|settings\.gradle\.kts$|gradle\.properties$|spotless/)'
core_ui_tree_re='^(coui-core/|coui-shader/|coui-blur/|coui-squircle/|coui-ui/|coui-nav/|coui-navigation3-ui/|coui-preference/|baselineprofile/)'

workflow_lint="false"
checks="false"
icon_gen="false"
desktop_scope="none"
android_build="false"
native_compile="false"
native_icons="false"
web_compile="false"
publish_smoke="false"

if has_match '^\.github/workflows/'; then
  workflow_lint="true"
fi

if has_match "$build_infra_re" || has_match '^(coui-|docs/demo/|docs/iconGen/|example/|smoke/|verification/|baselineprofile/|\.github/scripts/)'; then
  checks="true"
fi

if has_match '^(coui-icons/|coui-ui/src/.*/icon/|docs/iconGen/)'; then
  icon_gen="true"
fi

if has_match "$build_infra_re" || has_match "$core_ui_tree_re" || has_match '^\.github/scripts/run-nav-stability-loop\.sh$'; then
  desktop_scope="all"
elif has_match '^coui-icons/'; then
  desktop_scope="icons_only"
fi

if has_match "$build_infra_re" || has_match "$core_ui_tree_re" || has_match '^(coui-icons/|example/android/|example/shared/)'; then
  android_build="true"
fi

if has_match "$build_infra_re" || has_match "$core_ui_tree_re"; then
  native_compile="true"
elif has_match '^coui-icons/'; then
  native_icons="true"
fi

if has_match "$build_infra_re" || has_match '^(coui-core/|coui-shader/|coui-blur/|coui-squircle/|coui-ui/)'; then
  web_compile="true"
fi

# On push to main, publish.yml already builds and smoke-tests all 72 coordinates on macOS.
# Run publish-smoke here on PRs or when publishing/verification tooling itself changes.
if [ "$event_name" = "pull_request" ] && [ "$checks" = "true" ]; then
  publish_smoke="true"
elif has_match '^(build-plugins/|verification/|smoke/|scripts/publish|gradle\.properties$|settings\.gradle\.kts$|build\.gradle\.kts$|\.github/scripts/(check-api-platform-parity|test-publish-task-graph|test-staged-repository-verification)\.sh$)'; then
  publish_smoke="true"
fi

emit "workflow_lint" "$workflow_lint"
emit "checks" "$checks"
emit "icon_gen" "$icon_gen"
emit "desktop_scope" "$desktop_scope"
emit "android_build" "$android_build"
emit "native_compile" "$native_compile"
emit "native_icons" "$native_icons"
emit "web_compile" "$web_compile"
emit "publish_smoke" "$publish_smoke"
