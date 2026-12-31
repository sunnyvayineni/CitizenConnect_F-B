# CitizensConnect Website

React website for reporting local issues, reading announcements and answering citizens, with dashboards for citizens, politicians, moderators and the admin. It needs the server from [CitizenConnect_BACKEND](https://github.com/sunnyvayineni/CitizenConnect_BACKEND).

## Run it

Start the server first, then:

```bash
npm ci
cp .env.example .env
npm run dev
```

Open http://localhost:30702.

`VITE_API_BASE_URL` is the address of the server, ending in `/api`. `VITE_GOOGLE_CLIENT_ID` turns on Google sign-in.

After signing in, the website keeps a signed token in the browser and sends it with every request. If the server restarts or the token expires, people sign in again.
