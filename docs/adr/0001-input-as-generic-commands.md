# 0001. Input as generic commands

_Adopted from the web app (animal-park). File paths in this record refer to the web code; on Android the same rule lives in `:core:input`._

Status: accepted

## Context
At the start, children control the app by tapping or clicking, on a tablet or a laptop. Later, more ways of input should be added: keyboard (WASD), gamepad, hand gestures through the camera and speech through the microphone. There will also be very different mini-games: quizzes, Connect Four against an animal, mazes.

## Decision
A separate input layer turns every input device into a few generic commands: **direction**, **select**, **confirm** and **back**. The avatar and the mini-games know only these commands and interpret them themselves. In Connect Four, for example, "select" means "choose a column". No mini-game reads touch, keyboard or gamepad input directly.

We turned down:
- Each mini-game reads input itself. That is simpler at first, but every new kind of input would then have to be built into every mini-game.
- A single command such as "answer chosen". That is enough for a quiz, but not for mazes or board games.

## Consequences
A new kind of input needs only a new translator; the mini-games stay unchanged. In return, every mini-game has to manage with the four generic commands. Input that does not fit this scheme, such as free drawing, would need an extension of the layer.

## Addendum: holding

The rabbit's jump-and-run jumps higher the longer the child holds. For that the layer got a fifth command, **release**: the key or finger behind a `confirm` or `direction` was let go. Games that do not care about holding ignore it. Pressing anywhere on a one-button game's canvas gives `confirm` (`src/input/pressInput.js`), so the jump works by tap, click, Space, Arrow up or W alike.

## Addendum: undo

In the penguin's "lay a path" the child takes back the last arrow card. For that the layer got a sixth command, **undo**: Backspace or Delete on the keyboard; by touch it is the game's own ⌫ button (a `select`). Games without a last step to take back ignore it. On Android: `Command.Undo`, from `Key.Backspace` and `Key.Delete` in `KeyTranslator`.
