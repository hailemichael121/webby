const target = process.argv[2];

const messages = {
  dashboard: {
    name: "Dashboard",
    phase: "Phase 2",
    docs: "apps/dashboard/README.md",
    reason: "The dashboard is intentionally blocked until the native interaction and shared contracts pass their gates.",
  },
  api: {
    name: "API",
    phase: "Phase 2",
    docs: "apps/api/README.md",
    reason: "The cloud API is intentionally blocked until the Android MVP and signed remote-config contract exist.",
  },
};

const message = messages[target];
if (!message) {
  console.error(`Unknown app "${target ?? ""}". Expected dashboard or api.`);
  process.exit(2);
}

console.error(`${message.name} is not runnable yet.`);
console.error(`Planned phase: ${message.phase}`);
console.error(`Reference: ${message.docs}`);
console.error(message.reason);
console.error("");
console.error("Run the portfolio with: pnpm portfolio:dev");
console.error("Run the mock commerce app with: pnpm mock:install && pnpm mock:dev");
process.exit(2);
