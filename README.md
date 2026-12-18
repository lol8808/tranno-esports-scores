# Tranno

A personal Android app for following esports scores: live, upcoming and finished matches, with the tournament, both teams and the score on one screen.

I built it for myself, to follow esports on my own phone. It is not published: there is no public site, no app store listing and no other users, and nothing in it is monetized. The source is public here because Liquipedia's free API plan asks for the code of the project to be open.

## What it does

- Now, upcoming and finished matches per game, newest first, with a live card for matches in progress
- Browse by tournament and by team
- Follow teams and matches, with local match reminders and a home-screen widget
- Arabic and English, with right-to-left layout
- Everything is cached on the device, and requests to each source are rate-limited and reused

## Games in this build

Dota 2, League of Legends, VALORANT, Counter-Strike 2.

## Data sources and credits

The app exists because of the community data behind it. Every source is credited inside the app, on the credits screen and on the line for the data it powers, in the exact wording its licence asks for.

- **Dota 2** — OpenDota: "Dota 2 data from OpenDota"
- **League of Legends and VALORANT** — Riot Open Access, powered by GRID: "League of Legends and VALORANT data from Riot Open Access, powered by GRID"
- **League of Legends** — Leaguepedia, CC BY-SA 3.0: "League of Legends data from Leaguepedia (lol.fandom.com), CC BY-SA 3.0"
- **Liquipedia**, CC BY-SA 3.0: "Data from Liquipedia (liquipedia.net), CC BY-SA 3.0"
- **CS2 and VALORANT** — Liquipedia data served by StatRadar, CC BY-SA 3.0: "CS2 and VALORANT data from Liquipedia (liquipedia.net), served by StatRadar (statradar.gg), CC BY-SA 3.0"

Anything taken from Liquipedia or Leaguepedia is shared under CC BY-SA 3.0, as their licences require. Tranno is not endorsed or sponsored by Riot Games or GRID.

## Keys and secrets

No credential is compiled into the app and none is in this repository. The optional Riot Open Access key is entered once in the app's Settings and kept encrypted on the device with the Android Keystore; the app works without it. `.env.example` carries a commented-out `GEMINI_API_KEY` placeholder and no real value. Release signing reads `KEYSTORE_PATH`, `STORE_PASSWORD` and `KEY_PASSWORD` from the environment, and no keystore is in this repository.

## Building

Open the folder in Android Studio and let Gradle sync. It targets SDK 36 with a minimum of SDK 24. Unit tests live in `app/src/test`.
