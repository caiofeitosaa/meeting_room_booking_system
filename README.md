# Gather — Meeting Room Booking System

**Gather** is a meeting room management and booking system that helps teams register meeting rooms, check availability, and schedule meetings. It combines a responsive web interface with a REST API built using **Java and Spring Boot**.

## About the Project

Gather provides a simple place to manage meeting spaces and bring teams together. Users can create an account, browse room details such as capacity and projector availability, check a room's schedule, and book a meeting.

The web interface is served by Spring Boot and connects to the same API used to manage users, rooms, and reservations. The API handles persistence, input validation, and booking rules, including preventing overlapping reservations for the same room.

Before searching for rooms or making bookings, sign in and add at least one meeting room, either on the **Rooms** page of the interface or through the `POST /rooms/create` endpoint.

## Technologies Used

- **Java** — Main programming language.
- **Spring Boot** — Application development and dependency management.
- **Spring Web** — REST endpoints and HTTP request handling.
- **Spring Data JPA** — Database access and persistence.
- **MySQL** — Relational database.
- **Lombok** — Reduces boilerplate code.
- **Bean Validation** — Request data validation.
- **Spring Security** — Request authorization, security headers, and stateless authentication.
- **JWT** — Signed access tokens issued on login (Spring Security OAuth2 Resource Server and Nimbus JOSE).
- **BCrypt** — Password hashing.
- **Google Identity Services** — Optional "Continue with Google" sign-in.
- **Maven** — Dependency and project management.
- **Postman** — API endpoint testing.
- **Git and GitHub** — Version control and project hosting.


## Room Management

Each meeting room contains information such as:

- **ID:** Unique identifier generated for the room.
- **Room number:** The room's identifying number, such as 201 or 203.
- **Capacity:** Maximum number of people the room can accommodate.
- **Projector availability:** Indicates whether the room has a projector.

The API supports creating rooms, listing all of them, searching for them by room number, and deleting a room by providing its ID and room number.

## API Endpoints

Base URL (local development):

`http://localhost:8080`

### Users

| Method | Endpoint | Description |
|---|---|---|
| POST | `/users/create` | Register a new user |
| POST | `/users/login` | Authenticate a user |
| DELETE | `/users/delete` | Delete your own account using its ID (requires a token) |
| POST | `/auth/google` | Sign in with a Google ID token |
| GET | `/auth/config` | Tells the web page whether Google sign-in is configured |

### Meeting Rooms

| Method | Endpoint | Description |
|---|---|---|
| POST | `/rooms/create` | Register a meeting room |
| GET | `/rooms` | List all registered meeting rooms |
| GET | `/rooms/available?startDateTime={startDateTime}&endDateTime={endDateTime}` | List the rooms that are free during the whole period |
| GET | `/rooms/search` | Search for a room by room number |
| DELETE | `/rooms/delete` | Delete a room using its ID and room number |

### Reservations

| Method | Endpoint | Description |
|---|---|---|
| POST | `/reservation/create` | Create a reservation for the signed-in user and an existing room |
| GET | `/reservation/search?roomNumber={roomNumber}&date={date}` | Search reservations by room number and date (`YYYY-MM-DD`) |
| GET | `/reservation/user` | List the signed-in user's reservations, earliest first |
| DELETE | `/reservation/delete` | Cancel one of your reservations that has not started yet, using its ID |

**Note:** Only the routes marked as public in [Security](#security) work without a token; send the others the header `Authorization: Bearer <token>`. The endpoints and request formats may evolve as the project develops.

## Example Requests

### Create a User

`POST /users/create`

```json
{
  "name": "Caio Feitosa",
  "email": "caiofeitosa@example.com",
  "password": "your_password"
}
```

Passwords must have between 8 and 72 characters.

### Log In

`POST /users/login`

```json
{
  "email": "caiofeitosa@example.com",
  "password": "your_password"
}
```

The response carries the token to send on later requests, plus the user:

```json
{
  "token": "eyJhbGciOiJIUzI1NiJ9...",
  "user": { "id": 1, "name": "Caio Feitosa", "email": "caiofeitosa@example.com" }
}
```

### Log In with Google

`POST /auth/google`

```json
{ "credential": "<Google ID token>" }
```

The response has the same format as the regular login.

### Create a Meeting Room

`POST /rooms/create`

```json
{
  "roomNumber": 201,
  "capacity": 10,
  "hasProjector": true
}
```

### Delete a Meeting Room

`DELETE /rooms/delete`

```json
{
  "id": 2,
  "roomNumber": 201
}
```

### Create a Reservation

`POST /reservation/create`

```json
{
  "roomNumber": 201,
  "startDateTime": "2026-10-20T10:00:00",
  "endDateTime": "2026-10-20T11:00:00"
}
```

The reservation belongs to the user the token was issued to, so the request does not carry a user.

### List Meeting Rooms

`GET /rooms`

```json
[
  { "roomNumber": 201, "capacity": 10, "hasProjector": true }
]
```

### List Available Rooms

`GET /rooms/available?startDateTime=2026-10-20T10:00:00&endDateTime=2026-10-20T11:00:00`

### Cancel a Reservation

`DELETE /reservation/delete`

```json
{
  "id": 1
}
```

Only the owner of the reservation can cancel it.

### Search Reservations

`GET /reservation/search?roomNumber=201&date=2026-10-20`

These examples assume the DTO fields match the current implementation. Adapt them if your request classes use different field names or validation rules.

## Error Handling and Validation

The API uses request validation and centralized exception handling to improve consistency when processing invalid requests or business rule violations.

Depending on the situation, the API can return HTTP status codes such as:

- `400 Bad Request` — Invalid request data.
- `401 Unauthorized` — Invalid login credentials, or a missing, invalid or expired token.
- `403 Forbidden` — Trying to change something that belongs to another user.
- `404 Not Found` — Requested resource does not exist.
- `409 Conflict` — Conflict with an existing resource or business rule.
- `429 Too Many Requests` — Too many failed login attempts for an email.

## Getting Started

### Prerequisites

Make sure you have installed:

- Java version compatible with the project configuration.
- Maven.
- MySQL Server.
- An API client such as Postman.

### Installation

1. Clone the repository:

   ```bash
   git clone https://github.com/caiofeitosaa/meeting_room_booking_system
   ```

2. Navigate to the project directory:

   ```bash
   cd meeting_room_booking_system
   ```

3. Configure your MySQL database and application properties.

4. Configure the required database credentials using your local environment or development configuration.

   The application also needs a secret to sign tokens. Set `JWT_SECRET` to a random value of at least 32 characters, the same way as the database credentials, and never commit it. The application refuses to start without it. For example, on Linux or macOS:

   ```bash
   export JWT_SECRET="$(openssl rand -base64 48)"
   ```

   `GOOGLE_CLIENT_ID` is optional; see [Google Sign-In](#google-sign-in).

5. Run the application using your IDE or Maven.

6. Once the application is running, use Postman to send requests to the endpoints listed above.

### Web Interface

The application includes a responsive meeting-room booking interface served by Spring Boot. Start the application and open `http://localhost:8080` in a browser. Before testing the interface, sign in and add one or more meeting rooms with **Add room** on the **Rooms** page (or through the `POST /rooms/create` endpoint with a token); room search and bookings require an existing room. Then create an account or sign in to associate reservations with your user profile, and use the room schedule to check a room's reservations by room number and date.

- **Rooms** — Compare every room, filter by team size and projector, and add new rooms with **Add room** (number from 100 to 300, capacity up to 70 people, projector or not). The form refuses a room number that already exists.
- **Room schedule** — See a room's meetings and free times on a date, and book a free time directly. Schedules are only shown to signed-in users.
- **My bookings** — Follow your meetings and cancel the ones that have not started.

To book a room, click **Book a room** and choose the date and time. The interface lists only the rooms that are free during that period; select one and confirm. If someone else books it first, the API rejects the request with a `409 Conflict`.

## Security

### How sign-in works

- **Passwords** are stored as BCrypt hashes. Accounts created before BCrypt was added keep working: their plain password is replaced by a hash the first time they sign in.
- **Tokens:** a successful login (with email and password, or with Google) returns a signed JWT that expires after 4 hours (`app.jwt.expiration-minutes`). The browser keeps it in `localStorage` and sends it in the `Authorization` header. The server keeps no session.
- **Ownership comes from the token.** The user of a reservation, the reservations that are listed and the account that can be deleted are all taken from the token, never from the request body, so nobody can act as another user.
- **Brute force:** after 5 failed logins an email is locked for 15 minutes (`429`). A wrong email and a wrong password take the same time and give the same answer, so the API does not reveal which emails are registered. Emails are case-insensitive and unique.
- **Headers:** responses carry a Content Security Policy, `X-Frame-Options: DENY`, `X-Content-Type-Options: nosniff` and a same-origin referrer policy, and API responses are not cached.

### Who can call what

| Access | Routes |
|---|---|
| Public | The web page, `POST /users/create`, `POST /users/login`, `POST /auth/google`, `GET /auth/config`, `GET /rooms`, `GET /rooms/available`, `GET /rooms/search` |
| Needs a token | Everything else: creating and deleting rooms, reservations (create, search, list yours, cancel), and deleting your account |

### Google Sign-In

The "Continue with Google" button only appears when `GOOGLE_CLIENT_ID` is set; without it, the email form is the only option.

1. In the [Google Cloud console](https://console.cloud.google.com/apis/credentials), create an **OAuth client ID** of type **Web application**.
2. Under **Authorized JavaScript origins**, add the address the site is served from, such as `http://localhost:8080`.
3. Start the application with `GOOGLE_CLIENT_ID` set to the client ID that Google shows.

The browser gets an ID token from Google and sends it to `POST /auth/google`. The server only accepts it if Google signed it, it was issued for this client ID, it has not expired and the email is verified by Google. Then it signs in the account with that email, creating it the first time. A Google account has no password, so it can only sign in through Google.

### Known limits

- There are no roles yet: any signed-in user can create and delete rooms.
- Signing out forgets the token in the browser, but a token that was already issued stays valid until it expires, and there are no refresh tokens.
- Failed-login counters live in memory, so they reset on restart and are not shared between several instances.
- Serve the site over HTTPS in production, because tokens and passwords travel in the requests.

## Project Structure

The application follows a layered structure to separate responsibilities:

- `controller` — Handles HTTP requests and exposes API endpoints.
- `service` — Contains business logic.
- `repository` — Handles database access through Spring Data JPA.
- `entities` — Represents database entities.
- `dtos` — Defines request and response data structures.
- `exception_handling` — Centralizes custom exceptions and error responses.
- `security` — Spring Security configuration (JWT, BCrypt, headers) and the login attempt limiter.

## Future Improvements

As development progresses, the project will focus on user roles for room management, refresh tokens, and more comprehensive automated testing.

Additional improvements may include API documentation, password reset by email, and integration tests of the HTTP layer.

## Author

Developed as a personal backend project to practice Java, Spring Boot, REST API development, relational database integration, and software engineering principles.
