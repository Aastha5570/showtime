const state = {
  events: [],
  category: "All",
  city: "Mumbai",
  search: "",
  dateFilter: "all",
  sort: "recommended",
  selectedSeats: new Set(),
  currentEvent: null,
  currentHold: null,
  paymentOutcome: true,
  holdTimer: null,
  accountMode: "login",
  accountEmail: null,
};

const eventGrid = document.querySelector("#event-grid");
const bookingDialog = document.querySelector("#booking-dialog");
const bookingContent = document.querySelector("#booking-content");
const accountDialog = document.querySelector("#account-dialog");
const accountContent = document.querySelector("#account-content");
const historyDialog = document.querySelector("#history-dialog");
const historyContent = document.querySelector("#history-content");
const toast = document.querySelector("#toast");

const currency = new Intl.NumberFormat("en-IN", {
  style: "currency",
  currency: "INR",
  maximumFractionDigits: 0,
});

function escapeHtml(value) {
  return String(value).replace(/[&<>"']/g, (character) => ({
    "&": "&amp;",
    "<": "&lt;",
    ">": "&gt;",
    '"': "&quot;",
    "'": "&#39;",
  })[character]);
}

function showToast(message, isError = false) {
  toast.textContent = message;
  toast.classList.toggle("error", isError);
  toast.classList.add("show");
  window.setTimeout(() => toast.classList.remove("show"), 3200);
}

function formatEventDate(value) {
  return new Intl.DateTimeFormat("en-IN", {
    weekday: "short",
    day: "numeric",
    month: "short",
    hour: "numeric",
    minute: "2-digit",
  }).format(new Date(value));
}

function eventCard(event) {
  const date = formatEventDate(event.startsAt);
  const availability = event.availableSeats < 20 ? "low" : "";
  const availabilityLabel = event.availableSeats === 0
    ? "Sold out"
    : `${event.availableSeats} seats left`;
  const badge = event.featured ? '<span class="event-featured">TRENDING</span>' : "";
  return `
    <article class="event-card" tabindex="0" role="button" aria-label="Book ${event.title}" data-event-id="${event.id}">
      <div class="event-image" style="background-image:url('${event.imageUrl}')">
        <span class="event-tag">${escapeHtml(event.category)}</span>${badge}<span class="event-date">${date}</span>
      </div>
      <div class="event-info">
        <h3 title="${escapeHtml(event.title)}">${escapeHtml(event.title)}</h3>
        <div class="event-venue">${escapeHtml(event.venue)} · ${escapeHtml(event.city)}</div>
        <div class="event-meta">
          <span class="event-price">${currency.format(event.price)} <small>onwards</small></span>
          <span class="availability ${availability}">${availabilityLabel}</span>
        </div>
      </div>
    </article>`;
}

function renderEvents() {
  const query = state.search.trim().toLowerCase();
  const now = new Date();
  const todayStart = new Date(now.getFullYear(), now.getMonth(), now.getDate());
  const todayEnd = new Date(todayStart);
  todayEnd.setDate(todayEnd.getDate() + 1);
  const weekendStart = new Date(todayStart);
  const daysUntilSaturday = (6 - now.getDay() + 7) % 7;
  weekendStart.setDate(weekendStart.getDate() + (now.getDay() === 0 ? -1 : daysUntilSaturday));
  const weekendEnd = new Date(weekendStart);
  weekendEnd.setDate(weekendEnd.getDate() + 2);
  const filtered = state.events.filter((event) => {
    const matchesCategory = state.category === "All" || event.category === state.category;
    const matchesCity = state.city === "All cities" || event.city === state.city;
    const matchesSearch = !query || [event.title, event.category, event.venue, event.city]
      .some((value) => value.toLowerCase().includes(query));
    const startsAt = new Date(event.startsAt);
    const matchesDate = state.dateFilter === "all"
      || (state.dateFilter === "today" && startsAt >= todayStart && startsAt < todayEnd)
      || (state.dateFilter === "weekend" && startsAt >= weekendStart && startsAt < weekendEnd);
    return matchesCategory && matchesCity && matchesSearch && matchesDate;
  }).sort((first, second) => {
    if (state.sort === "date") return new Date(first.startsAt) - new Date(second.startsAt);
    if (state.sort === "price-low") return first.price - second.price;
    if (state.sort === "price-high") return second.price - first.price;
    return Number(second.featured) - Number(first.featured)
      || new Date(first.startsAt) - new Date(second.startsAt);
  });

  eventGrid.innerHTML = filtered.length
    ? filtered.map(eventCard).join("")
    : '<div class="empty-state">No events match that search. Try another category or city.</div>';
  eventGrid.querySelectorAll(".event-card").forEach((card) => {
    const open = () => openBooking(Number(card.dataset.eventId));
    card.addEventListener("click", open);
    card.addEventListener("keydown", (event) => {
      if (event.key === "Enter" || event.key === " ") {
        event.preventDefault();
        open();
      }
    });
  });
}

async function loadEvents() {
  eventGrid.innerHTML = '<div class="loading-card">Finding the good stuff<span> · · ·</span></div>';
  try {
    const response = await fetch("/api/events");
    if (!response.ok) throw new Error("Could not load events.");
    state.events = await response.json();
    const featuredEvent = state.events.find((event) => event.featured);
    if (featuredEvent) {
      document.querySelector(".hero-image").style.backgroundImage = `url("${featuredEvent.imageUrl}")`;
      document.querySelector(".hero-caption > span:last-child").textContent =
        `${featuredEvent.title} · ${featuredEvent.city}`.toUpperCase();
    }
    renderEvents();
  } catch (error) {
    eventGrid.innerHTML = '<div class="empty-state">We couldn’t load events right now. Please refresh to try again.</div>';
    showToast(error.message, true);
  }
}

function updateBookingTotal() {
  const count = state.selectedSeats.size;
  const total = state.currentEvent.price * count;
  const totalElement = bookingContent.querySelector("#booking-total");
  const submitButton = bookingContent.querySelector("#booking-submit");
  totalElement.textContent = currency.format(total);
  submitButton.disabled = count === 0 || count > 8;
  submitButton.textContent = count > 8 ? "Choose up to 8 seats" : count ? "Confirm booking" : "Select your seats";
  submitButton.dataset.count = String(count);
}

async function openBooking(eventId) {
  state.selectedSeats.clear();
  try {
    const response = await fetch(`/api/events/${eventId}`);
    if (!response.ok) throw new Error("This event is no longer available.");
    const details = await response.json();
    state.currentEvent = details.event;
    state.currentHold = null;
    const booked = new Set(details.bookedSeats);
    let seats = "";
    for (let row = 0; row < 10; row += 1) {
      for (let number = 1; number <= 12; number += 1) {
        const label = `${String.fromCharCode(65 + row)}${number}`;
        const isBooked = booked.has(label);
        seats += `<button class="seat" type="button" data-seat="${label}" aria-label="Seat ${label}${isBooked ? ", booked" : ""}" ${isBooked ? "disabled" : ""}>${label}</button>`;
      }
    }

    bookingContent.innerHTML = `
      <div class="booking-cover" style="background-image:url('${details.event.imageUrl}')"></div>
      <div class="booking-body">
        <div class="booking-heading">
          <div><h2>${escapeHtml(details.event.title)}</h2><p>${formatEventDate(details.event.startsAt)} · ${escapeHtml(details.event.venue)}</p></div>
          <span class="booking-price">${currency.format(details.event.price)}<small> / seat</small></span>
        </div>
        <p class="detail-description">${escapeHtml(details.event.description)}</p>
        <p class="screen-label">SELECT YOUR SEATS</p>
        <div class="screen-curve"></div><div class="screen-label">STAGE / SCREEN</div>
        <div class="seat-grid">${seats}</div>
        <div class="seat-legend">
          <span class="legend-item"><i class="legend-box"></i>Available</span>
          <span class="legend-item"><i class="legend-box chosen"></i>Selected</span>
          <span class="legend-item"><i class="legend-box taken"></i>Booked</span>
        </div>
        <form class="booking-form" id="booking-form">
          <label class="field">Your name<input name="customerName" autocomplete="name" maxlength="100" required placeholder="Alex Morgan"></label>
          <label class="field">Email for your tickets<input name="customerEmail" type="email" autocomplete="email" maxlength="254" required placeholder="alex@example.com"></label>
        </form>
        <div class="booking-footer">
          <div><div class="total-label">TOTAL · <span id="selected-count">0 seats</span></div><div class="total-amount" id="booking-total">${currency.format(0)}</div></div>
          <button class="button button-primary booking-submit" id="booking-submit" type="submit" form="booking-form" disabled>Select your seats</button>
        </div>
      </div>`;

    bookingContent.querySelectorAll(".seat:not(:disabled)").forEach((seat) => {
      seat.addEventListener("click", () => {
        const label = seat.dataset.seat;
        if (state.selectedSeats.has(label)) {
          state.selectedSeats.delete(label);
          seat.classList.remove("selected");
        } else if (state.selectedSeats.size < 8) {
          state.selectedSeats.add(label);
          seat.classList.add("selected");
        } else {
          showToast("You can book up to 8 seats at a time.", true);
        }
        bookingContent.querySelector("#selected-count").textContent =
          `${state.selectedSeats.size} ${state.selectedSeats.size === 1 ? "seat" : "seats"}`;
        updateBookingTotal();
      });
    });
    bookingContent.querySelector("#booking-form").addEventListener("submit", submitBooking);
    bookingDialog.showModal();
  } catch (error) {
    showToast(error.message, true);
  }
}

async function submitBooking(event) {
  event.preventDefault();
  const form = event.currentTarget;
  if (!form.reportValidity() || state.selectedSeats.size === 0) return;
  const button = bookingContent.querySelector("#booking-submit");
  button.disabled = true;
  button.textContent = "Reserving...";
  const formData = new FormData(form);
  try {
    const response = await fetch("/api/bookings", {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        eventId: state.currentEvent.id,
        customerName: formData.get("customerName"),
        customerEmail: formData.get("customerEmail"),
        seats: [...state.selectedSeats],
      }),
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.detail || result.message || "Booking failed. Please try again.");
    state.currentHold = result;
    state.paymentOutcome = true;
    renderPayment(result);
    await loadEvents();
  } catch (error) {
    button.disabled = false;
    button.textContent = "Try booking again";
    showToast(error.message, true);
  }
}

function renderPayment(hold, message = "") {
  state.currentHold = hold;
  if (state.holdTimer) window.clearInterval(state.holdTimer);
  const paymentFailed = hold.status === "PAYMENT_FAILED";
  bookingContent.innerHTML = `
    <div class="checkout-body">
      <p class="checkout-kicker">STEP 2 OF 2 · SECURE CHECKOUT</p>
      <h2>Make it official.</h2>
      <p class="checkout-subtitle">Your seats are on hold while you complete checkout. This demo uses a mock gateway and will not charge you.</p>
      <div class="hold-clock">◷ <span>Seat hold expires in</span> <strong id="hold-countdown">05:00</strong></div>
      <div class="checkout-layout">
        <section class="checkout-card">
          <h3>Payment method</h3>
          <div class="mock-warning"><span>ⓘ</span><span><b>Demo checkout</b><br>No card details are collected. Choose an outcome to test the flow.</span></div>
          <div class="mock-options">
            <button type="button" class="mock-option ${state.paymentOutcome ? "active" : ""}" data-outcome="success">✓ Simulate success</button>
            <button type="button" class="mock-option ${state.paymentOutcome ? "" : "active"}" data-outcome="failure">↗ Simulate decline</button>
          </div>
          ${message ? `<p class="payment-error" role="alert">${escapeHtml(message)}</p>` : ""}
          <button class="button button-primary" id="pay-button" type="button">Pay ${currency.format(hold.totalAmount)} <span aria-hidden="true">↗</span></button>
        </section>
        <aside class="checkout-card">
          <h3>Order summary</h3>
          <div class="checkout-row"><span>Event</span><strong>${escapeHtml(hold.eventTitle)}</strong></div>
          <div class="checkout-row"><span>Seats</span><strong>${hold.seats.map(escapeHtml).join(", ")}</strong></div>
          <div class="checkout-row"><span>Booked for</span><strong>${escapeHtml(hold.customerName)}</strong></div>
          <div class="checkout-row"><span>Tickets</span><strong>${hold.seats.length} × ${currency.format(hold.totalAmount / hold.seats.length)}</strong></div>
          <div class="checkout-row total"><span>Total</span><strong>${currency.format(hold.totalAmount)}</strong></div>
        </aside>
      </div>
    </div>`;
  bookingContent.querySelectorAll(".mock-option").forEach((option) => {
    option.addEventListener("click", () => {
      state.paymentOutcome = option.dataset.outcome === "success";
      bookingContent.querySelectorAll(".mock-option").forEach((item) =>
        item.classList.toggle("active", item === option));
    });
  });
  bookingContent.querySelector("#pay-button").addEventListener("click", processMockPayment);
  updateHoldCountdown();
  state.holdTimer = window.setInterval(updateHoldCountdown, 1000);
}

function updateHoldCountdown() {
  const countdown = bookingContent.querySelector("#hold-countdown");
  if (!countdown || !state.currentHold?.holdExpiresAt) return;
  const remaining = Math.max(0, Math.floor((new Date(state.currentHold.holdExpiresAt) - Date.now()) / 1000));
  const minutes = String(Math.floor(remaining / 60)).padStart(2, "0");
  const seconds = String(remaining % 60).padStart(2, "0");
  countdown.textContent = `${minutes}:${seconds}`;
  if (remaining === 0) {
    const payButton = bookingContent.querySelector("#pay-button");
    if (payButton) {
      payButton.disabled = true;
      payButton.textContent = "Seat hold expired";
    }
    if (!bookingContent.querySelector(".payment-error")) {
      bookingContent.querySelector(".checkout-card").insertAdjacentHTML(
        "beforeend", '<p class="payment-error" role="alert">Your hold expired. Close this window and select your seats again.</p>');
    }
  }
}

async function processMockPayment() {
  const button = bookingContent.querySelector("#pay-button");
  button.disabled = true;
  button.textContent = "Processing...";
  try {
    const response = await fetch(`/api/bookings/${state.currentHold.bookingId}/mock-payment`, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({ simulateSuccess: state.paymentOutcome }),
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.detail || result.message || "Payment could not be processed.");
    if (result.status === "CONFIRMED") {
      if (state.holdTimer) window.clearInterval(state.holdTimer);
      renderTicket({ ...result, customerName: state.currentHold.customerName,
        customerEmail: state.currentHold.customerEmail, startsAt: state.currentEvent.startsAt,
        venue: state.currentEvent.venue });
      await loadEvents();
      return;
    }
    if (result.status === "EXPIRED") {
      if (state.holdTimer) window.clearInterval(state.holdTimer);
      bookingContent.innerHTML = `<div class="confirmation"><div class="confirmation-mark">!</div><p class="section-kicker">HOLD EXPIRED</p><h2>Those seats got away.</h2><p>Your seat hold expired before checkout completed. Please select seats again.</p><button class="button button-primary" id="close-expired">Back to events</button></div>`;
      bookingContent.querySelector("#close-expired").addEventListener("click", () => bookingDialog.close());
      await loadEvents();
      return;
    }
    renderPayment(state.currentHold, "The mock gateway declined this attempt. Your seats remain on hold; try success or retry before the timer ends.");
  } catch (error) {
    button.disabled = false;
    button.textContent = `Pay ${currency.format(state.currentHold.totalAmount)}`;
    showToast(error.message, true);
  }
}

function renderTicket(booking) {
  const firstName = (booking.customerName || "there").trim().split(/\s+/)[0];
  bookingContent.innerHTML = `
    <div class="confirmation">
      <div class="confirmation-mark">✓</div>
      <p class="section-kicker">BOOKING CONFIRMED</p><h2>You're all set, ${escapeHtml(firstName)}.</h2>
      <p>Your tickets are ready. Keep this booking reference handy at the venue.</p>
      <article class="ticket">
        <div class="ticket-brand">SHOWTIME · ADMIT ONE</div>
        <h3 class="ticket-title">${escapeHtml(booking.eventTitle)}</h3>
        <div class="ticket-details">${formatEventDate(booking.startsAt)}<br>${escapeHtml(booking.venue)}<br>Seats ${booking.seats.map(escapeHtml).join(", ")}<br>${escapeHtml(booking.customerEmail || "")}</div>
        <div class="ticket-code">BOOKING #${booking.bookingId}<br>PAYMENT ${escapeHtml(booking.paymentReference || "MOCK-CONFIRMED")}</div>
      </article>
      <button class="button button-primary" id="print-ticket" type="button">Print tickets <span aria-hidden="true">↗</span></button>
      <button class="print-button" id="close-ticket" type="button">Back to events</button>
    </div>`;
  bookingContent.querySelector("#print-ticket").addEventListener("click", () => window.print());
  bookingContent.querySelector("#close-ticket").addEventListener("click", () => bookingDialog.close());
}

async function showBookingHistory() {
  try {
    const response = await fetch("/api/bookings/mine");
    if (response.status === 401) {
      showToast("Sign in to view bookings on your account.", true);
      openAccountDialog();
      return;
    }
    const bookings = await response.json();
    if (!response.ok) throw new Error(bookings.detail || "Could not load booking history.");
    renderBookingHistory(bookings);
    historyDialog.showModal();
  } catch (error) {
    showToast(error.message, true);
  }
}

function renderBookingHistory(bookings) {
  historyContent.innerHTML = `
    <div class="history-body">
      <p class="section-kicker">YOUR SHOWTIME</p><h2 class="history-heading">Your bookings</h2>
      ${bookings.length ? `<div class="history-list">${bookings.map((booking) => {
        const status = booking.status.toLowerCase();
        const canResume = ["RESERVED", "PAYMENT_FAILED"].includes(booking.status)
          && booking.holdExpiresAt && new Date(booking.holdExpiresAt) > new Date();
        return `<article class="history-card">
          <div class="history-image" style="background-image:url('${booking.imageUrl}')"></div>
          <div><h3>${escapeHtml(booking.eventTitle)}</h3>
            <div class="history-meta">${formatEventDate(booking.startsAt)} · ${escapeHtml(booking.venue)}<br>
              Seats ${booking.seats.map(escapeHtml).join(", ")} · ${currency.format(booking.totalAmount)}<br>
              <span class="status-badge ${status}">${escapeHtml(booking.status.replace("_", " "))}</span>
            </div>
          </div>
          <div class="history-actions">
            ${canResume ? `<button type="button" data-resume="${booking.bookingId}">Resume checkout</button>` : ""}
            ${booking.status === "CONFIRMED" ? `<button type="button" data-print="${booking.bookingId}">View ticket</button>` : ""}
          </div>
        </article>`;
      }).join("")}</div>` : '<div class="empty-state">No bookings yet. Find a moment worth showing up for.</div>'}
    </div>`;
  historyContent.querySelectorAll("[data-resume]").forEach((button) => {
    button.addEventListener("click", () => {
      const booking = bookings.find((item) => item.bookingId === Number(button.dataset.resume));
      historyDialog.close();
      state.currentEvent = {
        title: booking.eventTitle, startsAt: booking.startsAt, venue: booking.venue,
        imageUrl: booking.imageUrl, price: booking.totalAmount / booking.seats.length,
      };
      renderPayment({
        bookingId: booking.bookingId, eventTitle: booking.eventTitle, seats: booking.seats,
        totalAmount: booking.totalAmount, customerName: state.accountEmail,
        customerEmail: state.accountEmail, holdExpiresAt: booking.holdExpiresAt,
        status: booking.status,
      });
      bookingDialog.showModal();
    });
  });
  historyContent.querySelectorAll("[data-print]").forEach((button) => {
    button.addEventListener("click", () => {
      const booking = bookings.find((item) => item.bookingId === Number(button.dataset.print));
      historyDialog.close();
      renderTicket({ ...booking, customerName: state.accountEmail });
      bookingDialog.showModal();
    });
  });
}

function openAccountDialog() {
  state.accountMode = "login";
  renderAccountForm();
  accountDialog.showModal();
}

function renderAccountForm() {
  const signingUp = state.accountMode === "signup";
  accountContent.innerHTML = `
    <p class="section-kicker">YOUR SHOWTIME ACCOUNT</p>
    <h2 class="account-title">${signingUp ? "Join the good times." : "Welcome back."}</h2>
    <p class="account-copy">${signingUp ? "Create an account to keep your plans all in one place." : "Sign in to pick up right where you left off."}</p>
    <form class="account-form" id="account-form">
      <label class="field">Email<input name="email" type="email" autocomplete="email" required placeholder="you@example.com"></label>
      <label class="field">Password<input name="password" type="password" autocomplete="${signingUp ? "new-password" : "current-password"}" minlength="${signingUp ? "8" : "1"}" maxlength="72" required placeholder="${signingUp ? "At least 8 characters" : "Your password"}"></label>
      <button class="button button-primary" type="submit">${signingUp ? "Create account" : "Sign in"} <span aria-hidden="true">↗</span></button>
    </form>
    <div class="account-toggle">${signingUp ? "Already have an account?" : "New to Showtime?"} <button type="button" id="account-toggle">${signingUp ? "Sign in" : "Create account"}</button></div>`;
  accountContent.querySelector("#account-toggle").addEventListener("click", () => {
    state.accountMode = signingUp ? "login" : "signup";
    renderAccountForm();
  });
  accountContent.querySelector("#account-form").addEventListener("submit", submitAccountForm);
}

async function submitAccountForm(event) {
  event.preventDefault();
  const form = event.currentTarget;
  const formData = new FormData(form);
  const signingUp = state.accountMode === "signup";
  const endpoint = signingUp ? "/api/auth/signup" : "/api/auth/login";
  try {
    const response = await fetch(endpoint, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify({
        email: formData.get("email"),
        password: formData.get("password"),
      }),
    });
    const result = await response.json();
    if (!response.ok) throw new Error(result.detail || result.message || "Could not sign in.");
    accountDialog.close();
    if (!signingUp) {
      state.accountEmail = result.email;
      updateAccountButton();
    }
    showToast(signingUp ? "Your account is ready. Sign in to continue." : "You’re signed in.");
  } catch (error) {
    showToast(error.message, true);
  }
}

function updateAccountButton() {
  const button = document.querySelector("#sign-in-button");
  button.textContent = state.accountEmail ? state.accountEmail[0].toUpperCase() : "A";
  button.setAttribute("aria-label", state.accountEmail ? `Signed in as ${state.accountEmail}; sign out` : "Sign in");
}

async function handleAccountButton() {
  if (!state.accountEmail) {
    openAccountDialog();
    return;
  }
  try {
    const response = await fetch("/api/auth/logout", { method: "POST" });
    if (!response.ok) throw new Error("Could not sign out.");
    state.accountEmail = null;
    updateAccountButton();
    showToast("You’re signed out.");
  } catch (error) {
    showToast(error.message, true);
  }
}

async function restoreAccountSession() {
  try {
    const response = await fetch("/api/auth/me");
    if (!response.ok) return;
    const account = await response.json();
    state.accountEmail = account.email;
    updateAccountButton();
  } catch {
    showToast("Could not check your saved account session.", true);
  }
}

document.querySelector("#categories").addEventListener("click", (event) => {
  const button = event.target.closest(".category");
  if (!button) return;
  document.querySelectorAll(".category").forEach((item) => item.classList.remove("active"));
  button.classList.add("active");
  state.category = button.dataset.category;
  renderEvents();
});
document.querySelector("#search-input").addEventListener("input", (event) => {
  state.search = event.target.value;
  renderEvents();
});
document.querySelector("#city-select").addEventListener("change", (event) => {
  state.city = event.target.value;
  renderEvents();
});
document.querySelector("#date-filters").addEventListener("click", (event) => {
  const button = event.target.closest(".date-filter");
  if (!button) return;
  state.dateFilter = button.dataset.date;
  document.querySelectorAll(".date-filter").forEach((item) =>
    item.classList.toggle("active", item === button));
  renderEvents();
});
document.querySelector("#sort-select").addEventListener("change", (event) => {
  state.sort = event.target.value;
  renderEvents();
});
document.querySelector("#explore-button").addEventListener("click", () =>
  document.querySelector("#events-section").scrollIntoView({ behavior: "smooth" }));
document.querySelector("#banner-explore").addEventListener("click", () =>
  document.querySelector("#events-section").scrollIntoView({ behavior: "smooth" }));
document.querySelector("#view-all-button").addEventListener("click", () => {
  state.category = "All";
  state.search = "";
  state.dateFilter = "all";
  state.city = "All cities";
  document.querySelector("#city-select").value = state.city;
  document.querySelector("#search-input").value = "";
  document.querySelectorAll(".category").forEach((item) => item.classList.toggle("active", item.dataset.category === "All"));
  document.querySelectorAll(".date-filter").forEach((item) => item.classList.toggle("active", item.dataset.date === "all"));
  renderEvents();
});
document.querySelector("#sign-in-button").addEventListener("click", handleAccountButton);
document.querySelector("#my-bookings-button").addEventListener("click", showBookingHistory);
document.querySelector("#close-dialog").addEventListener("click", () => bookingDialog.close());
document.querySelector("#close-account").addEventListener("click", () => accountDialog.close());
document.querySelector("#close-history").addEventListener("click", () => historyDialog.close());
bookingDialog.addEventListener("close", () => {
  if (state.holdTimer) window.clearInterval(state.holdTimer);
  state.holdTimer = null;
});
document.addEventListener("keydown", (event) => {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") {
    event.preventDefault();
    document.querySelector("#search-input").focus();
  }
});

loadEvents();
restoreAccountSession();
