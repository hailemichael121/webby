#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"

if ! command -v pnpm >/dev/null 2>&1; then
    echo "FAIL: pnpm is required. Install pnpm 12 or run 'corepack enable pnpm'." >&2
    exit 2
fi

echo "Installing the mock commerce app workspace with pnpm..."
pnpm install --filter @webby/mock-commerce...

echo
echo "Building the mock commerce app..."
pnpm --filter @webby/mock-commerce build

echo
echo "Mock commerce app installed and built."
echo "Start it with: pnpm mock:dev"
