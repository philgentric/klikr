#!/bin/bash
# Wrapper script to ensure mutool can be found in jpackage app bundles
export PATH="/opt/homebrew/bin:/usr/local/bin:$PATH"
exec /opt/homebrew/bin/mutool "$@"