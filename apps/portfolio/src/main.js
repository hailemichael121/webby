document.querySelectorAll("[data-mark]").forEach((image) => {
  image.src = "/webby-mark.svg";
});

document.querySelectorAll("[data-year]").forEach((node) => {
  node.textContent = String(new Date().getFullYear());
});

document.querySelectorAll(".reveal").forEach((node) => {
  node.classList.add("is-visible");
});
