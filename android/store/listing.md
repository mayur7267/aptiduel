# Apticks on Google Play: everything to paste

Files in this folder:

| File | Where it goes in Play Console |
|---|---|
| `Apticks-1.3-games-release.aab` | Test and release → Closed testing → Create release → upload |
| `icon-512.png` | Grow users → Store presence → Main store listing → App icon |
| `feature-graphic-1024x500.png` | Same page → Feature graphic |
| `01-…png` to `08-…png` | Same page → Phone screenshots (upload in this order) |

The screenshots are real Android screens. Company names in the duel screens are
covered (store review risk), and other players' names are replaced.

---

## 1. Create the app (Home → Create app)

| Field | Answer |
|---|---|
| App name | `Apticks: Brain Games & Duels` (28 of 30) |
| Default language | English (India) – en-IN |
| App or game | App |
| Free or paid | Free (can never be changed to paid later) |
| Declarations | Tick both (Developer Program Policies, US export laws) |

## 2. Main store listing

**App name**
```
Apticks: Brain Games & Duels
```

**Short description** (78 of 80)
```
Quick 1v1 duels in aptitude, coding & English. Climb your college leaderboard.
```

**Full description**
```
Train your brain with quick 1v1 duels. Apticks turns aptitude, coding and English into a game: five questions, a few minutes, and the fastest right answers win. Play just for fun, or to get sharp for placement tests and interviews.

THREE SUBJECTS, EACH WITH ITS OWN RATING
• Aptitude: quantitative aptitude, logical reasoning and verbal ability, with picture puzzles and figure series
• Coding: read a short program and say what it prints, in C, C++, Java, Python or pseudocode. Loops, arrays, recursion, bitwise and more
• English: synonyms, idioms, spotting errors, fill in the blanks, active and passive voice, and more
• A rating in every subject, and an overall rating on your player card

DUEL FRIENDS OR RACE A RIVAL
• Quick Match pairs you with a player, or a practice bot, near your rating in the subject you pick
• Send a challenge link to a friend. They need no sign-up to play
• Duel a friend live: the same five questions at the same moment

GET RANKED AND STAY CONSISTENT
• Your rating rises when you beat stronger players
• Leaderboards for your college and for everyone, in every subject
• A Daily Challenge, the same five questions for everyone, with a calendar and streak
• Daily goals, and an optional 8 pm reminder on days you haven't played
• Share your score with friends or post it to your story

LEARN AS YOU PLAY
• Step-by-step explanations after every duel, so each mistake teaches you something
• Company prep: aptitude duels on just the topics a company's test is known for
• A countdown to your placement test date

FREE, AND YOURS
• Free to play. No ads, no purchases
• Start as a guest and save your account with just your email whenever you like
• Delete your account any time inside the app

Questions are original, written in the style of placement and interview tests. Apticks is an independent app and is not affiliated with or endorsed by any company named in it.

Questions or ideas? Write to mayurl.7267@gmail.com
```

**Graphics:** icon, feature graphic and the 8 screenshots from this folder.

**Store settings (Store presence → Store settings)**

| Field | Answer |
|---|---|
| App category | Education |
| Tags | Education, Trivia, Brain games, Puzzle (pick what Play offers) |
| Email | mayurl.7267@gmail.com (shown publicly; same as the App Store) |
| Website | https://www.playapticks.in |
| Phone | Leave empty |

## 3. App content (Policy → App content). Every item must be done before any release

| Item | Answer |
|---|---|
| Privacy policy | https://www.playapticks.in/privacy |
| App access | **All or some functionality is restricted** → add instructions: *"No sign-in is needed: the app creates a guest account on first launch. Quick Match, Daily Challenge, leaderboards and profile all work as a guest. Only 'Duel a friend' asks for an email address and sends a one-time code to it; any email you own works."* No username/password needed |
| Ads | No, my app does not contain ads |
| Content rating | Start questionnaire → email: Apticks Gmail → category **"All other app types"** (it's a quiz app, not a game category) → answer **No** to everything (violence, sexual content, language, drugs, gambling). For "Does the app allow users to interact or exchange content?" answer **Yes** only for "Users can see each other's names" if asked; there is no chat. Expected result: Everyone / 3+ |
| Target audience | **18 and over** and **16–17** only. Don't tick anything under 13 (that brings the strict Families rules) |
| Appeal to children | No |
| News app | No |
| COVID-19 tracing | No |
| Data safety | See section 4 |
| Government app | No |
| Financial features | My app doesn't provide any financial features |
| Health | No health features |
| Account deletion | Users can create an account: **Yes**. Delete account URL: https://www.playapticks.in/privacy (the page explains Profile → Account → Delete account). In-app deletion: Yes |

## 4. Data safety form

Top questions:

| Question | Answer |
|---|---|
| Does your app collect or share any of the required user data types? | Yes |
| Is all of the user data encrypted in transit? | Yes |
| Do you provide a way for users to request that their data be deleted? | Yes |

Data types (all **Collected**, **not Shared**, **not processed ephemerally**):

| Data type | Required or optional | Purposes |
|---|---|---|
| Personal info → Name | Optional (display name) | App functionality |
| Personal info → Email address | Optional (only to save the account) | App functionality, Account management |
| Personal info → User IDs | Required (random guest ID) | App functionality, Account management |
| Personal info → Other info (college, graduation year) | Optional | App functionality |
| App activity → App interactions (which share button was tapped) | Required | Analytics |
| App activity → Other user-generated content (feedback messages) | Optional | App functionality |
| App activity → Other actions (duels, answers, scores, streaks) | Required | App functionality, Analytics |
| App info and performance → Diagnostics (app version and device model, only sent with feedback) | Optional | App functionality |

Not collected: location, contacts, photos, files, audio, calendar, financial info,
health, web browsing, device or advertising IDs.

## 5. Closed test (Test and release → Testing → Closed testing)

1. **Create track** → keep the default name "Closed testing".
2. **Countries:** India (add more later).
3. **Testers:** Create email list "Apticks testers" → paste the Gmails (one per
   line). You need **12 or more who opt in** and stay for **14 days**. Add 15–20
   to be safe.
4. **Feedback URL or email:** mayurl.7267@gmail.com
5. **Create new release:**
   - Play App Signing: accept "Use Google-generated key" (recommended).
   - Upload `Apticks-1.3-games-release.aab`.
   - Release name: `1.3 (1)`
   - Release notes:
     ```
     <en-IN>
     First Android test! Aptitude, Coding and English duels, Daily Challenge, streaks and college leaderboards. Shake your phone to send feedback.
     </en-IN>
     ```
6. **Review release → Start rollout to Closed testing.** Google reviews it (a few
   hours to 2 days).
7. When it's approved, copy the **opt-in link** (Closed testing → Testers tab →
   "Join on the web") and send it to every tester. Each tester must open the link,
   tap **Become a tester**, then install from the Play Store.

## 6. After the first upload (tell Claude)

Play App Signing creates the real signing key. Copy its SHA-256 from
**Test and release → App integrity → App signing → App signing key certificate**
and send it to Claude. It goes into `web/public/.well-known/assetlinks.json`, so
links like playapticks.in/join open straight in the Android app.

## 7. Day 14+: apply for production

Dashboard → "Apply for production". Google asks how you ran the test (how testers
found it, feedback you got, what you changed). Answer honestly and in detail:
feedback from friends via shake-to-report, bugs fixed, etc. Review takes up to 7 days.
