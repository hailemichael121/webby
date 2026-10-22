import {
  addToCart,
  cartCount,
  cartSubtotalCents,
  formatMoney,
  PRODUCTS,
  type CartLine,
  type Product,
} from "./cart.ts";
import { resolveStoreLink, type StoreRoute } from "./policy.ts";

const ACCOUNT_URL =
  "https://accounts.google.com/o/oauth2/v2/auth?client_id=webby-demo&redirect_uri=https%3A%2F%2Fexample.com%2Fauth%2Fcallback&response_type=code&scope=openid%20email";
const CHECKOUT_URL = "https://example.com/checkout";
const TRACK_URL = "https://track.unknown.test/order/ff-1042";
const EMAIL_URL = "mailto:hello@example.com";

let cart: readonly CartLine[] = [{ productId: "field-notes", quantity: 1 }];
let lastFocus: HTMLElement | null = null;
let toastTimeout = 0;

const productGrid = must<HTMLDivElement>("product-grid");
const bagCount = must<HTMLSpanElement>("bag-count");
const labResult = must<HTMLDivElement>("lab-result");
const toast = must<HTMLDivElement>("toast");
const webbyShell = must<HTMLDivElement>("webby-shell");
const webbyPage = must<HTMLDivElement>("webby-page");
const webbyDomain = must<HTMLSpanElement>("webby-domain");
const webbyClose = must<HTMLButtonElement>("webby-close");
const authSheet = must<HTMLDivElement>("auth-sheet");
const authClose = must<HTMLButtonElement>("auth-close");

renderProducts();
renderCart();

productGrid.addEventListener("click", (event) => {
  const target = event.target as HTMLElement;
  const addButton = target.closest<HTMLButtonElement>("[data-add]");
  if (addButton !== null) {
    cart = addToCart(cart, addButton.dataset.add ?? "");
    renderCart();
    renderProducts();
    showToast("Added to the bag.");
    return;
  }

  const openButton = target.closest<HTMLButtonElement>("[data-product]");
  if (openButton !== null) {
    const id = openButton.dataset.product ?? "";
    const product = PRODUCTS.find((item) => item.id === id);
    if (product !== undefined) {
      openProduct(product);
    }
  }
});

document.querySelectorAll<HTMLButtonElement>("[data-route]").forEach((button) => {
  button.addEventListener("click", () => {
    const route = button.dataset.route;
    if (route === "checkout") {
      openCheckout("lab");
    } else if (route === "account") {
      openAccount();
    } else if (route === "track") {
      openTrackedLink();
    } else if (route === "email") {
      openEmail();
    }
  });
});

must<HTMLButtonElement>("account-button").addEventListener("click", openAccount);
must<HTMLButtonElement>("bag-button").addEventListener("click", () => openCheckout("bag"));
webbyClose.addEventListener("click", closeWebby);
authClose.addEventListener("click", closeAuth);

document.addEventListener("keydown", (event) => {
  if (event.key === "Escape") {
    if (!webbyShell.hidden) {
      closeWebby();
    } else if (!authSheet.hidden) {
      closeAuth();
    }
  }

  if (event.key !== "Tab") return;
  const dialog = !webbyShell.hidden
    ? webbyShell.querySelector<HTMLElement>(".webby-browser")
    : !authSheet.hidden
      ? authSheet.querySelector<HTMLElement>(".auth-sheet__card")
      : null;
  if (dialog !== null) {
    trapFocus(dialog, event);
  }
});

function renderProducts(): void {
  productGrid.innerHTML = PRODUCTS.map((product) => {
    const inBag = cart.find((line) => line.productId === product.id)?.quantity ?? 0;
    return `
      <article class="product-card">
        <button class="product-card__visual" type="button" data-product="${product.id}" aria-label="View ${product.name} in the Webby demo">
          ${productArt(product)}
          <span class="product-card__view">View in Webby <span aria-hidden="true">↗</span></span>
        </button>
        <div class="product-card__body">
          <div class="product-card__heading">
            <h3>${product.name}</h3>
            <span>${formatMoney(product.priceCents)}</span>
          </div>
          <p>${product.blurb}</p>
          <button class="add-button" type="button" data-add="${product.id}">
            ${inBag > 0 ? `Add another <span>${inBag} in bag</span>` : "Add to bag"}
          </button>
        </div>
      </article>
    `;
  }).join("");
}

function renderCart(): void {
  const count = cartCount(cart);
  bagCount.textContent = String(count);
  bagCount.classList.toggle("bag-button__count--empty", count === 0);
}

function openProduct(product: Product): void {
  const route = resolveStoreLink(`https://example.com/products/${product.id}`);
  reportRoute(route, "Product page");
  if (route.kind !== "in_app") {
    showRouteBlocked(route);
    return;
  }
  openWebby(
    route.url ?? "https://example.com/",
    product.name,
    `
      <div class="page-product">
        <div class="page-product__art">${productArt(product)}</div>
        <p class="page-kicker">Fable &amp; Field · small batch</p>
        <h2>${product.name}</h2>
        <p class="page-lede">${product.blurb}</p>
        <div class="page-product__buy">
          <strong>${formatMoney(product.priceCents)}</strong>
          <button type="button" class="primary-button" data-page-add="${product.id}">
            Add to bag
          </button>
        </div>
        <p class="page-fineprint">
          This in-app page is local demo content. It is not a live storefront.
        </p>
      </div>
    `,
  );
  webbyPage.querySelector<HTMLButtonElement>("[data-page-add]")?.addEventListener("click", () => {
    cart = addToCart(cart, product.id);
    renderCart();
    renderProducts();
    showToast("Added to the bag.");
  });
}

function openCheckout(source: "bag" | "lab"): void {
  const route = resolveStoreLink(CHECKOUT_URL);
  reportRoute(route, "Checkout");
  if (route.kind !== "in_app") {
    showRouteBlocked(route);
    return;
  }

  const lines = cart
    .map((line) => {
      const product = PRODUCTS.find((item) => item.id === line.productId);
      if (product === undefined) return "";
      return `
        <li>
          <span>${product.name} × ${line.quantity}</span>
          <span>${formatMoney(product.priceCents * line.quantity)}</span>
        </li>
      `;
    })
    .join("");

  const subtotal = cartSubtotalCents(cart);
  const empty = cart.length === 0;
  openWebby(
    route.url ?? CHECKOUT_URL,
    "Checkout",
    `
      <div class="page-checkout">
        <p class="page-kicker">${source === "bag" ? "Your bag" : "Secure checkout"}</p>
        <h2>${empty ? "Your bag is empty." : "A quiet little checkout."}</h2>
        ${empty ? "" : `<ul class="checkout-lines">${lines}</ul>`}
        <div class="checkout-total">
          <span>Subtotal</span>
          <strong>${formatMoney(subtotal)}</strong>
        </div>
        <p class="checkout-note">
          Shipping and payment are intentionally not implemented in this mock.
          Native payment stays native.
        </p>
        <button class="primary-button primary-button--wide" type="button" id="checkout-demo">
          ${empty ? "Keep browsing" : "Demo the payment step"}
        </button>
        <p class="page-fineprint">
          Policy: <code>example.com/checkout</code> is allowed in-app.
        </p>
      </div>
    `,
  );
  must<HTMLButtonElement>("checkout-demo").addEventListener("click", () => {
    if (empty) {
      closeWebby();
      showToast("The shop is one tap away.");
    } else {
      showToast("Payment would open natively. Webby does not handle it.");
    }
  });
}

function openAccount(): void {
  const route = resolveStoreLink(ACCOUNT_URL);
  reportRoute(route, "Account sign-in");
  if (route.kind === "system_auth") {
    lastFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
    authSheet.hidden = false;
    document.body.classList.add("is-modal");
    authClose.focus();
    return;
  }
  showRouteBlocked(route);
}

function openTrackedLink(): void {
  const route = resolveStoreLink(TRACK_URL);
  reportRoute(route, "Track order");
  showRouteBlocked(route);
}

function openEmail(): void {
  const route = resolveStoreLink(EMAIL_URL);
  reportRoute(route, "Email handoff");
  if (route.kind === "external") {
    showToast("A mail app would open now. The web view stays untouched.");
    return;
  }
  showRouteBlocked(route);
}

function openWebby(url: string, title: string, content: string): void {
  lastFocus = document.activeElement instanceof HTMLElement ? document.activeElement : null;
  const domain = safeHost(url);
  webbyDomain.textContent = domain;
  webbyPage.innerHTML = content;
  webbyPage.prepend(createTitle(title));
  webbyShell.hidden = false;
  document.body.classList.add("is-modal");
  webbyClose.focus();
}

function closeWebby(): void {
  webbyShell.hidden = true;
  document.body.classList.remove("is-modal");
  restoreFocus();
}

function closeAuth(): void {
  authSheet.hidden = true;
  document.body.classList.remove("is-modal");
  restoreFocus();
}

function restoreFocus(): void {
  lastFocus?.focus();
  lastFocus = null;
}

function reportRoute(route: StoreRoute, label: string): void {
  labResult.dataset.kind = route.kind;
  const icon = labResult.querySelector<HTMLSpanElement>(".lab-result__icon");
  if (icon !== null) {
    icon.textContent = route.kind === "blocked" ? "×" : route.kind === "system_auth" ? "↗" : "◎";
  }
  const text = labResult.lastElementChild;
  if (text !== null) {
    text.textContent = `${label}: ${route.kind.replace("_", " ")} · ${route.reason}`;
  }
}

function showRouteBlocked(route: StoreRoute): void {
  const detail = route.errorCode === undefined ? "" : ` (${route.errorCode})`;
  showToast(`Blocked by policy${detail}. Nothing was loaded.`);
}

function showToast(message: string): void {
  toast.hidden = false;
  toast.textContent = message;
  window.clearTimeout(toastTimeout);
  toastTimeout = window.setTimeout(() => {
    toast.hidden = true;
  }, 3200);
}

function createTitle(title: string): HTMLHeadingElement {
  const heading = document.createElement("h2");
  heading.className = "visually-hidden";
  heading.id = "webby-title";
  heading.textContent = title;
  return heading;
}

function productArt(product: Product): string {
  if (product.art === "notebook") {
    return `
      <span class="art art--notebook">
        <span class="art__band"></span>
        <span class="art__label">FIELD<br />NOTES</span>
      </span>
    `;
  }
  if (product.art === "mug") {
    return `
      <span class="art art--mug">
        <span class="art__handle"></span>
        <span class="art__glaze"></span>
      </span>
    `;
  }
  return `
    <span class="art art--tote">
      <span class="art__handle"></span>
      <span class="art__print">F&amp;F</span>
    </span>
  `;
}

function safeHost(url: string): string {
  try {
    return new URL(url).host;
  } catch {
    return "example.com";
  }
}

function trapFocus(container: HTMLElement, event: KeyboardEvent): void {
  const focusable = Array.from(
    container.querySelectorAll<HTMLElement>(
      'button:not([disabled]), a[href], input, select, textarea, [tabindex]:not([tabindex="-1"])',
    ),
  ).filter((element) => !element.hidden);
  if (focusable.length === 0) return;
  const first = focusable[0];
  const last = focusable[focusable.length - 1];
  if (first === undefined || last === undefined) return;

  if (event.shiftKey && document.activeElement === first) {
    event.preventDefault();
    last.focus();
  } else if (!event.shiftKey && document.activeElement === last) {
    event.preventDefault();
    first.focus();
  }
}

function must<T extends HTMLElement>(id: string): T {
  const element = document.getElementById(id);
  if (element === null) {
    throw new Error(`Missing required element #${id}`);
  }
  return element as T;
}
