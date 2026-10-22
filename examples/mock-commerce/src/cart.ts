export interface Product {
  readonly id: string;
  readonly name: string;
  readonly priceCents: number;
  readonly blurb: string;
  readonly art: "notebook" | "mug" | "tote";
}

export interface CartLine {
  readonly productId: string;
  readonly quantity: number;
}

export const PRODUCTS: readonly Product[] = [
  {
    id: "field-notes",
    name: "Field Notes",
    priceCents: 1800,
    blurb: "Pocket-sized, thread-bound, and built for half-finished ideas.",
    art: "notebook",
  },
  {
    id: "moss-mug",
    name: "Moss Mug",
    priceCents: 2600,
    blurb: "Stoneware with a soft green glaze. Holds a generous pour.",
    art: "mug",
  },
  {
    id: "market-tote",
    name: "Market Tote",
    priceCents: 3200,
    blurb: "Heavy canvas, long handles, and one useful inside pocket.",
    art: "tote",
  },
];

export function addToCart(
  cart: readonly CartLine[],
  productId: string,
): readonly CartLine[] {
  const existing = cart.find((line) => line.productId === productId);
  if (existing === undefined) {
    return [...cart, { productId, quantity: 1 }];
  }
  return cart.map((line) =>
    line.productId === productId
      ? { ...line, quantity: line.quantity + 1 }
      : line,
  );
}

export function cartCount(cart: readonly CartLine[]): number {
  return cart.reduce((sum, line) => sum + line.quantity, 0);
}

export function cartSubtotalCents(cart: readonly CartLine[]): number {
  return cart.reduce((sum, line) => {
    const product = PRODUCTS.find((item) => item.id === line.productId);
    return sum + (product?.priceCents ?? 0) * line.quantity;
  }, 0);
}

export function formatMoney(cents: number): string {
  return new Intl.NumberFormat("en-US", {
    style: "currency",
    currency: "USD",
    minimumFractionDigits: 0,
  }).format(cents / 100);
}
