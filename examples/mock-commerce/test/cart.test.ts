import assert from "node:assert/strict";
import test from "node:test";

import {
  addToCart,
  cartCount,
  cartSubtotalCents,
  formatMoney,
  PRODUCTS,
} from "../src/cart.ts";

test("adding a new product appends one line", () => {
  const cart = addToCart([], "field-notes");
  assert.deepEqual(cart, [{ productId: "field-notes", quantity: 1 }]);
});

test("adding the same product increments its quantity", () => {
  const cart = addToCart(addToCart([], "moss-mug"), "moss-mug");
  assert.deepEqual(cart, [{ productId: "moss-mug", quantity: 2 }]);
  assert.equal(cartCount(cart), 2);
});

test("subtotal uses catalog prices and ignores unknown lines", () => {
  const subtotal = cartSubtotalCents([
    { productId: "field-notes", quantity: 2 },
    { productId: "moss-mug", quantity: 1 },
    { productId: "missing", quantity: 4 },
  ]);
  const expected = PRODUCTS[0]!.priceCents * 2 + PRODUCTS[1]!.priceCents;
  assert.equal(subtotal, expected);
});

test("money formatting is stable", () => {
  assert.equal(formatMoney(5000), "$50");
});
