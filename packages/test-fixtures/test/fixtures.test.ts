import assert from "node:assert/strict";
import { readFileSync } from "node:fs";
import test from "node:test";

import { Ajv2020 } from "ajv/dist/2020.js";
import type { AnySchema } from "ajv";

import { fixtureTable, fixtures } from "../src/index.ts";

const schemaFile = new URL("../fixture.schema.json", import.meta.url);
const fixtureFile = new URL("../fixtures.json", import.meta.url);
const schema: unknown = JSON.parse(readFileSync(schemaFile, "utf8"));
const json: unknown = JSON.parse(readFileSync(fixtureFile, "utf8"));

test("fixtures.json validates against the published fixture schema", () => {
  const ajv = new Ajv2020({ allErrors: true, strict: true });
  const validate = ajv.compile(schema as AnySchema);
  const valid = validate(json);
  assert.equal(
    valid,
    true,
    `fixtures.json schema errors: ${JSON.stringify(validate.errors)}`,
  );
});

test("fixture table exposes unique ids and a usable default policy", () => {
  const ids = new Set(fixtures.map((fixture) => fixture.id));
  assert.equal(ids.size, fixtures.length);
  assert.ok(fixtures.length >= 50);
  assert.equal(fixtureTable.schemaVersion, 1);
  assert.equal(fixtureTable.defaultConfig.defaultAction, "in_app");
});

test("fixture table covers every required cross-platform category", () => {
  const tags = new Set(fixtures.flatMap((fixture) => fixture.tags));
  const required = [
    "hostname-spoofing",
    "userinfo",
    "idn",
    "punycode",
    "uppercase",
    "trailing-dot",
    "port",
    "path-prefix",
    "wildcard",
    "redirect-chain",
    "special-scheme",
    "google",
    "apple",
    "facebook",
    "strict-allowlist",
    "blocklist",
    "default-action",
    "conflict",
  ];
  for (const tag of required) {
    assert.ok(tags.has(tag), `fixture coverage is missing tag: ${tag}`);
  }
});

test("blocked fixtures never assert a normalized URL", () => {
  for (const fixture of fixtures) {
    if (fixture.expectedAction === "block") {
      assert.equal(
        fixture.expectedNormalizedUrl,
        undefined,
        `fixture ${fixture.id} asserts a normalized URL for a blocked decision`,
      );
    }
  }
});
