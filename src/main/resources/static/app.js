const API = {
    login: '/users/login',
    authConfig: '/auth/config',
    google: '/auth/google',
    register: '/users/create',
    rooms: '/rooms',
    createRoom: '/rooms/create',
    availableRooms: (start, end) => `/rooms/available?startDateTime=${encodeURIComponent(start)}&endDateTime=${encodeURIComponent(end)}`,
    searchReservations: (roomNumber, date) => `/reservation/search?roomNumber=${encodeURIComponent(roomNumber)}&date=${encodeURIComponent(date)}`,
    createReservation: '/reservation/create',
    myReservations: '/reservation/user',
    deleteReservation: '/reservation/delete'
};

const pages = { home: 'Overview', rooms: 'Rooms', schedule: 'Room schedule', bookings: 'My bookings' };
const openingHour = 8;
const closingHour = 19;
const userKey = 'gather.user';
const modal = document.querySelector('#auth-modal');
const bookingModal = document.querySelector('#booking-modal');
const confirmModal = document.querySelector('#confirm-modal');
const roomModal = document.querySelector('#room-modal');
const roomForm = document.querySelector('#room-form');
const authForm = document.querySelector('#auth-form');
const authMessage = document.querySelector('#auth-message');
const scheduleForm = document.querySelector('#schedule-form');
const bookingForm = document.querySelector('#booking-form');
const roomFilters = document.querySelector('#room-filters');
const results = document.querySelector('#schedule-results');
const scheduleStart = results.innerHTML; // the empty state from the page, restored on sign out
const roomResults = document.querySelector('#rooms-results');
const bookingResults = document.querySelector('#bookings-results');
const scheduleRoom = document.querySelector('#schedule-room');
const bookingDate = document.querySelector('#booking-date');
const bookingStart = document.querySelector('#booking-start');
const bookingEnd = document.querySelector('#booking-end');
const bookingMessage = document.querySelector('#booking-message');
const roomList = document.querySelector('#room-list');
let authMode = 'login';
let bookingAfterLogin = null;
let toastTimer;
let rooms = [];
let availabilityRequest = 0;
let scheduleRequest = 0;

function createElement(tag, className, text) {
    const element = document.createElement(tag);
    element.className = className;
    if (text !== undefined) element.textContent = text;
    return element;
}

function tokenExpired(token) {
    try {
        return JSON.parse(atob(token.split('.')[1].replace(/-/g, '+').replace(/_/g, '/'))).exp * 1000 <= Date.now();
    } catch (error) {
        return true;
    }
}

// The session is the user plus the JWT the server issued. A stored session without a valid token counts as signed out.
function getUser() {
    try {
        const user = JSON.parse(localStorage.getItem(userKey) || 'null');
        if (user && tokenExpired(user.token)) {
            localStorage.removeItem(userKey);
            return null;
        }
        return user;
    } catch (error) {
        localStorage.removeItem(userKey);
        return null;
    }
}

function signOut() {
    localStorage.removeItem(userKey);
    updateUserUI();
    results.innerHTML = scheduleStart;
    document.querySelector('#results-title').textContent = 'Room schedule';
    document.querySelector('#results-date').textContent = '';
    showPage();
}

function expireSession() {
    signOut();
    openAuth('login');
    authMessage.textContent = 'Your session expired. Please sign in again.';
}

function updateUserUI() {
    const user = getUser();
    document.querySelector('#user-name').textContent = user ? user.name : 'Guest';
    document.querySelector('#user-email').textContent = user ? user.email : 'Sign in to get started';
    document.querySelector('#user-avatar').textContent = user?.name?.trim()?.[0]?.toUpperCase() || 'G';
    document.querySelector('#profile-button').setAttribute('aria-label', user ? `${user.name}, sign out` : 'Sign in');
}

function showPage() {
    const hash = location.hash.slice(1);
    const page = Object.hasOwn(pages, hash) ? hash : 'home';
    document.querySelectorAll('.page-section').forEach((section) => section.classList.toggle('active', section.id === `${page}-page`));
    document.querySelectorAll('.nav-link').forEach((link) => {
        const active = link.dataset.page === page;
        link.classList.toggle('active', active);
        link.setAttribute('aria-current', active ? 'page' : 'false');
    });
    document.querySelector('#page-title').textContent = pages[page];
    if (page === 'rooms') showRooms();
    if (page === 'schedule') loadRooms().catch((error) => showMessage(results, error.message, true));
    if (page === 'bookings') loadBookings();
}

// The hash keeps the page across refreshes and makes the browser's back button work.
function setPage(page) {
    if (location.hash === `#${page}`) showPage();
    else location.hash = page;
}

function showToast(message) {
    const toast = document.querySelector('#toast');
    toast.textContent = message;
    toast.classList.add('visible');
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => toast.classList.remove('visible'), 3600);
}

function openAuth(mode = 'login') {
    setAuthMode(mode);
    if (!modal.open) modal.showModal();
    document.querySelector(mode === 'register' ? '#auth-name' : '#auth-email').focus();
}

function confirmAction(title, text, label) {
    document.querySelector('#confirm-title').textContent = title;
    document.querySelector('#confirm-text').textContent = text;
    document.querySelector('#confirm-accept').textContent = label;
    confirmModal.returnValue = '';
    confirmModal.showModal();
    return new Promise((resolve) => {
        confirmModal.addEventListener('close', () => resolve(confirmModal.returnValue === 'confirm'), { once: true });
    });
}

function localDateValue(date) {
    const year = date.getUTCFullYear();
    const month = String(date.getUTCMonth() + 1).padStart(2, '0');
    const day = String(date.getUTCDate()).padStart(2, '0');
    return `${year}-${month}-${day}`;
}

function hourValue(hour) {
    return `${String(hour).padStart(2, '0')}:00`;
}

function fillHours(select, from, to) {
    for (let hour = from; hour <= to; hour++) {
        select.add(new Option(formatTime(`2000-01-01T${hourValue(hour)}:00`), hourValue(hour)));
    }
}

function nextAvailableStart() {
    const start = new Date();
    start.setUTCMinutes(0, 0, 0);
    start.setUTCHours(start.getUTCHours() + 1);
    if (start.getUTCHours() >= closingHour) {
        start.setUTCDate(start.getUTCDate() + 1);
        start.setUTCHours(openingHour);
    }
    if (start.getUTCHours() < openingHour) start.setUTCHours(openingHour);
    return start;
}

function syncEndOptions() {
    const start = parseInt(bookingStart.value, 10);
    [...bookingEnd.options].forEach((option) => { option.disabled = parseInt(option.value, 10) <= start; });
    if (parseInt(bookingEnd.value, 10) <= start) bookingEnd.value = hourValue(start + 1);
}

function openBooking(preset = {}) {
    const user = getUser();
    if (!user) {
        openAuth('login');
        bookingAfterLogin = preset;
        return;
    }
    const start = nextAvailableStart();
    const startHour = preset.startHour ?? start.getUTCHours();
    bookingDate.min = localDateValue(new Date());
    bookingDate.value = preset.date || localDateValue(start);
    bookingStart.value = hourValue(startHour);
    bookingEnd.value = hourValue(startHour + 1);
    syncEndOptions();
    document.querySelector('#booking-subtitle').textContent = `Booking for ${user.name}.`;
    roomList.replaceChildren();
    bookingModal.showModal();
    bookingDate.focus();
    loadAvailableRooms(preset.roomNumber);
}

async function loadAvailableRooms(preferredRoom = new FormData(bookingForm).get('roomNumber')) {
    const current = ++availabilityRequest;
    const date = bookingDate.value;
    bookingMessage.textContent = '';
    if (!date) return;
    if (new Date(`${date}T${bookingStart.value}:00Z`) < new Date()) {
        showMessage(roomList, 'Choose a time in the future to see the available rooms.');
        return;
    }
    if (!roomList.children.length) showMessage(roomList, 'Looking for available rooms…');
    try {
        const available = await request(API.availableRooms(`${date}T${bookingStart.value}:00`, `${date}T${bookingEnd.value}:00`));
        if (current !== availabilityRequest) return;
        roomList.replaceChildren();
        available.sort((a, b) => a.roomNumber - b.roomNumber).forEach((room) => {
            const row = createElement('label', 'meeting-row');
            const radio = createElement('input', '');
            radio.type = 'radio';
            radio.name = 'roomNumber';
            radio.value = room.roomNumber;
            radio.required = true;
            radio.checked = room.roomNumber === Number(preferredRoom);
            row.append(radio, createElement('span', '', `Room ${room.roomNumber}`), createElement('span', 'meeting-pill', roomDetails(room)));
            roomList.append(row);
        });
        if (!available.length) showMessage(roomList, 'No rooms are free at this time. Try another date or time.');
        else if (preferredRoom && !roomList.querySelector(':checked')) bookingMessage.textContent = `Room ${preferredRoom} is taken at this time. Choose another room or time.`;
    } catch (error) {
        if (current === availabilityRequest) showMessage(roomList, error.message, true);
    }
}

function roomDetails(room) {
    return `${room.capacity} people${room.hasProjector ? ' · Projector' : ''}`;
}

function setAuthMode(mode) {
    authMode = mode;
    const registering = mode === 'register';
    document.querySelector('#name-field').hidden = !registering;
    document.querySelector('#auth-name').required = registering;
    document.querySelector('#auth-password').autocomplete = registering ? 'new-password' : 'current-password';
    document.querySelector('#auth-password').minLength = registering ? 8 : 0;
    document.querySelector('#auth-password').placeholder = registering ? 'At least 8 characters' : 'Your password';
    document.querySelector('#auth-title').textContent = registering ? 'A good place to start.' : 'Welcome back.';
    document.querySelector('#auth-subtitle').textContent = registering ? 'Create your account and bring your team together.' : 'Sign in to book a room with your team.';
    document.querySelector('#auth-submit').innerHTML = `${registering ? 'Create account' : 'Sign in'} <span aria-hidden="true">→</span>`;
    document.querySelector('#login-tab').classList.toggle('active', !registering);
    document.querySelector('#register-tab').classList.toggle('active', registering);
    document.querySelector('#login-tab').setAttribute('aria-selected', String(!registering));
    document.querySelector('#register-tab').setAttribute('aria-selected', String(registering));
    authMessage.textContent = '';
}

function finishLogin({ token, user }) {
    if (!token || !user || user.id == null || !user.name || !user.email) {
        throw new Error('The server returned an incomplete user profile.');
    }
    localStorage.setItem(userKey, JSON.stringify({ ...user, token }));
    const preset = bookingAfterLogin;
    authForm.reset();
    modal.close();
    updateUserUI();
    showPage();
    if (preset) openBooking(preset);
    else showToast(`Welcome, ${user.name}!`);
}

// Google sign-in is optional: the server only reports a client id when it is configured, and without it the email form is all there is.
async function setupGoogle() {
    try {
        const { googleClientId } = await request(API.authConfig, { public: true });
        if (!googleClientId) return;
        await new Promise((resolve, reject) => {
            const script = document.createElement('script');
            script.src = 'https://accounts.google.com/gsi/client';
            script.onload = resolve;
            script.onerror = reject;
            document.head.append(script);
        });
        google.accounts.id.initialize({
            client_id: googleClientId,
            callback: async ({ credential }) => {
                try {
                    finishLogin(await request(API.google, { method: 'POST', body: JSON.stringify({ credential }), public: true }));
                } catch (error) {
                    authMessage.textContent = error.message;
                }
            }
        });
        google.accounts.id.renderButton(document.querySelector('#google-button'), { theme: 'outline', size: 'large', text: 'continue_with', width: 340 });
        document.querySelector('#google-login').hidden = false;
    } catch (error) {
        // the page keeps working without Google
    }
}

function setLoading(form, loading, label) {
    const button = form.querySelector('button[type="submit"]');
    if (!button) return;
    if (loading) {
        button.dataset.originalLabel = button.innerHTML;
        button.disabled = true;
        button.textContent = label;
    } else {
        button.disabled = false;
        if (button.dataset.originalLabel) {
            button.innerHTML = button.dataset.originalLabel;
            delete button.dataset.originalLabel;
        }
    }
}

// Requests carry the token, except the public ones (sign in, register): an expired token would make the server refuse even those.
async function request(url, options = {}) {
    const { public: isPublic, ...fetchOptions } = options;
    const token = isPublic ? null : getUser()?.token;
    let response;
    try {
        response = await fetch(url, {
            ...fetchOptions,
            headers: { 'Content-Type': 'application/json', ...(token && { Authorization: `Bearer ${token}` }), ...fetchOptions.headers }
        });
    } catch (error) {
        throw new Error('Could not reach the server. Check that the application is running and try again.');
    }

    if (!response.ok) {
        if (response.status === 401 && token) expireSession();
        let detail = `Request failed (${response.status}).`;
        try {
            const body = await response.json();
            detail = body.detail || body.message || detail;
        } catch (error) {
            // Keep the HTTP status message when the server does not return JSON.
        }
        throw new Error(detail);
    }

    if (response.status === 204 || response.headers.get('content-length') === '0') return null;
    const text = await response.text();
    return text ? JSON.parse(text) : null;
}

function formatTime(value) {
    return new Intl.DateTimeFormat('en', { hour: 'numeric', minute: '2-digit', timeZone: 'UTC' }).format(new Date(`${value}Z`));
}

function formatDate(date) {
    return new Intl.DateTimeFormat('en', { weekday: 'short', month: 'short', day: 'numeric', timeZone: 'UTC' }).format(new Date(`${date}T12:00:00Z`));
}

function createMeetingRow(time, title, subtitle, action) {
    const row = createElement('article', 'meeting-row');
    const details = createElement('span', 'meeting-details');
    details.append(createElement('strong', '', title), createElement('span', '', subtitle));
    row.append(createElement('span', 'meeting-time', time), details, action);
    return row;
}

function createButton(className, label, onClick) {
    const button = createElement('button', className, label);
    button.type = 'button';
    button.addEventListener('click', onClick);
    return button;
}

function createEmptyState(icon, title, text) {
    const empty = createElement('div', 'empty-state');
    empty.append(createElement('span', 'empty-icon', icon), createElement('strong', '', title), createElement('span', '', text));
    return empty;
}

function findFreeSlots(reservations, date) {
    const firstStart = nextAvailableStart();
    const firstDate = localDateValue(firstStart);
    if (date < firstDate) return [];
    const slots = [];
    let cursor = date === firstDate ? firstStart.getUTCHours() : openingHour;
    reservations.forEach((meeting) => {
        const start = Number(meeting.startTime.slice(11, 13));
        if (start > cursor) slots.push({ start: cursor, end: start });
        cursor = Math.max(cursor, Number(meeting.endTime.slice(11, 13)));
    });
    if (cursor < closingHour) slots.push({ start: cursor, end: closingHour });
    return slots;
}

function displaySchedule(reservations, room, date) {
    results.replaceChildren();
    document.querySelector('#results-title').textContent = `Room ${room.roomNumber}`;
    document.querySelector('#results-date').textContent = formatDate(date);

    const summary = createElement('div', 'room-summary');
    [['CAPACITY', `${room.capacity} people`], ['PROJECTOR', room.hasProjector ? 'Available' : 'Not available']].forEach(([label, value]) => {
        const item = createElement('span', '');
        item.append(createElement('small', '', label), createElement('strong', '', value));
        summary.append(item);
    });
    results.append(summary);

    reservations.sort((a, b) => a.startTime.localeCompare(b.startTime));
    const rows = reservations.map((meeting) => ({
        startTime: meeting.startTime,
        row: createMeetingRow(
            `${formatTime(meeting.startTime)} – ${formatTime(meeting.endTime)}`,
            meeting.userName ? `${meeting.userName}’s meeting` : 'Reserved meeting',
            `Room ${meeting.roomNumber}`,
            createElement('span', 'meeting-pill', 'Booked')
        )
    }));
    findFreeSlots(reservations, date).forEach((slot) => {
        const startTime = `${date}T${hourValue(slot.start)}:00`;
        const row = createMeetingRow(
            `${formatTime(startTime)} – ${formatTime(`${date}T${hourValue(slot.end)}:00`)}`,
            'Free',
            'Available to book',
            createButton('button button-small', 'Book', () => openBooking({ roomNumber: room.roomNumber, date, startHour: slot.start }))
        );
        row.classList.add('free');
        rows.push({ startTime, row });
    });

    if (!rows.length) {
        results.append(createEmptyState('✓', 'Nothing to show', 'There are no meetings or bookable times left on this date.'));
        return;
    }
    rows.sort((a, b) => a.startTime.localeCompare(b.startTime));
    results.append(...rows.map(({ row }) => row));
}

function showMessage(container, message, isError = false) {
    container.replaceChildren(createElement('div', `results-message${isError ? ' error' : ''}`, message));
}

async function loadRooms() {
    rooms = (await request(API.rooms)).sort((a, b) => a.roomNumber - b.roomNumber);
    const selected = scheduleRoom.value;
    scheduleRoom.replaceChildren(new Option('Choose a room', ''), ...rooms.map((room) => new Option(`Room ${room.roomNumber} · ${roomDetails(room)}`, room.roomNumber)));
    scheduleRoom.value = selected;
    if (scheduleRoom.selectedIndex === -1) scheduleRoom.value = '';
}

function displayRooms() {
    const filters = new FormData(roomFilters);
    const matches = rooms.filter((room) => room.capacity >= Number(filters.get('capacity')) && (room.hasProjector || !filters.has('projector')));
    roomResults.replaceChildren(...matches.map((room) => {
        const card = createElement('article', 'feature-card room-card');
        const actions = createElement('div', 'card-actions');
        actions.append(
            createButton('card-link', 'See schedule →', () => loadSchedule(room.roomNumber, localDateValue(nextAvailableStart()))),
            createButton('button button-small', 'Book', () => openBooking({ roomNumber: room.roomNumber }))
        );
        card.append(
            createElement('span', 'feature-kicker', room.hasProjector ? 'WITH PROJECTOR' : 'NO PROJECTOR'),
            createElement('h3', '', `Room ${room.roomNumber}`),
            createElement('p', '', `Up to ${room.capacity} people`),
            actions
        );
        return card;
    }));
    if (!rooms.length) {
        const empty = createEmptyState('✳', 'No rooms yet', 'Add your first room so your team can start booking.');
        empty.append(createButton('button button-small', 'Add a room', openRoomForm));
        roomResults.append(empty);
    }
    else if (!matches.length) roomResults.append(createEmptyState('✳', 'No rooms match', 'Try a smaller team size or drop the projector.'));
}

function openRoomForm() {
    roomForm.reset();
    document.querySelector('#room-message').textContent = '';
    roomModal.showModal();
    document.querySelector('#room-number').focus();
}

async function showRooms() {
    if (!rooms.length) showMessage(roomResults, 'Loading rooms…');
    try {
        await loadRooms();
        displayRooms();
    } catch (error) {
        showMessage(roomResults, error.message, true);
    }
}

function createSignInPrompt(title, text) {
    const empty = createEmptyState('✳', title, text);
    empty.append(createButton('button button-small', 'Sign in', () => openAuth('login')));
    return empty;
}

async function loadBookings() {
    const user = getUser();
    if (!user) {
        bookingResults.replaceChildren(createSignInPrompt('Your bookings live here', 'Sign in to see your meetings.'));
        return;
    }
    showMessage(bookingResults, 'Loading your bookings…');
    try {
        const reservations = await request(API.myReservations);
        if (getUser()?.id !== user.id) return;
        displayBookings(reservations);
    } catch (error) {
        showMessage(bookingResults, error.message, true);
    }
}

function displayBookings(reservations) {
    bookingResults.replaceChildren();
    if (!reservations.length) {
        const empty = createEmptyState('✳', 'No bookings yet', 'Your meetings will show up here.');
        empty.append(createButton('button button-small', 'Book a room', () => openBooking()));
        bookingResults.append(empty);
        return;
    }
    const createRow = (meeting, action) => createMeetingRow(
        `${formatTime(meeting.startTime)} – ${formatTime(meeting.endTime)}`,
        `Room ${meeting.roomNumber}`,
        formatDate(meeting.startTime.slice(0, 10)),
        action
    );
    const isUpcoming = (meeting) => new Date(`${meeting.startTime}Z`) > new Date();
    const upcoming = reservations.filter(isUpcoming);
    const started = reservations.filter((meeting) => !isUpcoming(meeting)).reverse();

    bookingResults.append(createElement('span', 'result-label', 'UPCOMING'));
    if (!upcoming.length) bookingResults.append(createElement('div', 'results-message', 'No upcoming meetings.'));
    upcoming.forEach((meeting) => bookingResults.append(createRow(meeting, createButton('text-button', 'Cancel', () => cancelBooking(meeting)))));
    if (started.length) bookingResults.append(createElement('span', 'result-label', 'EARLIER'));
    started.forEach((meeting) => {
        const inProgress = new Date(`${meeting.endTime}Z`) > new Date();
        bookingResults.append(createRow(meeting, createElement('span', 'meeting-pill', inProgress ? 'In progress' : 'Done')));
    });
}

async function cancelBooking(meeting) {
    const user = getUser();
    const summary = `Room ${meeting.roomNumber}, ${formatDate(meeting.startTime.slice(0, 10))} at ${formatTime(meeting.startTime)} UTC.`;
    if (!user || !await confirmAction('Cancel this booking?', summary, 'Cancel booking')) return;
    try {
        await request(API.deleteReservation, {
            method: 'DELETE',
            body: JSON.stringify({ id: meeting.id })
        });
        showToast(`Your booking for room ${meeting.roomNumber} was cancelled.`);
    } catch (error) {
        showToast(error.message);
    }
    loadBookings();
}

async function loadSchedule(roomNumber, date) {
    const current = ++scheduleRequest;
    setPage('schedule');
    document.querySelector('#schedule-date').value = date;
    if (!getUser()) {
        results.replaceChildren(createSignInPrompt('Sign in to see the schedule', 'Room schedules are only visible to signed-in users.'));
        return;
    }
    showMessage(results, 'Looking up this room…');
    try {
        await loadRooms();
        if (current !== scheduleRequest) return;
        const room = rooms.find((item) => item.roomNumber === Number(roomNumber));
        if (!room) throw new Error('This room could not be found.');
        scheduleRoom.value = room.roomNumber;
        const reservations = await request(API.searchReservations(roomNumber, date)).catch((error) => {
            if (error.message.includes('No reservations found')) return [];
            throw error;
        });
        if (current !== scheduleRequest) return;
        displaySchedule(reservations, room, date);
        results.closest('.panel').scrollIntoView({ block: 'nearest' });
    } catch (error) {
        if (current === scheduleRequest) showMessage(results, error.message, true);
    }
}

document.querySelectorAll('[data-page]').forEach((button) => {
    button.addEventListener('click', () => setPage(button.dataset.page));
});

document.querySelectorAll('[data-action="book"]').forEach((button) => button.addEventListener('click', () => openBooking()));
document.querySelectorAll('[data-action="find-room"]').forEach((button) => button.addEventListener('click', () => setPage('rooms')));
window.addEventListener('hashchange', showPage);

document.querySelector('#profile-button').addEventListener('click', async () => {
    const user = getUser();
    if (!user) {
        openAuth('login');
    } else if (await confirmAction('Sign out?', `You are signed in as ${user.email}.`, 'Sign out')) {
        signOut();
        showToast('You have signed out.');
    }
});

roomFilters.addEventListener('input', displayRooms);
roomFilters.addEventListener('submit', (event) => event.preventDefault());
bookingStart.addEventListener('change', syncEndOptions);
[bookingDate, bookingStart, bookingEnd].forEach((field) => field.addEventListener('change', () => loadAvailableRooms()));
document.querySelector('#login-tab').addEventListener('click', () => setAuthMode('login'));
document.querySelector('#register-tab').addEventListener('click', () => setAuthMode('register'));
document.querySelectorAll('[data-action="close-modal"]').forEach((button) => button.addEventListener('click', () => modal.close()));
document.querySelectorAll('[data-action="add-room"]').forEach((button) => button.addEventListener('click', openRoomForm));
document.querySelectorAll('[data-action="close-room"]').forEach((button) => button.addEventListener('click', () => roomModal.close()));
document.querySelectorAll('[data-action="close-booking"]').forEach((button) => button.addEventListener('click', () => bookingModal.close()));
[modal, bookingModal, roomModal, confirmModal].forEach((dialog) => dialog.addEventListener('click', (event) => {
    if (event.target === dialog) dialog.close();
}));
modal.addEventListener('close', () => { bookingAfterLogin = null; });

authForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    authMessage.textContent = '';
    const formData = new FormData(authForm);
    const payload = {
        email: formData.get('email').trim(),
        password: formData.get('password')
    };
    if (authMode === 'register') payload.name = formData.get('name').trim();

    setLoading(authForm, true, authMode === 'register' ? 'Creating account…' : 'Signing in…');
    try {
        if (authMode === 'register') {
            await request(API.register, { method: 'POST', body: JSON.stringify(payload), public: true });
        }
        finishLogin(await request(API.login, { method: 'POST', body: JSON.stringify({ email: payload.email, password: payload.password }), public: true }));
    } catch (error) {
        authMessage.textContent = error.message;
    } finally {
        setLoading(authForm, false);
    }
});

scheduleForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const formData = new FormData(scheduleForm);
    const roomNumber = formData.get('roomNumber');
    const date = formData.get('date');
    if (!roomNumber || !date) return;
    setLoading(scheduleForm, true, 'Searching…');
    await loadSchedule(roomNumber, date);
    setLoading(scheduleForm, false);
});

bookingForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const user = getUser();
    const formData = new FormData(bookingForm);
    const roomNumber = Number(formData.get('roomNumber'));
    const date = formData.get('date');
    const startTime = formData.get('startTime');
    const endTime = formData.get('endTime');
    if (!user) {
        bookingModal.close();
        openBooking({ roomNumber, date, startHour: parseInt(startTime, 10) });
        return;
    }
    if (!roomNumber) {
        bookingMessage.textContent = 'Choose an available room.';
        return;
    }
    const start = new Date(`${date}T${startTime}:00Z`);
    const end = new Date(`${date}T${endTime}:00Z`);
    const opening = new Date(`${date}T08:00:00Z`);
    const closing = new Date(`${date}T19:00:00Z`);
    if (start < new Date() || start < opening || end > closing || end <= start || end - start < 3600000) {
        bookingMessage.textContent = 'Choose a future time between 8:00 AM and 7:00 PM. Meetings must last at least one hour.';
        return;
    }
    bookingMessage.textContent = '';
    setLoading(bookingForm, true, 'Booking your room…');
    try {
        await request(API.createReservation, {
            method: 'POST',
            body: JSON.stringify({
                roomNumber,
                startDateTime: `${date}T${startTime}:00`,
                endDateTime: `${date}T${endTime}:00`
            })
        });
        bookingModal.close();
        showToast(`Room ${roomNumber} is booked. See you there!`);
        await loadSchedule(roomNumber, date);
    } catch (error) {
        bookingMessage.textContent = error.message;
    } finally {
        setLoading(bookingForm, false);
    }
});

roomForm.addEventListener('submit', async (event) => {
    event.preventDefault();
    const formData = new FormData(roomForm);
    const room = {
        roomNumber: Number(formData.get('roomNumber')),
        capacity: Number(formData.get('capacity')),
        hasProjector: formData.has('hasProjector')
    };
    const message = document.querySelector('#room-message');
    message.textContent = '';
    setLoading(roomForm, true, 'Adding room…');
    try {
        // shortcut: the API accepts duplicate room numbers, so the check lives here; move it to MeetingRoomService before exposing the API
        await loadRooms();
        if (rooms.some((item) => item.roomNumber === room.roomNumber)) throw new Error(`Room ${room.roomNumber} already exists.`);
        await request(API.createRoom, { method: 'POST', body: JSON.stringify(room) });
        roomModal.close();
        showToast(`Room ${room.roomNumber} is ready to book.`);
        showRooms();
    } catch (error) {
        message.textContent = error.message;
    } finally {
        setLoading(roomForm, false);
    }
});

document.querySelector('#today-label').textContent = `${formatDate(localDateValue(new Date()))} · UTC`;
document.querySelector('#schedule-date').value = localDateValue(new Date());
fillHours(bookingStart, openingHour, closingHour - 1);
fillHours(bookingEnd, openingHour + 1, closingHour);
updateUserUI();
showPage();
setupGoogle();
