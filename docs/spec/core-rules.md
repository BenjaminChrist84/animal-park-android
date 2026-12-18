# Core rules (ported from the web app)

These rules are the behaviour of the web app. The Android app must behave the same. Terms: `GLOSSARY.md`.

## Profiles

- Fields: `id`, `name` (trimmed), `birthYear`, `avatar`, `language`, `challengeMode` (on for new profiles and for profiles stored before the setting existed).
- Age range offered in the form: 4 to 10 (`MIN_AGE = 4`, `MAX_AGE = 10`). The child picks an age; we store `birthYear = currentYear - age`. `age = currentYear - birthYear`.
- Avatars: `girl`, `boy`, `cat`, `fox`.
- Switching the avatar (web d1b8655, `store.setAvatar` / `getAvatarProgress`; Android `ProfileRepository.setAvatar`, `ProgressRepository.observeAvatarProgress`, `AvatarSwitch`): the avatar chooser opens from the profile card ("Avatar wechseln", it first chooses that profile so the chooser speaks its language) or from the island's name badge (then it also offers "Profil wechseln"). It shows the four avatars, each with its own stars and medals for the profile (medals = animals with at least 5 stars), and marks the current one ("Das bist du"). Choosing the current avatar just closes it. An avatar with stars switches at once: star sound and "Hurra, da bist du wieder! Deine {stars} Sterne sind noch da." (`avatars.welcomeBackOne` for 1). An avatar at 0 stars asks first: `avatars.confirm` ("{fresh} {keeps} – du kannst jederzeit zurück!") when the current avatar has stars, else `avatars.confirmNoStars`; "Ja, los!" switches with the star sound and "Los geht's! Sammle neue Sterne!", "Zurück" stops the voice and stays. Open stands and difficulty steps stay with the profile (ADR 0002); no storage change was needed, stars were already stored per avatar.
- Languages: `de` (German) and `sv` (Swedish). Speech locales: `de-DE`, `sv-SE`. The default language for a new profile is Swedish when the device language starts with `sv`, otherwise German.
- A profile remembers its language. The child switches it with a flag on the island, never during a running mini-game.
- Several profiles per device. No login, no password.
- Deleting a profile is guarded by a **parent gate**: a multiplication task `a × b` with random `a` and `b`, each 6–9, so young children cannot solve it; the answer is typed into a number field. A wrong answer shows `parentGate.wrong`, clears the field and does not delete.

## Progress (ADR 0002)

- **Difficulty step**: per profile and animal. Missing step means "start step for the age" of that animal.
- **Stars**: per profile, current avatar and animal. Start at 0.
- **Medal**: `MEDAL_STARS = 5`. A medal is earned at the moment the stars of an animal go from 4 to 5 (only then, not again at 6+). `hasMedal = stars >= 5`.
- **Worn medal**: per profile and avatar (an animal id or none). A newly earned medal is worn at once.
- The medal collection lists all animals' medals for the current avatar; tapping an earned one wears it; a missing one shows "{stars} of 5 stars", or a small lock (`medals.closed` for screen readers) while its stand is closed.

## Challenge mode (web `src/progress/stands.js`, ADR 0002 addendum)

- On by default per profile; the parent area switches it ("Nach und nach öffnen (2 Sterne pro Stand)" / "Alle Stände offen"). Only this setting is stored; which stands are open is computed from the stars every time.
- Order, easy games first: chameleon, bee, fox, owl, elephant, frog, octopus, dog, squirrel, bear, rabbit, penguin, beaver, rooster, parrot. `openCount(total) = min(15, 2 + total / 2)` with `total` = the stars of all the profile's avatars and animals; `starsToOpen(animal) = max(0, index - 1) * 2`. With the mode off every stand is open.
- `applyRoundResult` names the stand a star just opened (`standOpenedBy(totalBefore, totalAfter)`, only with a star and the mode on). The result screen then shows and reads `result.newStand` ("Ein neuer Stand ist offen: der Fuchs!") with `animal.definite.*`; back on the island the stand opens with sparkles, a waking animal and a small firework with its sound.
- A closed stand: cover, cord, padlock, sleeping animal with Z letters; its dialog says `stand.closed` / `stand.closedOne` and has no "Play" ("Bye" is the main button). The HUD shows the next stand's animal and `hud.nextStand`; a tap reads `hud.nextStandSay` / `hud.nextStandSayOne`.

## Round (quiz mini-games)

- Tasks per round by age: age ≤ 5 → 5, age ≤ 7 → 10, else 15.
- One try per task. A wrong answer counts one mistake, then the round moves on to the next task.
- `miss()`: a slip inside a task that goes on (used by spelling in the owl game, later). Counts at most one mistake per task; a later wrong final answer of the same task does not count again.
- Repeat avoidance: two tasks are equal when prompt key, parameters and answer are equal. When a generated task was already seen in this round, generate again, at most 5 retries; after that accept the repeat.
- Result: `completed = mistakes == 0`, plus `mistakes` and `total`.
- Feedback timing: after a correct answer wait 900 ms, after a wrong one 2000 ms, then the next task (or the result). Taps are ignored while feedback is shown.
- Feedback text: correct → "Right!"; wrong → "That was {answer}." Both are read aloud. Each task prompt is read aloud when shown; a "hear again" button repeats it.

## Applying a finished round

```
previousStep = storedStep ?: startStepForAge(age)
starsBefore  = stars(profile, avatar, animal)
starEarned   = result.star ?: result.completed
stars        = starEarned ? addStar() : starsBefore
change       = result.stepChange ?: (result.keepStep ? 0 : (result.completed ? +1 : -1))
step         = clamp(previousStep + change, minStep = 1, maxStep)
store step
medalEarned  = starsBefore == MEDAL_STARS - 1 && stars == MEDAL_STARS
```

If a medal was earned: wear it, play the medal sound, add "Hooray! You won the {medal}!" to the message. Else if a star was earned: play the star sound.

Encouragement message (by mistakes, `total` = tasks in round):
- 0 → `result.perfect` (with the child's name)
- 1 → `result.almost`
- `mistakes * 10 <= total * 3` → `result.good`
- else → `result.keepGoing`

The result screen shows the message, the animal's star count, a band for a stand the star opened (challenge mode), and buttons "Play again" and "Done". The message (plus medal text and the new stand) is read aloud.

## Speech

- Use Android `TextToSpeech`. Pick a voice of the profile's language (`de-DE` / `sv-SE`); prefer non-network, higher-quality voices.
- Never read a text with a voice of another language: if no voice of that language is installed, stay silent.
- Speech rate 0.9. A new text cancels the one being read.

## Sound

- Short effects for correct, wrong, star, medal and the firework of a stand that opens (rising noise and a pop, web `sound.firework`), generated in code (no audio files), and one mute switch.
- Background music on the island and, more softly, on the start screens, generated in code too; it shares the mute switch (spec/music.md).

## Input (ADR 0001)

- Mini-games and the island react only to generic commands: `Direction`, `Select(target)`, `Confirm`, `Back`, `Release`. Touch, keyboard and later gamepad are translators in `:core:input`. On Android, the system back gesture maps to `Back`.
