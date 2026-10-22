import assert from "node:assert/strict";
import test from "node:test";

import {
  defaultFixtureConfig,
  fixtures,
} from "@webby/test-fixtures";
import type { WebbyUrlFixture } from "@webby/test-fixtures";

import {
  evaluateRedirectChain,
  evaluateUrl,
} from "../src/index.ts";
import type { PolicyConfig } from "../src/index.ts";

for (const fixture of fixtures) {
  test(`fixture ${fixture.id}`, () => {
    const config: PolicyConfig = {
      ...defaultFixtureConfig,
      ...fixture.config,
    };

    const decision =
      fixture.redirectTargets !== undefined && fixture.redirectTargets.length > 0
        ? evaluateRedirectChain(
          fixture.url,
          fixture.redirectTargets,
          config,
        ).finalDecision
        : evaluateUrl(fixture.url, config);

    const detail = describe(fixture, decision);
    assert.equal(decision.action, fixture.expectedAction, detail);

    if (fixture.expectedReason !== undefined) {
      assert.equal(decision.reason, fixture.expectedReason, detail);
    }
    if (fixture.expectedErrorCode !== undefined) {
      assert.equal(decision.errorCode, fixture.expectedErrorCode, detail);
    } else {
      assert.equal(decision.errorCode, undefined, detail);
    }
    if (fixture.expectedNormalizedUrl !== undefined) {
      assert.equal(decision.normalizedUrl, fixture.expectedNormalizedUrl, detail);
    }
    if (fixture.expectedAction === "block") {
      assert.equal(decision.normalizedUrl, null, detail);
    }
  });
}

function describe(
  fixture: WebbyUrlFixture,
  decision: ReturnType<typeof evaluateUrl>,
): string {
  return [
    `fixture ${fixture.id}`,
    `url=${fixture.url}`,
    `expectedAction=${fixture.expectedAction}`,
    `actualAction=${decision.action}`,
    `expectedReason=${fixture.expectedReason ?? "<any>"}`,
    `actualReason=${decision.reason}`,
    `expectedErrorCode=${fixture.expectedErrorCode ?? "<none>"}`,
    `actualErrorCode=${decision.errorCode ?? "<none>"}`,
    `matchedRule=${decision.matchedRule?.kind ?? "<none>"}:${decision.matchedRule?.id ?? "<none>"}`,
  ].join(" | ");
}
