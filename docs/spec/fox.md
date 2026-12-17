# Fox mini-game: maths (ported from the web app)

The clever fox does maths with the child. It is a quiz mini-game (see `core-rules.md`, "Round").

## Steps

`MIN_STEP = 1`, `MAX_STEP = 10`.

| Step | Tasks |
| --- | --- |
| 1 | count 1–5 (picture) |
| 2 | count 1–10 (picture) |
| 3 | plus, sum up to 5 (picture with two groups) |
| 4 | plus, sum up to 10 (picture with two groups) |
| 5 | minus within 10 |
| 6 | plus up to 20 or minus within 20 (50/50) |
| 7 | plus/minus within 100 |
| 8 | tables 2, 5, 10 |
| 9 | all tables 1–10 |
| 10 | division without remainder, mixed 50/50 with multiplication 1–10 |

Start step by age (age clamped to 4–10, rounded): 4 → 1, 5 → 2, 6 → 3, 7 → 5, 8 → 6, 9 → 8, 10 → 8.

## Task generation

`randInt(min, max)` is inclusive on both ends. `random()` is in [0, 1). Inject the random source so tests are deterministic.

- **counting(max)**: `n = randInt(1, max)`; prompt `fox.task.count`; picture with one group of `n`; answer `n`.
- **plus(a, b)**: prompt `fox.task.plus {a, b}`; answer `a + b`.
- **minus(a, b)**: prompt `fox.task.minus {a, b}`; answer `a - b`.
- **times(a, b)**: prompt `fox.task.times {a, b}`; answer `a * b`.
- **plusUpTo(maxSum)**: `a = randInt(1, maxSum - 1)`, `b = randInt(1, maxSum - a)`.
- **minusWithin(max)**: `a = randInt(1, max)`, `b = randInt(1, a)` (result can be 0).
- **withinHundred** (step 7): `isPlus = random() < 0.5`; then with 50 %: whole tens: `a = randInt(1, 9)`, `b = isPlus ? randInt(1, 10 - a) : randInt(1, a)`, task `(a*10) ± (b*10)`; otherwise a two-digit number and a single digit: `b = randInt(1, 9)`, plus: `randInt(10, 100 - b) + b`, minus: `randInt(10, 99) - b`.
- **divide**: `b = randInt(2, 10)`, `quotient = randInt(1, 10)`; prompt `fox.task.divide {a = b * quotient, b}`; answer `quotient`.
- Step 8: `table = pick([2, 5, 10])`, `factor = randInt(1, 10)`; 50/50 `times(table, factor)` or `times(factor, table)`.
- Step 9: `times(randInt(1, 10), randInt(1, 10))`.
- Step 10: 50/50 `divide` or `times(randInt(1, 10), randInt(1, 10))`.
- Steps 3 and 4 have a picture with two groups `[a, b]`; steps 1 and 2 one group `[n]`; other steps no picture.
- Picture emoji: one random of 🍎 🍓 ⭐ 🐟 🌸 🥕 per task.

## Answer options

Option count: 3 for steps 1–4, 4 for steps 5–10.

```
min = (prompt is count) ? 1 : 0
offsets = [1, -1, 2, -2]
if answer >= 10: offsets += [10, -10]
if prompt is times: offsets += [a, -a, b, -b]
options = {answer}
for offset in shuffle(offsets):
    if options.size == count: break
    if answer + offset >= min: options.add(answer + offset)
next = answer + 1
while options.size < count: options.add(next++)
return shuffle(options)
```

Options are distinct numbers. Shuffle is Fisher–Yates with the injected random source.

## Display

- The task is shown as a formula, e.g. `3 + 4 = ?`, `7 − 2 = ?`, `6 × 3 = ?`. Division symbol: `:` in German, `/` in Swedish (string `fox.symbol.divide`).
- Counting tasks show the emojis (one or two groups) instead of or above the formula.
- Big, colourful answer buttons for small hands. Header shows "Task {current} of {total}", a "hear again" button and a "quit" button.

## Tests to port

Write unit tests that cover at least: start step per age; every step produces tasks within its range (run many seeds); answers are correct; options contain the answer, are distinct, have the right count, are never below `min`; division never has a remainder.
