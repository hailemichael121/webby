.PHONY: help install dev build test lint clean typecheck portfolio-dev portfolio-build all

help:
	@echo "Webby - Available commands"
	@echo "=========================="
	@echo "  make install      - Install all dependencies"
	@echo "  make dev          - Run portfolio dev server"
	@echo "  make build        - Build all apps/packages"
	@echo "  make test         - Run all tests"
	@echo "  make typecheck    - Run TypeScript type checking"
	@echo "  make lint         - Run linting"
	@echo "  make clean        - Clean all build artifacts and node_modules"
	@echo "  make portfolio-dev - Run portfolio dev server"
	@echo "  make portfolio-build - Build portfolio"
	@echo "  make turbo-run    - Run with turbo (if available)"

install:
	pnpm install

dev:
	pnpm run dev

build:
	pnpm run build 2>/dev/null || pnpm -r --parallel build || true

test:
	pnpm run test

typecheck:
	pnpm run typecheck

lint:
	pnpm -r --parallel lint || true

portfolio-dev:
	pnpm run portfolio:dev

portfolio-build:
	pnpm run portfolio:build

clean:
	rm -rf node_modules
	rm -rf .turbo
	rm -rf dist
	rm -rf build
	rm -rf .next
	rm -rf out
	find . -name "node_modules" -type d -prune -exec rm -rf {} +
	find . -name "dist" -type d -prune -exec rm -rf {} +
	find . -name ".next" -type d -prune -exec rm -rf {} +
	find . -name ".turbo" -type d -prune -exec rm -rf {} +
	find . -name "tsbuildinfo" -delete 2>/dev/null || true

turbo-run:
	pnpm dlx turbo run dev

all: install build
