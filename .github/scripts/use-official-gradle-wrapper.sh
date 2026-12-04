#!/usr/bin/env bash
# Copyright 2026, compose-coui-ui contributors
# SPDX-License-Identifier: Apache-2.0
#
# Switches the Gradle wrapper distribution URL from the China mirror back to
# services.gradle.org on GitHub Actions runners so overseas runners do not hit
# mirror rate limits (HTTP 616). Local checkouts remain untouched.
set -euo pipefail

wrapper="gradle/wrapper/gradle-wrapper.properties"
if [ -f "$wrapper" ] && grep -q 'mirrors\.cloud\.tencent\.com/gradle/' "$wrapper"; then
  sed -i.bak 's|mirrors\.cloud\.tencent\.com/gradle/|services.gradle.org/distributions/|g' "$wrapper"
  rm -f "${wrapper}.bak"
fi
