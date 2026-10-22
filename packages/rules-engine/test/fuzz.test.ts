import assert from "node:assert/strict";
import test from "node:test";

import { evaluateUrl } from "../src/index.ts";
import type { PolicyConfig } from "../src/index.ts";

const DEFAULT_FUZZ_SEED = 0x5eed1a2b;
const CASE_COUNT = 5000;

const FUZZ_CONFIG: PolicyConfig = {
  defaultAction: "in_app",
  strictAllowlist: true,
  allowlist: ["safe.example.com", "*.safe.example.com"],
  blocklist: ["*.blocked.example"],
  routingRules: [],
};

interface FuzzCase {
  readonly url: string;
  readonly forbiddenInApp: boolean;
}

test("seeded URL fuzz never crashes and preserves strict-policy invariants", () => {
  const seed = readSeed();
  const random = mulberry32(seed);
  let inAppCount = 0;
  let forbiddenCount = 0;

  for (let index = 0; index < CASE_COUNT; index += 1) {
    const testCase = generateCase(random, index);
    let decision: ReturnType<typeof evaluateUrl>;

    try {
      decision = evaluateUrl(testCase.url, FUZZ_CONFIG);
    } catch (error) {
      assert.fail(
        `fuzz seed=${seed} case=${index} url=${JSON.stringify(testCase.url)} crashed: ${String(error)}`,
      );
    }

    const detail =
      `fuzz seed=${seed} case=${index} url=${JSON.stringify(testCase.url)} ` +
      `action=${decision.action} reason=${decision.reason} ` +
      `forbidden=${String(testCase.forbiddenInApp)}`;

    if (testCase.forbiddenInApp) {
      forbiddenCount += 1;
      assert.notEqual(
        decision.action,
        "in_app",
        `${detail} must never select in_app`,
      );
    } else if (decision.action === "in_app") {
      inAppCount += 1;
    }

    if (decision.action === "block") {
      assert.equal(decision.normalizedUrl, null, `${detail} blocked URL must have null normalizedUrl`);
      assert.notEqual(decision.errorCode, undefined, `${detail} blocked URL needs an errorCode`);
    } else {
      assert.notEqual(decision.normalizedUrl, null, `${detail} non-blocked URL needs normalizedUrl`);
    }
  }

  assert.ok(inAppCount > 0, `fuzz seed=${seed} produced no allowed decisions`);
  assert.ok(forbiddenCount > 0, `fuzz seed=${seed} produced no forbidden cases`);
});

function generateCase(random: () => number, index: number): FuzzCase {
  const token = Math.floor(random() * 1_000_000).toString(36);
  const port = 8000 + Math.floor(random() * 1000);
  const category = index % 16;

  switch (category) {
    case 0:
      return {
        url: `https://safe.example.com/page-${token}?q=${token}`,
        forbiddenInApp: false,
      };
    case 1:
      return {
        url: `https://news.safe.example.com/article/${token}`,
        forbiddenInApp: false,
      };
    case 2:
      return {
        url: `HTTPS://SAFE.EXAMPLE.COM./page-${token}`,
        forbiddenInApp: false,
      };
    case 3:
      return {
        url: `https://safe.example.com:443/page-${token}`,
        forbiddenInApp: false,
      };
    case 4:
      return {
        url: `http://safe.example.com/page-${token}`,
        forbiddenInApp: true,
      };
    case 5:
      return {
        url: `https://user:pass@safe.example.com/page-${token}`,
        forbiddenInApp: true,
      };
    case 6:
      return {
        url: `https://evil-${token}.example.net/page`,
        forbiddenInApp: true,
      };
    case 7:
      return {
        url: `https://safe.example.com.attacker-${token}.invalid/page`,
        forbiddenInApp: true,
      };
    case 8:
      return {
        url: `https://аpple.example.net/page-${token}`,
        forbiddenInApp: true,
      };
    case 9:
      return {
        url: `https://safe.example.com:${port}/page-${token}`,
        forbiddenInApp: true,
      };
    case 10:
      return {
        url: `https://accounts.google.com/o/oauth2/v2/auth?client_id=${token}`,
        forbiddenInApp: true,
      };
    case 11: {
      const schemes = [
        `javascript:alert(${token})`,
        `intent://scan/#Intent;scheme=webby;end`,
        `data:text/plain,${token}`,
        `myapp-${token}://open`,
      ];
      return {
        url: schemes[Math.floor(random() * schemes.length)] ?? schemes[0] ?? "",
        forbiddenInApp: true,
      };
    }
    case 12:
      return {
        url: `https://safe.example.com/%zz-${token}`,
        forbiddenInApp: true,
      };
    case 13:
      return {
        url: `not a url ${token} /page`,
        forbiddenInApp: true,
      };
    case 14:
      return {
        url: `https://x-${token}.blocked.example/page`,
        forbiddenInApp: true,
      };
    default:
      return {
        url: `https://safe.example.com/a%20b/${token}`,
        forbiddenInApp: false,
      };
  }
}

function readSeed(): number {
  const raw = process.env.WEBBY_FUZZ_SEED;
  if (raw === undefined || raw.trim().length === 0) {
    return DEFAULT_FUZZ_SEED;
  }
  const trimmed = raw.trim();
  if (!/^(?:0x[0-9a-f]+|\d+)$/iu.test(trimmed)) {
    throw new Error(
      `WEBBY_FUZZ_SEED must be a non-negative integer, received ${JSON.stringify(raw)}`,
    );
  }
  const parsed = trimmed.toLowerCase().startsWith("0x")
    ? Number.parseInt(trimmed.slice(2), 16)
    : Number.parseInt(trimmed, 10);
  if (!Number.isSafeInteger(parsed) || parsed < 0) {
    throw new Error(
      `WEBBY_FUZZ_SEED must be a non-negative integer, received ${JSON.stringify(raw)}`,
    );
  }
  return parsed >>> 0;
}

function mulberry32(seed: number): () => number {
  let state = seed >>> 0;
  return () => {
    state = (state + 0x6d2b79f5) >>> 0;
    let value = Math.imul(state ^ (state >>> 15), 1 | state);
    value = (value + Math.imul(value ^ (value >>> 7), 61 | value)) ^ value;
    return ((value ^ (value >>> 14)) >>> 0) / 4294967296;
  };
}
