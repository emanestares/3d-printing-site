import { apiFetch, clearSession, getUser, isLoggedIn, isAdmin, setSession } from "./api.js";

// Every page imports this module, so this doubles as the sitewide init for the cursor-reactive
// background glow (see the radial-gradient layer on `body` in blueprint.css). Runs once per page
// load; rAF-throttled so it doesn't spam style writes on every mousemove.
let bgRafHandle = null;
let lastCursorX = 0;
let lastCursorY = 0;
window.addEventListener("mousemove", (e) => {
  lastCursorX = e.clientX;
  lastCursorY = e.clientY;
  if (bgRafHandle) return;
  bgRafHandle = requestAnimationFrame(() => {
    document.documentElement.style.setProperty("--cursor-x", `${lastCursorX}px`);
    document.documentElement.style.setProperty("--cursor-y", `${lastCursorY}px`);
    bgRafHandle = null;
  });
});

export async function login(email, password) {
  const res = await apiFetch("/auth/login", {
    method: "POST",
    body: JSON.stringify({ email, password }),
  });
  setSession(res);
  return res;
}

export async function register(email, password, fullName) {
  const res = await apiFetch("/auth/register", {
    method: "POST",
    body: JSON.stringify({ email, password, fullName }),
  });
  setSession(res);
  return res;
}

export function logout() {
  clearSession();
  window.location.href = "/index.html";
}

/** Redirects away if the current page requires auth/role the visitor doesn't have. */
export function guardPage({ requireAuth = false, requireAdmin = false } = {}) {
  if (requireAdmin && !isAdmin()) {
    window.location.href = isLoggedIn() ? "/index.html" : "/login.html";
    return false;
  }
  if (requireAuth && !isLoggedIn()) {
    window.location.href = "/login.html";
    return false;
  }
  return true;
}

/** Populates the shared header nav based on login state. Call after DOMContentLoaded. */
export function renderNav() {
  const slot = document.getElementById("nav-account-slot");
  if (!slot) return;

  const user = getUser();

  if (!user) {
    slot.innerHTML = `<a href="/login.html">Login</a><a href="/register.html">Register</a>`;
    return;
  }

  const adminLink = user.role === "ADMIN"
    ? `<a href="/admin/dashboard.html">Admin</a>`
    : "";

  slot.innerHTML = `
    ${adminLink}
    <span class="muted">${user.fullName}</span>
    <a href="#" id="logout-link">Logout</a>
  `;

  document.getElementById("logout-link").addEventListener("click", (e) => {
    e.preventDefault();
    logout();
  });
}
