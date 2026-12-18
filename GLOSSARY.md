# Glossary

The code name of each term is in brackets.

**Profile** (`profile`): A child who uses the app, with a name and an age. Profiles are stored only on the device, and one device can hold several. There is no login and no password. The age is entered as "How old are you?" and stored as a birth year, so it grows on its own.
_Avoid: user, account._

**Avatar** (`avatar`): The figure a profile controls on the island. An avatar can be a human or an animal. Animal avatars are always animal children. The first choices are girl, boy, cat and fox. A child can switch its avatar at any time, from its profile card ("Avatar wechseln") or by tapping its name on the island; a new avatar starts at 0 stars.
_Avoid: player, character._

**Stand** (`stand`): The place of a grown-up animal on the island, where the child plays that animal's mini-game.

**Mini-game** (`miniGame`): A short learning game that belongs to an animal on the island and matches its trait (for example the clever fox with maths or riddles). At the end it reports only "completed: yes/no" and the number of mistakes. What "completed" means is up to the mini-game.
_Avoid: learning game, level._

**Round** (`round`): One play-through of a mini-game, about 3–5 minutes long. The number of tasks depends on the age (4–5 years: 5, 6–7 years: 10, 8–10 years: 15); variants whose tasks take many taps have a lower upper limit (for example 8 or 6 tasks). The frog's round is one tune that grows by one tone after each correct repeat, up to a target length set by the difficulty step. The beaver's round is one to three pictures, depending on the step (12 to 24 pieces). The elephant's memory round is one to three boards played one after the other, depending on the step: small boards that grow a little for the small ones (3, 4 and 4 pairs at the first step), one big board at the top; its mistakes are counted over the whole round, up to 3 per board.

**Variant** (`variant`): One way a mini-game is played, for example the chameleon's hiding, finding and painting. The difficulty step decides which variants are open. The chameleon, the bee, the rooster, the elephant, the penguin and the squirrel pick one variant at random for each round; the fox, the owl and the dog mix their kinds of tasks within a round.
_Avoid: mode, type._

**Course** (`course`): One of the five fixed runs in the rabbit's jump-and-run, called "Parcours" in German. Courses open one after the other; each gives a star at most once, and all five give the rabbit medal. The difficulty step changes the traps, holes, speed and timer of a course, not its layout.
_Avoid: level (that means the difficulty step), track._

**Checkpoint** (`checkpoint`): A flag along a course. When the rabbit falls into a hole or touches a trap, it starts again at the last flag it passed; that counts as one mistake. There are no lives and no game over.

**Carrot** (`carrot`): Something to collect in the rabbit's courses, as a bonus: it is not needed for the star. The map shows each course's best carrot count of a finished run, per profile and avatar.

**Golden carrot** (`golden`): Shown on the map for a course once all its carrots were collected in one finished run.

**Star** (`star`): The reward for a completed round (in a quiz: no mistakes). Stars are counted per profile, avatar and animal, so a new avatar starts at 0.

**Medal** (`medal`): Earned at 5 stars with one animal, for example the fox medal. The avatar wears one chosen medal around its neck; the others are in the collection.

**Medal collection** (`medalCollection`): All medals of a profile's current avatar, opened from the profile card. The child taps an earned medal to wear it; a medal not earned yet shows how many stars are still missing, or a small lock while its animal's stand is closed. A newly earned medal is worn at once.

**Pearl** (`pearl`): Something to collect in the octopus maze. From the middle difficulty steps on, all pearls must be collected before the little octopus can reach its mother at the goal.

**Difficulty step** (`step`): How hard the tasks are for one profile with one animal. The starting step comes from the age. It goes up one after a completed round and down one after a failed round. The age sets no upper limit. The rabbit has its own rule: up after a finished course with at most one mistake, the same with more mistakes, down when the timer runs out or the child stops in the middle of a course. The frog and the beaver follow it too (down when the child stops after its first tap), and so does the penguin's "lay a path" (down when the child stops after its first run); there a round played to the end gives the star, and each missed run counts as a mistake.
_Avoid: level, difficulty._

**Parent area** (`parentArea`): The screen for grown-ups, German "Elternbereich", opened from the profile list behind the parent gate (the multiplication task that also guards deleting a profile). Per profile it shows each animal's stars, medal, difficulty step and when the child last played, and which stands are still closed; it changes only the difficulty step and whether challenge mode is on.
_Avoid: settings, admin area._

**Language** (`language`): German or Swedish. It decides all texts, the read-aloud voice and the content of language-dependent mini-games (such as the owl's words). Each profile remembers its language. The child switches it with a flag, but only on the island, not during a running mini-game.

**Practice language** (`practiceLanguage`): The language the parrot's mini-game practises: always the one of German and Swedish that the profile has not set as its language. German "Übungssprache".
_Avoid: foreign language (Fremdsprache), target language._

**Challenge mode** (`challengeMode`): The default way a profile plays the island: at first only two stands are open, and every two stars open the next one, in a fixed order with the easy games first. The stars of all the child's avatars count together, so a stand once open stays open when the avatar changes. Grown-ups can turn it off per profile in the parent area; then all stands are open.
_Avoid: level, unlock mode._

**Closed stand** (`closed`): A stand that challenge mode has not opened yet. A cover lies over its roof, a cord hangs in front, a padlock sits on its sign, and its animal sleeps and tells the child how many stars are still missing. The avatar can still walk there.
_Avoid: locked level._
