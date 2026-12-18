const state = {
  events: [],
  category: "All",
  city: "Mumbai",
  search: "",
  selectedSeats: new Set(),
  currentEvent: null,
  accountMode: "login",
};

const eventGrid = document.querySelector("#event-grid");
const bookingDialog = document.querySelector("#booking-dialog");
const bookingContent = document.querySelector("#booking-content");
const accountDialog = document.querySelector("#account-dialog");
const accountContent = document.querySelector("#account-content");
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
  return `
    <article class="event-card" tabindex="0" role="button" aria-label="Book ${event.title}" data-event-id="${event.id}">
      <div class="event-image" style="background-image:url('${event.imageUrl}')">
        <span class="event-tag">${event.category}</span><span class="event-date">${date}</span>
      </div>
      <div class="event-info">
        <h3 title="${event.title}">${event.title}</h3>
        <div class="event-venue">${event.venue} · ${event.city}</div>
        <div class="event-meta">
          <span class="event-price">${currency.format(event.price)} <small>onwards</small></span>
          <span class="availability ${availability}">${availabilityLabel}</span>
        </div>
      </div>
    </article>`;
}

function renderEvents() {
  const query = state.search.trim().toLowerCase();
  const filtered = state.events.filter((event) => {
    const matchesCategory = state.category === "All" || event.category === state.category;
    const matchesCity = state.city === "All cities" || event.city === state.city;
    const matchesSearch = !query || [event.title, event.category, event.venue, event.city]
      .some((value) => value.toLowerCase().includes(query));
    return matchesCategory && matchesCity && matchesSearch;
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
          <div><h2>${details.event.title}</h2><p>${formatEventDate(details.event.startsAt)} · ${details.event.venue}</p></div>
          <span class="booking-price">${currency.format(details.event.price)}<small> / seat</small></span>
        </div>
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
    bookingContent.innerHTML = `
      <div class="confirmation">
        <div class="confirmation-mark">✓</div>
        <p class="section-kicker">YOU’RE ON THE LIST</p><h2>It’s a date, ${escapeHtml(result.customerName.split(" ")[0])}.</h2>
        <p>Your plans are official. We’ve saved your seats and sent the details to<br><strong>${escapeHtml(result.customerEmail)}</strong>.</p>
        <div class="confirmation-ticket"><strong>${escapeHtml(result.eventTitle)}</strong><br>${formatEventDate(state.currentEvent.startsAt)}<br>Seats ${result.seats.map(escapeHtml).join(", ")} · ${currency.format(result.totalAmount)}<br>Booking #${result.bookingId}</div>
        <button class="button button-primary" id="done-booking">Back to events <span aria-hidden="true">↗</span></button>
      </div>`;
    bookingContent.querySelector("#done-booking").addEventListener("click", () => bookingDialog.close());
    await loadEvents();
  } catch (error) {
    button.disabled = false;
    button.textContent = "Try booking again";
    showToast(error.message, true);
  }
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
    if (!signingUp) document.querySelector("#sign-in-button").textContent = "✓";
    showToast(signingUp ? "Your account is ready. Sign in to continue." : "You’re signed in.");
  } catch (error) {
    showToast(error.message, true);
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
document.querySelector("#location-button").addEventListener("click", () => {
  const cities = ["Mumbai", "Bengaluru", "All cities"];
  const next = cities[(cities.indexOf(state.city) + 1) % cities.length];
  state.city = next;
  document.querySelector("#current-city").textContent = next === "All cities" ? "All cities" : next;
  renderEvents();
});
document.querySelector("#explore-button").addEventListener("click", () =>
  document.querySelector("#events-section").scrollIntoView({ behavior: "smooth" }));
document.querySelector("#banner-explore").addEventListener("click", () =>
  document.querySelector("#events-section").scrollIntoView({ behavior: "smooth" }));
document.querySelector("#view-all-button").addEventListener("click", () => {
  state.category = "All";
  state.search = "";
  document.querySelector("#search-input").value = "";
  document.querySelectorAll(".category").forEach((item) => item.classList.toggle("active", item.dataset.category === "All"));
  renderEvents();
});
document.querySelector("#sign-in-button").addEventListener("click", openAccountDialog);
document.querySelector("#close-dialog").addEventListener("click", () => bookingDialog.close());
document.querySelector("#close-account").addEventListener("click", () => accountDialog.close());
document.addEventListener("keydown", (event) => {
  if ((event.metaKey || event.ctrlKey) && event.key.toLowerCase() === "k") {
    event.preventDefault();
    document.querySelector("#search-input").focus();
  }
});

loadEvents();
